package com.example.ai_interview.matchhistory;

import com.example.ai_interview.common.Result;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 简历 × 岗位 JD 匹配度分析接口（求职端）：
 * POST /api/match-history/analyze 执行分析并落历史；
 * GET  /api/match-history 返回我的历史分析记录。
 */
@RestController
@RequestMapping("/api/match-history")
public class MatchHistoryController {

    private final MatchHistoryService matchHistoryService;

    public MatchHistoryController(MatchHistoryService matchHistoryService) {
        this.matchHistoryService = matchHistoryService;
    }

    @PostMapping("/analyze")
    public Result<MatchAnalysisVO> analyze(@Valid @RequestBody MatchAnalysisRequest req) {
        return Result.ok(matchHistoryService.analyze(req.getResumeId(), req.getJobId()));
    }

    @GetMapping
    public Result<List<MatchAnalysisVO>> list() {
        return Result.ok(matchHistoryService.listHistory());
    }
}