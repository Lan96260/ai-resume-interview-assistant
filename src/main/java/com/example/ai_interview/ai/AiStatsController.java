package com.example.ai_interview.ai;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.auth.AdminGuard;
import com.example.ai_interview.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * AI 成本核算看板（文档 A12 验收 / M5 25 项「成本统计」）：
 * 汇总 ai_call_log，按模型/场景输出调用次数、token 数、估算金额，供成本核算演示。
 * <p>定价依据（阿里云百炼官方刊例价，单位人民币）：
 * <ul>
 *   <li>deepseek-chat：输入 2 元/百万 tokens，输出 8 元/百万 tokens</li>
 *   <li>deepseek-reasoner：输入 4 元/百万 tokens，输出 16 元/百万 tokens</li>
 *   <li>deepseek-v4-pro（百炼 deepseek-r2 原版）：输入 12 元/百万 tokens，输出 24 元/百万 tokens</li>
 *   <li>asr：paraformer-realtime-v2 按音频秒 0.00024 元/秒</li>
 *   <li>tts：cosyvoice-v2 按合成字符 0.0002 元/字符（2 元/万字符）；
 *       cosyvoice-v3.5-flash 按 0.00008 元/字符（0.8 元/万字符）</li>
 * </ul>
 * 金额为“官方刊例价 × 实际用量”的估算口径；如需与百炼账单完全对齐的实付金额，
 * 需在 AiCallLog 中追加真实 amount_margin 字段，由调用方按百炼计费结果回填。</p>
 */
@RestController
@RequestMapping("/api/ai/stats")
public class AiStatsController {

    private static final Map<String, BigDecimal> MODEL_INPUT_PRICE_PER_M = Map.of(
            "deepseek-chat", new BigDecimal("2"),
            "deepseek-reasoner", new BigDecimal("4"),
            "deepseek-v4-pro", new BigDecimal("12"));
    private static final Map<String, BigDecimal> MODEL_OUTPUT_PRICE_PER_M = Map.of(
            "deepseek-chat", new BigDecimal("8"),
            "deepseek-reasoner", new BigDecimal("16"),
            "deepseek-v4-pro", new BigDecimal("24"));
    private static final BigDecimal ASR_PRICE_PER_SEC = new BigDecimal("0.00024");
    private static final Map<String, BigDecimal> TTS_PRICE_PER_CHAR = Map.of(
            "cosyvoice-v2", new BigDecimal("0.0002"),
            "cosyvoice-v3.5-flash", new BigDecimal("0.00008"));
    /** TTS 未知/未登记模型一律按 cosyvoice-v2 档计价，避免漏算 */
    private static final BigDecimal TTS_PRICE_DEFAULT = new BigDecimal("0.0002");

    private final AiCallLogMapper callLogMapper;
    private final AdminGuard adminGuard;
    private final LlmClient llmClient;

    public AiStatsController(AiCallLogMapper callLogMapper, AdminGuard adminGuard, LlmClient llmClient) {
        this.callLogMapper = callLogMapper;
        this.adminGuard = adminGuard;
        this.llmClient = llmClient;
    }

    @GetMapping
    public Result<Map<String, Object>> stats() {
        adminGuard.requireAdmin();
        List<AiCallLog> logs = callLogMapper.selectList(
                Wrappers.<AiCallLog>lambdaQuery().orderByDesc(AiCallLog::getCreatedAt).last("limit 5000"));
        List<Map<String, Object>> rows = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int totalCalls = 0, totalSuccess = 0;

        // 按模型聚合：对日志中实际出现过的全部模型（含阿里云百炼 deepseek-v4-pro / 语音模型等）分别统计
        Map<String, int[]> byModelCalls = new LinkedHashMap<>();
        Map<String, long[]> byModelTokens = new LinkedHashMap<>();
        Map<String, BigDecimal> byModelAmount = new LinkedHashMap<>();
        // 近 14 天按日趋势（日期 -> 模型 -> [调用数, 金额]）
        Map<LocalDate, Map<String, double[]>> trend = new TreeMap<>();
        LocalDate today = LocalDate.now();
        for (int i = 13; i >= 0; i--) {
            trend.computeIfAbsent(today.minusDays(i), k -> new LinkedHashMap<>());
        }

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
                amount = amount.add(BigDecimal.valueOf(l.getChars()).multiply(ttsPrice(l.getModel())));
            }
            String model = l.getModel() == null || l.getModel().isBlank() ? "unknown" : l.getModel();
            int[] cArr = byModelCalls.computeIfAbsent(model, k -> new int[2]);
            cArr[0]++;
            if (l.getSuccess() != null && l.getSuccess() == 1) {
                cArr[1]++;
            }
            long[] tArr = byModelTokens.computeIfAbsent(model, k -> new long[2]);
            tArr[0] += l.getPromptTokens() == null ? 0 : l.getPromptTokens();
            tArr[1] += l.getCompletionTokens() == null ? 0 : l.getCompletionTokens();
            byModelAmount.merge(model, amount, BigDecimal::add);

