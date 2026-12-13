package com.example.ai_interview.resume;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 简历上传 / 查询 / 文本校正。
 */
@Service
public class ResumeService {

    private static final Logger log = LoggerFactory.getLogger(ResumeService.class);

    private final ResumeMapper resumeMapper;
    private final ParseService parseService;

    public ResumeService(ResumeMapper resumeMapper, ParseService parseService) {
        this.resumeMapper = resumeMapper;
        this.parseService = parseService;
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

    /** 删除本人简历（含磁盘文件）。 */
    public void deleteMine(Long id) {
        Resume resume = requireOwned(id);
        if (resume.getFilePath() != null) {
            parseService.deleteSaved(resume.getFilePath());
        }
        resumeMapper.deleteById(id);
        log.info("resume deleted: id={}", id);
    }

    public record UploadResult(Long resumeId, String rawText, String parseWarning, int pageCount) {
    }
}