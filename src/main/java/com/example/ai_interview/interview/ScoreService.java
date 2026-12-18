package com.example.ai_interview.interview;

import com.example.ai_interview.ai.JsonGuard;
import com.example.ai_interview.ai.LlmClient;
import com.example.ai_interview.ai.PromptLoader;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.jd.JdService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LLM-4 五维锚点评分（文档 3.2 / 7.5 节）。
 * <p>同一答案用 deepseek-reasoner 调用 3 次，逐维取中位数作为最终分，
 * 记录标准差 score_std：标准差 > 1.0 时报告标注"该题评分置信度较低"（A8 验收）。</p>
 */
@Service
public class ScoreService {

    private static final Logger log = LoggerFactory.getLogger(ScoreService.class);

    /** 五维固定维度，顺序与锚点表一致（文档 3.2） */
    private static final List<String> DIMENSIONS =
            List.of("relevance", "structure", "evidence", "clarity", "reflection");

    private static final int SCORE_ROUNDS = 3;

    /**
     * reasoner 的 max_tokens 是推理与最终答案的合计额度，
     * 过小会因思维链推理（reasoning_content）波动耗尽额度导致 content 截断或为空，
     * 评分对完整性要求高，放大至 4096 给足余量。
     */
    private static final int SCORE_MAX_TOKENS = 4096;

    private final JsonGuard jsonGuard;
    private final LlmClient llmClient;
    private final PromptLoader promptLoader;
    private final InterviewAnswerMapper answerMapper;
    private final ObjectMapper objectMapper;

    public ScoreService(JsonGuard jsonGuard, LlmClient llmClient, PromptLoader promptLoader,
                        InterviewAnswerMapper answerMapper, ObjectMapper objectMapper) {
        this.jsonGuard = jsonGuard;
        this.llmClient = llmClient;
        this.promptLoader = promptLoader;
        this.answerMapper = answerMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 对题目回答执行评分：3 次 reasoner 调用 → 中位数落库并返回。
     * 注意：不再使用声明式事务。reasoner 调用耗时秒级，若置于事务内会长时间占用数据库连接
     * （连接池上限 10），并发评分时易耗尽连接池。改为外部无事务调用，落库改为单条自提交。
     */
    public ScoreResultVO score(InterviewQuestion question, InterviewAnswer answer) {
        String prompt = promptLoader.render("score_v1", Map.of(
                "question", nvl(question.getContent()),
                "answer", nvl(answer.getAsrText())));

        List<LlmScoreResult> rounds = new ArrayList<>();
        for (int i = 0; i < SCORE_ROUNDS; i++) {
            // 文档 10.2：评分用 deepseek-reasoner，不传 temperature
            LlmScoreResult r = jsonGuard.callJson(prompt, LlmScoreResult.class,
                    null, SCORE_MAX_TOKENS, llmClient.getModelReason(), "score");
            if (r == null || r.getScores() == null) {
                throw BizException.model("评分失败，模型未返回有效结果，请重试");
            }
            rounds.add(r);
        }

        ScoreResultVO vo = median(question.getId(), rounds);
        // 落库 score_json + score_std
        try {
            String json = objectMapper.writeValueAsString(vo);
            answer.setScoreJson(json);
        } catch (Exception e) {
            throw BizException.server("评分结果序列化失败");
        }
        answer.setScoreStd(BigDecimal.valueOf(vo.getScoreStd()).setScale(2, RoundingMode.HALF_UP));
        answerMapper.updateById(answer);

        log.info("scored question {}: total={} std={} lowConfidence={}",
                question.getId(), vo.getTotal(), vo.getScoreStd(), vo.isLowConfidence());
        return vo;
    }

    /** 从落库 score_json 还原评分（供追问/报告读取）。 */
    public ScoreResultVO parseStored(InterviewQuestion question, InterviewAnswer answer) {
        if (answer == null || answer.getScoreJson() == null) {
            return null;
        }
        try {
            return objectMapper.readValue(answer.getScoreJson(), ScoreResultVO.class);
        } catch (Exception e) {
            log.warn("parseStored failed for question {}: {}", question.getId(), e.getMessage());
            return null;
        }
    }

    /**
     * 取 3 次评分的逐维中位数 + 总分中位数，并计算总分样本标准差。
     */
    private ScoreResultVO median(Long questionId, List<LlmScoreResult> rounds) {
        Map<String, ScoreResultVO.DimensionScore> medianScores = new LinkedHashMap<>();
        List<Double> totals = new ArrayList<>();
        List<Double> stdScores = new ArrayList<>();
        String comment = "";

        for (String dim : DIMENSIONS) {
            List<LlmScoreResult.Score> dimScores = new ArrayList<>();
            for (LlmScoreResult r : rounds) {
                LlmScoreResult.Score s = r.getScores().get(dim);
                if (s != null && s.getScore() != null) {
                    dimScores.add(s);
                }
            }
            if (dimScores.isEmpty()) {
                throw BizException.model("评分缺失维度: " + dim);
            }
            double medianScore = median(dimScores.stream().map(LlmScoreResult.Score::getScore).toList());
            // 理由/引用取 3 次中最接近中位数的一次
            LlmScoreResult.Score chosen = dimScores.stream()
                    .min(Comparator.comparingDouble(s -> Math.abs(s.getScore() - medianScore)))
                    .get();
            medianScores.put(dim, new ScoreResultVO.DimensionScore(
                    round1(medianScore),
                    nvl(chosen.getReason()),
                    nvl(chosen.getQuote())));
            stdScores.add(medianScore);
        }

        for (LlmScoreResult r : rounds) {
            if (r.getTotal() != null) {
                totals.add(r.getTotal());
            }
        }
        double totalMedian = totals.isEmpty() ? 0 : median(totals);
        double std = totals.size() < 2 ? 0 : sampleStd(totals);
        boolean lowConfidence = std > 1.0;
        comment = rounds.get(0).getComment() == null ? "" : rounds.get(0).getComment();

        return new ScoreResultVO(questionId, medianScores, round1(totalMedian), comment,
                BigDecimal.valueOf(std).setScale(2, RoundingMode.HALF_UP).doubleValue(), lowConfidence);
    }

    private double median(List<Double> values) {
        List<Double> sorted = values.stream().sorted().toList();
        int n = sorted.size();
        if (n % 2 == 1) {
            return sorted.get(n / 2);
        }
        return (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }

    private double sampleStd(List<Double> values) {
        double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double sum = 0;
        for (double v : values) {
            sum += (v - mean) * (v - mean);
        }
        return Math.sqrt(sum / (values.size() - 1));
    }

    private double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }
}