package com.example.ai_interview.resume;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.ai.JsonGuard;
import com.example.ai_interview.ai.LlmClient;
import com.example.ai_interview.ai.PromptLoader;
import com.example.ai_interview.common.UserContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 简历优化改写（LLM-2，文档 7.2 节 prompt rewrite_v1）。
 * <p>流程：取事件列表 → LLM-2 生成建议 → EvidenceValidator 服务端证据校验
 * → 通过入库 resume_suggestion 并推送 suggestion 事件；不通过记 hallucination_log 并推送 dropped 事件。
 * SSE 事件契约见文档 5.2 节。</p>
 */
@Service
public class RewriteService {

    private static final Logger log = LoggerFactory.getLogger(RewriteService.class);

    private final ResumeService resumeService;
    private final ResumeEventMapper resumeEventMapper;
    private final ResumeSuggestionMapper suggestionMapper;
    private final HallucinationLogMapper hallucinationLogMapper;
    private final JsonGuard jsonGuard;
    private final LlmClient llmClient;
    private final PromptLoader promptLoader;
    private final EvidenceValidator evidenceValidator;
    private final ObjectMapper jacksonMapper;
    private final ExecutorService sseExecutor = Executors.newCachedThreadPool();

    public RewriteService(ResumeService resumeService,
                          ResumeEventMapper resumeEventMapper,
                          ResumeSuggestionMapper suggestionMapper,
                          HallucinationLogMapper hallucinationLogMapper,
                          JsonGuard jsonGuard,
                          LlmClient llmClient,
                          PromptLoader promptLoader,
                          EvidenceValidator evidenceValidator,
                          ObjectMapper jacksonMapper) {
        this.resumeService = resumeService;
        this.resumeEventMapper = resumeEventMapper;
        this.suggestionMapper = suggestionMapper;
        this.hallucinationLogMapper = hallucinationLogMapper;
        this.jsonGuard = jsonGuard;
        this.llmClient = llmClient;
        this.promptLoader = promptLoader;
        this.evidenceValidator = evidenceValidator;
        this.jacksonMapper = jacksonMapper;
    }

    /**
     * 生成优化建议，SSE 流式推送。异步执行，用户上下文提前保存以恢复。
     */
    public SseEmitter optimize(Long resumeId) {
        Resume resume = resumeService.requireOwned(resumeId);
        Long userId = UserContext.getUserId();
        SseEmitter emitter = new SseEmitter(120_000L);

        sseExecutor.execute(() -> {
            UserContext.setUserId(userId);
            try {
                run(resume, emitter);
                emitter.complete();
            } catch (Exception e) {
                log.error("optimize sse error for resume {}: {}", resumeId, e.getMessage());
                try {
                    emitter.send(SseEmitter.event().name("error")
                            .data("{\"message\":\"" + escape(e.getMessage()) + "\"}"));
                } catch (IOException ignore) {
                    // 客户端已断开
                }
                emitter.complete();
            } finally {
                UserContext.clear();
            }
        });
        return emitter;
    }

    void run(Resume resume, SseEmitter emitter) throws IOException {
        List<ResumeEvent> events = resumeEventMapper.selectList(
                Wrappers.<ResumeEvent>lambdaQuery()
                        .eq(ResumeEvent::getResumeId, resume.getId())
                        .orderByAsc(ResumeEvent::getSeq));
        if (events.isEmpty()) {
            throw new IllegalStateException("请先抽取简历经历（extract）");
        }

        String eventsJson = jacksonMapper.writeValueAsString(events.stream()
                .map(e -> Map.of(
                        "id", e.getId(),
                        "section", nvl(e.getSection()),
                        "title", nvl(e.getTitle()),
                        "star", Map.of(
                                "situation", nvl(e.getStarSituation()),
                                "task", nvl(e.getStarTask()),
                                "action", nvl(e.getStarAction()),
                                "result", nvl(e.getStarResult())),
                        "evidenceRef", nvl(e.getEvidenceRef()),
                        "missingFields", e.getMissingFields() == null ? List.of() : List.of(e.getMissingFields().split(","))))
                .toList());

        String prompt = promptLoader.render("rewrite_v1", Map.of(
                "events_json", eventsJson,
                "job_keywords", ""));
        // 文档 10.2：改写用 temperature=0.3
        LlmRewriteResult llm = jsonGuard.callJson(prompt, LlmRewriteResult.class, 0.3, 800, null, "rewrite");
        if (llm == null || llm.getSuggestions() == null) {
            throw new IllegalStateException("改写生成失败，模型未返回有效结果，请重试");
        }

        Map<Long, ResumeEvent> byId = new java.util.HashMap<>();
        for (ResumeEvent e : events) {
            byId.put(e.getId(), e);
        }

        int total = 0;
        int accepted = 0;
        int dropped = 0;
        int skipped = 0;

        for (LlmRewriteResult.Suggestion s : llm.getSuggestions()) {
            total++;
            if ("rewrite".equals(s.getType())) {
                // 过滤无实质改动的建议（suggested 与 original 去掉空白后相同）
                if (noMeaningfulChange(s)) {
                    skipped++;
                    log.info("resume {} skip no-op rewrite: {}", resume.getId(), nvl(s.getSuggested()));
                    continue;
                }
                // 同建议已存在（含已处置），避免重复优化时累积重复条目
                if (existsSuggestion(resume, "rewrite", s.getOriginal(), s.getSuggested())) {
                    skipped++;
                    continue;
                }
                if (tryProcessRewrite(resume, s, byId, emitter)) {
                    accepted++;
                } else {
                    dropped++;
                }
            } else {
                if (nvl(s.getHint()).isBlank() || existsSuggestion(resume, "missing", null, s.getHint())) {
                    skipped++;
                    continue;
                }
                saveMissing(resume, s);
                accepted++;
                emitter.send(SseEmitter.event().name("suggestion").data(jsonOf(Map.of(
                        "tempId", "s" + total,
                        "eventIds", s.getEventIds() == null ? List.of() : s.getEventIds(),
                        "type", "missing",
                        "missingField", nvl(s.getMissingField()),
                        "hint", nvl(s.getHint()),
                        "evidenceOk", true))));
            }
        }

        emitter.send(SseEmitter.event().name("done").data(jsonOf(Map.of(
                "total", total, "accepted", accepted, "dropped", dropped, "skipped", skipped))));
        log.info("resume {} rewrite done: total={} accepted={} dropped={} skipped={}",
                resume.getId(), total, accepted, dropped, skipped);
    }