            if (l.getCreatedAt() != null) {
                LocalDate day = l.getCreatedAt().toLocalDate();
                Map<String, double[]> dayMap = trend.get(day);
                if (dayMap == null) {
                    dayMap = new LinkedHashMap<>();
                    trend.put(day, dayMap);
                }
                double[] price = dayMap.computeIfAbsent(model, k -> new double[2]);
                price[0] += 1;
                price[1] += amount.doubleValue();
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

        // 模型清单：官方双模型固定在前，其余按名称排序，保证看板展示次序稳定
        List<String> modelNames = new ArrayList<>(new LinkedHashSet<>(byModelCalls.keySet()));
        modelNames.sort((a, b) -> {
            int pa = modelPriority(a);
            int pb = modelPriority(b);
            return pa != pb ? Integer.compare(pa, pb) : a.compareTo(b);
        });

        // 模型明细输出
        List<Map<String, Object>> byModel = new ArrayList<>();
        for (String model : modelNames) {
            int[] cArr = byModelCalls.getOrDefault(model, new int[0]);
            long[] tArr = byModelTokens.getOrDefault(model, new long[0]);
            BigDecimal amt = byModelAmount.getOrDefault(model, BigDecimal.ZERO);
            int calls = cArr.length > 0 ? cArr[0] : 0;
            int success = cArr.length > 1 ? cArr[1] : 0;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("model", model);
            m.put("calls", calls);
            m.put("success", success);
            m.put("successRate", calls == 0 ? "0.00%" :
                    BigDecimal.valueOf(success * 100.0 / calls).setScale(2, RoundingMode.HALF_UP) + "%");
            m.put("promptTokens", tArr.length > 0 ? tArr[0] : 0L);
            m.put("completionTokens", tArr.length > 1 ? tArr[1] : 0L);
            m.put("amountYuan", amt.setScale(6, RoundingMode.HALF_UP));
            byModel.add(m);
        }

        // 近 14 天趋势输出（折线图用）：每天输出全量模型线（无调用记为 0，保证折线连续）
        Set<String> trendModels = new LinkedHashSet<>();
        for (Map<String, double[]> dayMap : trend.values()) {
            trendModels.addAll(dayMap.keySet());
        }
        List<Map<String, Object>> trendOut = new ArrayList<>();
        DateTimeFormatter df = DateTimeFormatter.ofPattern("MM-dd");
        for (Map.Entry<LocalDate, Map<String, double[]>> e : trend.entrySet()) {
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("day", e.getKey().format(df));
            Map<String, Object> models = new LinkedHashMap<>();
            for (String model : trendModels) {
                double[] v = e.getValue().getOrDefault(model, new double[0]);
                Map<String, Object> mv = new LinkedHashMap<>();
                mv.put("calls", v.length > 0 ? (int) v[0] : 0);
                mv.put("amountYuan", v.length > 1
                        ? BigDecimal.valueOf(v[1]).setScale(6, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO);
                models.put(model, mv);
            }
            pt.put("models", models);
            trendOut.add(pt);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("updatedAt", LocalDateTime.now().toString());
        body.put("totalCalls", totalCalls);
        body.put("totalSuccess", totalSuccess);
        body.put("successRate", totalCalls == 0 ? "0.00%" :
                BigDecimal.valueOf(totalSuccess * 100.0 / totalCalls).setScale(2, RoundingMode.HALF_UP) + "%");
        body.put("totalAmountYuan", totalAmount.setScale(6, RoundingMode.HALF_UP));
        body.put("byModel", byModel);
        body.put("trend", trendOut);
        body.put("balance", llmClient.queryBalance());
        body.put("rows", rows);
        return Result.ok(body);
    }

    /** 展示优先级：deepseek-chat=0、deepseek-reasoner=1，其余模型等权。 */
    private int modelPriority(String model) {
        if (model == null) {
            return 100;
        }
        return switch (model) {
            case "deepseek-chat" -> 0;
            case "deepseek-reasoner" -> 1;
            default -> 10;
        };
    }

    private BigDecimal modelInputPrice(String model) {
        if (model != null && MODEL_INPUT_PRICE_PER_M.containsKey(model)) {
            return MODEL_INPUT_PRICE_PER_M.get(model);
        }
        // 未知/未登记文本模型：按 deepseek-chat 档兜底
        return new BigDecimal("2");
    }

    private BigDecimal modelOutputPrice(String model) {
        if (model != null && MODEL_OUTPUT_PRICE_PER_M.containsKey(model)) {
            return MODEL_OUTPUT_PRICE_PER_M.get(model);
        }
        return new BigDecimal("8");
    }

    /** TTS 按模型取官方单价：cosyvoice-v2 2 元/万字符、cosyvoice-v3.5-flash 0.8 元/万字符；未知模型按 v2 档兜底 */
    private BigDecimal ttsPrice(String model) {
        if (model != null && TTS_PRICE_PER_CHAR.containsKey(model)) {
            return TTS_PRICE_PER_CHAR.get(model);
        }
        return TTS_PRICE_DEFAULT;
    }

    private BigDecimal nonNull(Integer v) {
        return v == null ? BigDecimal.ZERO : BigDecimal.valueOf(v);
    }
}