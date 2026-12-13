package com.example.ai_interview.resume;

import com.example.ai_interview.ai.JsonGuard;
import com.example.ai_interview.ai.PromptLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M2 A3 验收项：证据链约束验证。
 * 1. LLM 建议数字无原文来源 → 丢弃并记 hallucination_log，不产生 suggestion 记录。
 * 2. 全部断言有来源 → 正常入库 resume_suggestion(pending)。
 */
class RowRewriteLinkTest {

    private RewriteService rewriteService;
    private ResumeSuggestionMapper suggestionMapper;
    private HallucinationLogMapper hallucinationLogMapper;
    private ResumeEventMapper resumeEventMapper;
    private JsonGuard jsonGuard;
    private SseEmitter emitter;

    @BeforeEach
    void setUp() {
        suggestionMapper = mock(ResumeSuggestionMapper.class);
        hallucinationLogMapper = mock(HallucinationLogMapper.class);
        resumeEventMapper = mock(ResumeEventMapper.class);
        jsonGuard = mock(JsonGuard.class);
        emitter = mock(SseEmitter.class);

        rewriteService = new RewriteService(
                mock(ResumeService.class),
                resumeEventMapper,
                suggestionMapper,
                hallucinationLogMapper,
                jsonGuard,
                null,
                mock(PromptLoader.class),
                new EvidenceValidator(),
                JsonMapper.builder().build());
    }

    /** 辅助：构造含一条 rewite 建议的结果 */
    private LlmRewriteResult oneRewrite(int eventId, String original, String suggested) {
        LlmRewriteResult.Suggestion s = new LlmRewriteResult.Suggestion();
        s.setType("rewrite");
        s.setEventIds(List.of(eventId));
        s.setOriginal(original);
        s.setSuggested(suggested);
        s.setReason("用数据体现成果");
        LlmRewriteResult r = new LlmRewriteResult();
        r.setSuggestions(List.of(s));
        return r;
    }

    @Test
    void fabricatedNumberDroppedAndLogged() throws Exception {
        Resume resume = new Resume();
        resume.setId(1L);
        resume.setUserId(1L);

        ResumeEvent ev = new ResumeEvent();
        ev.setId(1L);
        ev.setResumeId(1L);
        ev.setSeq(1);
        ev.setEvidenceRef("负责订单系统接口优化，引入Redis缓存热点数据");

        // LLM 编造了一个原文没有的 800ms 数字
        LlmRewriteResult r = oneRewrite(1, "负责接口优化",
                "负责接口优化，响应时间从 800ms 降至 220ms");
        when(jsonGuard.callJson(nullable(String.class), eq(LlmRewriteResult.class),
                anyDouble(), anyInt(), isNull(), eq("rewrite"))).thenReturn(r);

        boolean passed = rewriteService.tryProcessRewrite(resume, r.getSuggestions().get(0),
                Map.of(1L, ev), emitter);

        assertFalse(passed, "编造数字应被丢弃");
        // 不产生 suggestion 记录
        verify(suggestionMapper, times(0)).insert(any(ResumeSuggestion.class));
        // 但记一条幻觉日志
        verify(hallucinationLogMapper, times(1)).insert(any(HallucinationLog.class));
    }

    @Test
    void supportedSuggestionStoredAsPending() throws Exception {
        Resume resume = new Resume();
        resume.setId(1L);
        resume.setUserId(1L);

        ResumeEvent ev = new ResumeEvent();
        ev.setId(1L);
        ev.setResumeId(1L);
        ev.setSeq(1);
        ev.setEvidenceRef("引入Redis缓存热点数据，接口响应时间从800ms降到220ms");

        LlmRewriteResult r = oneRewrite(1, "负责接口优化",
                "针对订单查询热点数据引入 Redis 缓存，将接口平均响应时间从 800ms 降至 220ms");
        when(jsonGuard.callJson(nullable(String.class), eq(LlmRewriteResult.class),
                anyDouble(), anyInt(), isNull(), eq("rewrite"))).thenReturn(r);

        boolean passed = rewriteService.tryProcessRewrite(resume, r.getSuggestions().get(0),
                Map.of(1L, ev), emitter);

        assertTrue(passed, "原文有 Redis/800/220 依据，应通过");
        verify(suggestionMapper, times(1)).insert(any(ResumeSuggestion.class));
        verify(hallucinationLogMapper, times(0)).insert(any(HallucinationLog.class));
    }

    /** A2/A3：SSE 全链路——通过 rewrite + 编造 dropped + missing 混合时，入库与幻觉日志各归其位。 */
    @Test
    void runFullChainMixedSuggestions() throws Exception {
        Resume resume = new Resume();
        resume.setId(1L);
        resume.setUserId(1L);

        ResumeEvent ev = new ResumeEvent();
        ev.setId(1L);
        ev.setResumeId(1L);
        ev.setSeq(1);
        ev.setEvidenceRef("引入Redis缓存热点数据，接口响应时间从800ms降到220ms");

        when(resumeEventMapper.selectList(any())).thenReturn(List.of(ev));

        // LLM 返回三类建议：有据 rewrite、编造数字 rewrite、missing
        LlmRewriteResult.Suggestion good = new LlmRewriteResult.Suggestion();
        good.setType("rewrite");
        good.setEventIds(List.of(1));
        good.setOriginal("负责接口优化");
        good.setSuggested("引入 Redis 缓存热点数据，接口响应时间从 800ms 降至 220ms");
        good.setReason("用数据体现成果");

        LlmRewriteResult.Suggestion fabricated = new LlmRewriteResult.Suggestion();
        fabricated.setType("rewrite");
        fabricated.setEventIds(List.of(1));
        fabricated.setOriginal("负责接口优化");
        fabricated.setSuggested("负责接口优化，服务了一万名客户，创造五百万营收");
        fabricated.setReason("业绩量化");

        LlmRewriteResult.Suggestion missing = new LlmRewriteResult.Suggestion();
        missing.setType("missing");
        missing.setEventIds(List.of(1));
        missing.setMissingField("result");
        missing.setHint("建议补充项目上线后的量化结果");

        LlmRewriteResult r = new LlmRewriteResult();
        r.setSuggestions(List.of(good, fabricated, missing));
        when(jsonGuard.callJson(nullable(String.class), eq(LlmRewriteResult.class),
                anyDouble(), anyInt(), isNull(), eq("rewrite"))).thenReturn(r);

        rewriteService.run(resume, emitter);

        // 2 条建议入库（good + missing），编造句只记幻觉日志
        verify(suggestionMapper, times(2)).insert(any(ResumeSuggestion.class));
        verify(hallucinationLogMapper, times(1)).insert(any(HallucinationLog.class));
    }
}