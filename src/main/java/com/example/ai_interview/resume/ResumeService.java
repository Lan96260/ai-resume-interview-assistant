package com.example.ai_interview.resume;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.interview.InterviewAnswer;
import com.example.ai_interview.interview.InterviewAnswerMapper;
import com.example.ai_interview.interview.InterviewQuestion;
import com.example.ai_interview.interview.InterviewQuestionMapper;
import com.example.ai_interview.interview.InterviewSession;
import com.example.ai_interview.interview.InterviewSessionMapper;
import com.example.ai_interview.jd.CapabilityGap;
import com.example.ai_interview.jd.CapabilityGapMapper;
import com.example.ai_interview.matchhistory.MatchHistory;
import com.example.ai_interview.matchhistory.MatchHistoryMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * 简历上传 / 查询 / 文本校正 / 删除。
 */
@Service
public class ResumeService {

    private static final Logger log = LoggerFactory.getLogger(ResumeService.class);

    private final ResumeMapper resumeMapper;
    private final ParseService parseService;
    private final ResumeEventMapper resumeEventMapper;
    private final ResumeSuggestionMapper resumeSuggestionMapper;
    private final HallucinationLogMapper hallucinationLogMapper;
    private final CapabilityGapMapper capabilityGapMapper;
    private final MatchHistoryMapper matchHistoryMapper;
    private final InterviewSessionMapper sessionMapper;
    private final InterviewQuestionMapper questionMapper;
    private final InterviewAnswerMapper answerMapper;
    private final Path uploadRoot;

    public ResumeService(ResumeMapper resumeMapper, ParseService parseService,
                         ResumeEventMapper resumeEventMapper,
                         ResumeSuggestionMapper resumeSuggestionMapper,
                         HallucinationLogMapper hallucinationLogMapper,
                         CapabilityGapMapper capabilityGapMapper,
                         MatchHistoryMapper matchHistoryMapper,
                         InterviewSessionMapper sessionMapper,
                         InterviewQuestionMapper questionMapper,
                         InterviewAnswerMapper answerMapper,
                         @Value("${app.upload.dir:./uploads}") String uploadDir) {
        this.resumeMapper = resumeMapper;
        this.parseService = parseService;
        this.resumeEventMapper = resumeEventMapper;
        this.resumeSuggestionMapper = resumeSuggestionMapper;
        this.hallucinationLogMapper = hallucinationLogMapper;
        this.capabilityGapMapper = capabilityGapMapper;
        this.matchHistoryMapper = matchHistoryMapper;
        this.sessionMapper = sessionMapper;
        this.questionMapper = questionMapper;
        this.answerMapper = answerMapper;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    /**
     * 上传简历：解析 → 落盘 → 存 resume 记录（raw_text 用户后续可校正）。
     */
    public UploadResult upload(MultipartFile file) {
        String originalName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String lower = originalName.toLowerCase();
        String type;
        if (lower.endsWith(".pdf")) {
            type = "pdf";
        } else if (lower.endsWith(".docx")) {
            type = "docx";
        } else {
            throw BizException.param("仅支持 pdf / docx 文件");
        }
        if (file.isEmpty()) {
            throw BizException.param("文件内容为空");
        }

        ParseService.ParseResult parsed = parseService.parse(file);

        Resume resume = new Resume();
        resume.setUserId(UserContext.getUserId());
        resume.setFileName(originalName);
        resume.setFileType(type);
        resume.setFilePath(parseService.save(file, type));
        resume.setRawText(parsed.rawText());
        resume.setCorrected(0);
        resume.setParseWarning(parsed.parseWarning());
        resumeMapper.insert(resume);

        log.info("resume uploaded: id={} type={} warning={}", resume.getId(), type, parsed.parseWarning());
        return new UploadResult(resume.getId(), parsed.rawText(), parsed.parseWarning(), parsed.pageCount());
    }

    /** 校验简历归属。 */
    public Resume requireOwned(Long id) {
        Resume resume = resumeMapper.selectById(id);
        if (resume == null) {
            throw BizException.param("简历不存在");
        }
        if (!resume.getUserId().equals(UserContext.getUserId())) {
            throw BizException.forbidden("无权访问该简历");
        }
        return resume;
    }

    /**
     * 保存人工校正后的文本，corrected=1。
     */
    public void updateText(Long id, String rawText) {
        if (rawText == null || rawText.isBlank()) {
            throw BizException.param("校正文本不能为空");
        }
        Resume resume = requireOwned(id);
        resume.setRawText(rawText);
        resume.setCorrected(1);
        resumeMapper.updateById(resume);
    }

    /** 用户自己的简历列表（按创建时间倒序）。 */
    public java.util.List<Resume> listMine() {
        return resumeMapper.selectList(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getUserId, UserContext.getUserId())
                .orderByDesc(Resume::getId));
    }

