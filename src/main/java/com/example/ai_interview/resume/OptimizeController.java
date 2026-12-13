package com.example.ai_interview.resume;

import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.Result;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 简历优化接口（文档 5.2 节）。
 * POST optimize：SSE 流式改写建议；PATCH suggestions/{id}：采纳/拒绝/修改。
 */
@RestController
@RequestMapping("/api/resumes")
public class OptimizeController {

    private final RewriteService rewriteService;
    private final SuggestionService suggestionService;

    public OptimizeController(RewriteService rewriteService, SuggestionService suggestionService) {
        this.rewriteService = rewriteService;
        this.suggestionService = suggestionService;
    }

    /** A2/A3：SSE 流式生成优化建议（首个建议 3 秒内出现，全部 ≤ 20 秒） */
    @PostMapping(value = "/{resumeId}/optimize", produces = "text/event-stream")
    public SseEmitter optimize(@PathVariable Long resumeId) {
        return rewriteService.optimize(resumeId);
    }

    /** A4：采纳 / 拒绝 / 修改建议 */
    @PatchMapping("/suggestions/{id}")
    public Result<Void> dispose(@PathVariable Long id, @Valid @RequestBody SuggestionDisposeRequest req) {
        suggestionService.dispose(id, req);
        return Result.ok();
    }

    /** 建议列表（含采纳率统计信息） */
    @GetMapping("/{resumeId}/suggestions")
    public Result<java.util.List<ResumeSuggestion>> list(@PathVariable Long resumeId) {
        return Result.ok(suggestionService.listByResume(resumeId));
    }
}