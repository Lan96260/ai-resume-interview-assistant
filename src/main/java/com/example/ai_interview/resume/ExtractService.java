package com.example.ai_interview.resume;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.ai.JsonGuard;
import com.example.ai_interview.ai.PromptLoader;
import com.example.ai_interview.common.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 经历结构化抽取（LLM-1，文档 7.1 节 prompt extract_v1）。
 * 将简历原文交给模型拆成事件列表，每条含逐字 evidenceRef，落库 resume_event。
 */
@Service
public class ExtractService {

    private static final Logger log = LoggerFactory.getLogger(ExtractService.class);

    private final ResumeService resumeService;
    private final ResumeEventMapper resumeEventMapper;
    private final JsonGuard jsonGuard;
    private final PromptLoader promptLoader;

    public ExtractService(ResumeService resumeService,
                          ResumeEventMapper resumeEventMapper, JsonGuard jsonGuard,
                          PromptLoader promptLoader) {
        this.resumeService = resumeService;
        this.resumeEventMapper = resumeEventMapper;
        this.jsonGuard = jsonGuard;
        this.promptLoader = promptLoader;
    }

    /**
     * 抽取：先清空该简历旧事件，再调用 LLM-1 解析 & 落库。
     */
    @Transactional
    public ExtractResult extract(Long resumeId) {
        Resume resume = resumeService.requireOwned(resumeId);
        String resumeText = resume.getRawText() == null ? "" : resume.getRawText();
        if (resumeText.isBlank()) {
            throw BizException.param("简历文本为空，请先上传或校正文本");
        }

        // 清旧写新（保证幂等，重复抽取不产生脏数据）
        resumeEventMapper.delete(Wrappers.<ResumeEvent>lambdaQuery()
                .eq(ResumeEvent::getResumeId, resumeId));

        String prompt = promptLoader.render("extract_v1", Map.of("resume_text", resumeText));
        // 文档 10.2 节：抽取用 temperature=0.0
        LlmExtractResult llm = jsonGuard.callJson(prompt, LlmExtractResult.class, 0.0, 1200, null, "extract");
        if (llm == null || llm.getEvents() == null) {
            log.error("LLM-1 extract returned null for resume {}", resumeId);
            throw BizException.model("经历抽取失败，模型未返回有效结果，请重试");
        }

        List<ExtractEventVO> vos = new ArrayList<>();
        int seq = 1;
        for (LlmExtractResult.Event e : llm.getEvents()) {
            ResumeEvent entity = new ResumeEvent();
            entity.setResumeId(resumeId);
            entity.setSeq(seq);
            entity.setSection(defaultStr(e.getSection()));
            entity.setTitle(defaultStr(e.getTitle()));
            LlmExtractResult.Star star = e.getStar() == null ? new LlmExtractResult.Star() : e.getStar();
            entity.setStarSituation(defaultStr(star.getSituation()));
            entity.setStarTask(defaultStr(star.getTask()));
            entity.setStarAction(defaultStr(star.getAction()));
            entity.setStarResult(defaultStr(star.getResult()));
            entity.setEvidenceRef(defaultStr(e.getEvidenceRef()));
            entity.setMissingFields(e.getMissingFields() == null || e.getMissingFields().isEmpty()
                    ? null : String.join(",", e.getMissingFields()));
            resumeEventMapper.insert(entity);

            vos.add(new ExtractEventVO(entity.getId(), entity.getSeq(), entity.getSection(),
                    entity.getTitle(),
                    new StarVO(entity.getStarSituation(), entity.getStarTask(),
                            entity.getStarAction(), entity.getStarResult()),
                    entity.getEvidenceRef(), e.getMissingFields()));
            seq++;
        }
        log.info("resume {} extracted {} events", resumeId, vos.size());
        return new ExtractResult(vos);
    }

    public record ExtractResult(List<ExtractEventVO> events) {
    }

    private String defaultStr(String s) {
        return s == null ? "" : s;
    }
}