    /** 去掉所有空白后比较，suggested 相对 original 无实质变化即为无效改写。 */
    boolean noMeaningfulChange(LlmRewriteResult.Suggestion s) {
        return normalize(nvl(s.getOriginal())).equals(normalize(nvl(s.getSuggested())));
    }

    private static String normalize(String s) {
        return s.replaceAll("\\s+", "").trim();
    }

    /** 同简历中是否已存在等效建议：rewrite 按原文判重（同句不再产生第二条不同说法）；
     *  missing 需 considering 同 hint。 */
    boolean existsSuggestion(Resume resume, String type, String original, String suggested) {
        var q = Wrappers.<ResumeSuggestion>lambdaQuery()
                .eq(ResumeSuggestion::getResumeId, resume.getId())
                .eq(ResumeSuggestion::getType, type);
        if ("rewrite".equals(type)) {
            // 同一原文只保留第一条改写建议（无论措辞如何变化都不再重复入库）
            q.eq(ResumeSuggestion::getOriginalText, nvl(original));
        } else {
            q.eq(ResumeSuggestion::getSuggestedText, nvl(suggested));
        }
        return suggestionMapper.selectCount(q) > 0;
    }

    /** 处理 rewrite 类型建议：证据校验通过则入库，失败则记幻觉日志。返回是否通过。 */
    boolean tryProcessRewrite(Resume resume, LlmRewriteResult.Suggestion s, Map<Long, ResumeEvent> byId,
                              SseEmitter emitter) throws IOException {
        List<String> refs = new ArrayList<>();
        for (Integer evId : s.getEventIds() == null ? List.<Integer>of() : s.getEventIds()) {
            ResumeEvent ev = byId.get(evId.longValue());
            if (ev != null && ev.getEvidenceRef() != null && !ev.getEvidenceRef().isBlank()) {
                refs.add(ev.getEvidenceRef());
            }
        }
        List<String> unsupported = evidenceValidator.findUnsupported(s.getSuggested(), refs);
        if (!unsupported.isEmpty()) {
            HallucinationLog hl = new HallucinationLog();
            hl.setResumeId(resume.getId());
            hl.setSentence(s.getSuggested());
            hl.setAssertions(String.join(",", unsupported));
            hallucinationLogMapper.insert(hl);
            log.warn("hallucination dropped for resume {}: assertions={}", resume.getId(), unsupported);

            emitter.send(SseEmitter.event().name("dropped").data(jsonOf(Map.of(
                    "original", nvl(s.getOriginal()),
                    "assertions", unsupported,
                    "reason", "断言在原文中无来源"))));
            return false;
        }
        saveRewrite(resume, s);
        emitter.send(SseEmitter.event().name("suggestion").data(jsonOf(Map.of(
                "tempId", "s_" + System.nanoTime(),
                "eventIds", s.getEventIds() == null ? List.of() : s.getEventIds(),
                "type", "rewrite",
                "original", nvl(s.getOriginal()),
                "suggested", nvl(s.getSuggested()),
                "reason", nvl(s.getReason()),
                "evidenceOk", true))));
        return true;
    }

    private void saveRewrite(Resume resume, LlmRewriteResult.Suggestion s) {
        ResumeSuggestion row = new ResumeSuggestion();
        row.setResumeId(resume.getId());
        row.setEventIds(jacksonJson(s.getEventIds()));
        row.setType("rewrite");
        row.setOriginalText(s.getOriginal());
        row.setSuggestedText(s.getSuggested());
        row.setReason(s.getReason());
        row.setStatus("pending");
        suggestionMapper.insert(row);
    }

    private void saveMissing(Resume resume, LlmRewriteResult.Suggestion s) {
        ResumeSuggestion row = new ResumeSuggestion();
        row.setResumeId(resume.getId());
        row.setEventIds(jacksonJson(s.getEventIds()));
        row.setType("missing");
        row.setSuggestedText(s.getHint());
        row.setReason("缺少" + s.getMissingField());
        row.setStatus("pending");
        suggestionMapper.insert(row);
    }

    private String jacksonJson(Object o) {
        try {
            return jacksonMapper.writeValueAsString(o);
        } catch (Exception e) {
            return "[]";
        }
    }

    private String jsonOf(Object o) {
        try {
            return jacksonMapper.writeValueAsString(o);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String escape(String raw) {
        return raw == null ? "" : raw.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }
}