    /** 删除本人简历：级联清理事件、建议、幻觉日志、能力缺口、匹配与面试记录（含音频），最后删主记录与磁盘文件。 */
    @Transactional
    public void deleteMine(Long id) {
        Resume resume = requireOwned(id);

        // 关联数据：事件、建议、幻觉日志、能力缺口、匹配记录
        resumeEventMapper.delete(Wrappers.<ResumeEvent>lambdaQuery().eq(ResumeEvent::getResumeId, id));
        resumeSuggestionMapper.delete(Wrappers.<ResumeSuggestion>lambdaQuery().eq(ResumeSuggestion::getResumeId, id));
        hallucinationLogMapper.delete(Wrappers.<HallucinationLog>lambdaQuery().eq(HallucinationLog::getResumeId, id));
        capabilityGapMapper.delete(Wrappers.<CapabilityGap>lambdaQuery().eq(CapabilityGap::getResumeId, id));
        matchHistoryMapper.delete(Wrappers.<MatchHistory>lambdaQuery().eq(MatchHistory::getResumeId, id));

        // 面试链：session → question → answer（含磁盘音频）
        List<InterviewSession> sessions = sessionMapper.selectList(Wrappers.<InterviewSession>lambdaQuery()
                .eq(InterviewSession::getResumeId, id));
        if (!sessions.isEmpty()) {
            List<Long> sessionIds = sessions.stream().map(InterviewSession::getId).toList();
            List<InterviewQuestion> questions = questionMapper.selectList(Wrappers.<InterviewQuestion>lambdaQuery()
                    .in(InterviewQuestion::getSessionId, sessionIds));
            if (!questions.isEmpty()) {
                List<Long> questionIds = questions.stream().map(InterviewQuestion::getId).toList();
                List<InterviewAnswer> answers = answerMapper.selectList(Wrappers.<InterviewAnswer>lambdaQuery()
                        .in(InterviewAnswer::getQuestionId, questionIds));
                questions.forEach(q -> deleteAudioFile(q.getAudioUrl()));
                answers.forEach(a -> deleteAudioFile(a.getAudioUrl()));
                answerMapper.delete(Wrappers.<InterviewAnswer>lambdaQuery()
                        .in(InterviewAnswer::getQuestionId, questionIds));
                questionMapper.deleteBatchIds(questionIds);
            }
            sessionMapper.deleteBatchIds(sessionIds);
        }

        if (resume.getFilePath() != null) {
            parseService.deleteSaved(resume.getFilePath());
        }
        resumeMapper.deleteById(id);
        log.info("resume deleted: id={} (cascade ok)", id);
    }

    /** 根据音频访问路径删除磁盘文件，仅允许 uploads/audio/ 子目录内。 */
    private void deleteAudioFile(String url) {
        if (url == null || !url.startsWith("/files/audio/")) {
            return;
        }
        Path root = uploadRoot.resolve("audio").normalize();
        Path target = root.resolve(url.substring("/files/audio/".length()).replace("\\", "/")).normalize();
        if (target.startsWith(root)) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // 文件不存在或删除失败不影响主流程
            }
        }
    }

    public record UploadResult(Long resumeId, String rawText, String parseWarning, int pageCount) {
    }
}