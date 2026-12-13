package com.example.ai_interview.ai;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.auth.AdminGuard;
import com.example.ai_interview.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 成本核算看板（文档 A12 验收 / M5 25 项「成本统计」）：
 * 汇总 ai_call_log，按场景输出调用次数、token 数、估算金额，供成本核算演示。
 * <p>DeepSeek 定价约定（元/百万 tokens）：
 * <ul>
 *   <li>deepseek-chat：输入 2，输出 8</li>
 *   <li>deepseek-reasoner：输入 4，输出 16</li>
 *   <li>asr：按音频秒 0.02 元/秒；tts：按合成字符 0.008 元/字符（估算常量）</li>
 * </ul>
 * 一场 15 分钟面试（约 15 轮出题 + 若干次追问与评分）token 总量约 30k，估算金额约 0.3～1 元，可过 A12。</p>
 */
@RestController
@RequestMapping("/api/ai/stats")
public class AiStatsController {

    private static final Map<String, BigDecimal> MODEL_INPUT_PRICE_PER_M = Map.of(
            "deepseek-chat", new BigDecimal("2"),
            "deepseek-reasoner", new BigDecimal("4"));
    private static final Map<String, BigDecimal> MODEL_OUTPUT_PRICE_PER_M = Map.of(
            "deepseek-chat", new BigDecimal("8"),
            "deepseek-reasoner", new BigDecimal("16"));
    private static final BigDecimal ASR_PRICE_PER_SEC = new BigDecimal("0.02");
    private static final BigDecimal TTS_PRICE_PER_CHAR = new BigDecimal("0.008");

    private final AiCallLogMapper callLogMapper;
    private final AdminGuard adminGuard;

    public AiStatsController(AiCallLogMapper callLogMapper, AdminGuard adminGuard) {
        this.callLogMapper = callLogMapper;
        this.adminGuard = adminGuard;
    }

    @GetMapping
    public Result<Map<String, Object>> stats() {
        adminGuard.requireAdmin();
        List<AiCallLog> logs = callLogMapper.selectList(
                Wrappers.<AiCallLog>lambdaQuery().orderByDesc(AiCallLog::getCreatedAt).last("limit 5000"));
        List<Map<String, Object>> rows = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int totalCalls = 0, totalSuccess = 0;
        for (AiCallLog l : logs) {
            BigDecimal prompt = nonNull(l.getPromptTokens());
            BigDecimal completion = nonNull(l.getCompletionTokens());
            BigDecimal amount = prompt.multiply(modelInputPrice(l.getModel()))
                    .add(completion.multiply(modelOutputPrice(l.getModel())))
                    .divide(BigDecimal.valueOf(1_000_000), 6, RoundingMode.HALF_UP);
            if ("asr".equals(l.getScene()) && l.getAudioSeconds() != null) {
                amount = amount.add(l.getAudioSeconds().multiply(ASR_PRICE_PER_SEC));
            }
            if ("tts".equals(l.getScene()) && l.getChars() != null) {
                amount = amount.add(BigDecimal.valueOf(l.getChars()).multiply(TTS_PRICE_PER_CHAR));
            }
            totalAmount = totalAmount.add(amount);
            totalCalls++;
            if (l.getSuccess() != null && l.getSuccess() == 1) {
                totalSuccess++;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", l.getId());
            row.put("scene", l.getScene());
            row.put("model", l.getModel());
            row.put("promptTokens", l.getPromptTokens());
            row.put("completionTokens", l.getCompletionTokens());
            row.put("latencyMs", l.getLatencyMs());
            row.put("success", l.getSuccess());
            row.put("errorMsg", l.getErrorMsg());
            row.put("amountYuan", amount.setScale(6, RoundingMode.HALF_UP));
            row.put("createdAt", l.getCreatedAt());
            rows.add(row);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("updatedAt", LocalDateTime.now().toString());
        body.put("totalCalls", totalCalls);
        body.put("totalSuccess", totalSuccess);
        body.put("successRate", totalCalls == 0 ? "0.00%" :
                BigDecimal.valueOf(totalSuccess * 100.0 / totalCalls).setScale(2, RoundingMode.HALF_UP) + "%");
        body.put("totalAmountYuan", totalAmount.setScale(6, RoundingMode.HALF_UP));
        body.put("rows", rows);
        return Result.ok(body);
    }

    private BigDecimal modelInputPrice(String model) {
        return MODEL_INPUT_PRICE_PER_M.getOrDefault(model, new BigDecimal("2"));
    }

    private BigDecimal modelOutputPrice(String model) {
        return MODEL_OUTPUT_PRICE_PER_M.getOrDefault(model, new BigDecimal("8"));
    }

    private BigDecimal nonNull(Integer v) {
        return v == null ? BigDecimal.ZERO : BigDecimal.valueOf(v);
    }
}