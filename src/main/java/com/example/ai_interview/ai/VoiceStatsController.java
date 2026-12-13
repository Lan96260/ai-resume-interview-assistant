package com.example.ai_interview.ai;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.auth.AdminGuard;
import com.example.ai_interview.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 延迟埋点看板（文档 5.5.3、M4 第 21 项）：读 ai_call_log 中 scene=asr/tts 的 latency_ms，计算 P50/P95。
 */
@RestController
@RequestMapping("/api/voice/stats")
public class VoiceStatsController {

    private final AiCallLogMapper callLogMapper;
    private final AdminGuard adminGuard;

    public VoiceStatsController(AiCallLogMapper callLogMapper, AdminGuard adminGuard) {
        this.callLogMapper = callLogMapper;
        this.adminGuard = adminGuard;
    }

    /** 语音延迟统计：scene=asr/tts 各返回 count / p50Ms / p95Ms / maxMs。 */
    @GetMapping
    public Result<Map<String, Object>> latency() {
        adminGuard.requireAdmin();
        List<AiCallLog> logs = callLogMapper.selectList(
                Wrappers.<AiCallLog>lambdaQuery()
                        .in(AiCallLog::getScene, "asr", "tts")
                        .eq(AiCallLog::getSuccess, 1)
                        .isNotNull(AiCallLog::getLatencyMs));
        List<Integer> asr = new ArrayList<>();
        List<Integer> tts = new ArrayList<>();
        for (AiCallLog log : logs) {
            if ("asr".equals(log.getScene())) {
                asr.add(log.getLatencyMs());
            } else if ("tts".equals(log.getScene())) {
                tts.add(log.getLatencyMs());
            }
        }
        return Result.ok(Map.of(
                "asr", percentileStats(asr),
                "tts", percentileStats(tts),
                "updatedAt", LocalDateTime.now().toString()));
    }

    private Map<String, Object> percentileStats(List<Integer> samples) {
        if (samples.isEmpty()) {
            return Map.of("count", 0);
        }
        int[] sorted = samples.stream().mapToInt(Integer::intValue).sorted().toArray();
        return Map.of(
                "count", sorted.length,
                "p50Ms", percentile(sorted, 50),
                "p95Ms", percentile(sorted, 95),
                "maxMs", sorted[sorted.length - 1]);
    }

    /** 线性插值百分位。 */
    private int percentile(int[] sorted, double p) {
        if (sorted.length == 1) {
            return sorted[0];
        }
        double rank = (p / 100.0) * (sorted.length - 1);
        int lo = (int) Math.floor(rank);
        int hi = (int) Math.ceil(rank);
        if (lo == hi) {
            return sorted[lo];
        }
        double frac = rank - lo;
        return (int) Math.round(sorted[lo] + (sorted[hi] - sorted[lo]) * frac);
    }
}