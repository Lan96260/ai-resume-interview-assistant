package com.example.ai_interview.interview;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.common.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 面试报告（文档 5.4 finish / A10 验收）。
 * <p>汇总总分、五维雷达（取各题分数均值）、逐题明细，以及文字版可得的
 * 语速/停顿/填充词等客观指标。</p>
 */
@Service
public class InterviewReportService {

    private static final Logger log = LoggerFactory.getLogger(InterviewReportService.class);

    private final InterviewSessionMapper sessionMapper;
    private final InterviewQuestionMapper questionMapper;
    private final InterviewAnswerMapper answerMapper;
    private final ScoreService scoreService;
    private final ObjectMapper objectMapper;

    public InterviewReportService(InterviewSessionMapper sessionMapper,
                                  InterviewQuestionMapper questionMapper,
                                  InterviewAnswerMapper answerMapper,
                                  ScoreService scoreService,
                                  ObjectMapper objectMapper) {
        this.sessionMapper = sessionMapper;
        this.questionMapper = questionMapper;
        this.answerMapper = answerMapper;
        this.scoreService = scoreService;
        this.objectMapper = objectMapper;
    }

    /** 生成总报告并置场次为 finished。 */
    @Transactional
    public InterviewReportVO build(InterviewSession session) {
        List<InterviewQuestion> questions = questionMapper.selectList(
                Wrappers.<InterviewQuestion>lambdaQuery()
                        .eq(InterviewQuestion::getSessionId, session.getId())
                        .orderByAsc(InterviewQuestion::getSeq));

        List<InterviewReportVO.ItemDetail> items = new ArrayList<>();
        Map<String, List<Double>> radarAcc = new LinkedHashMap<>();
        List<Double> totalScores = new ArrayList<>();
        int fillerSum = 0;
        int speechRateSum = 0;
        int scoredCount = 0;
        int lowConfidenceCount = 0;

        for (InterviewQuestion q : questions) {
            InterviewAnswer a = answerMapper.selectOne(Wrappers.<InterviewAnswer>lambdaQuery()
                    .eq(InterviewAnswer::getQuestionId, q.getId())
                    .orderByDesc(InterviewAnswer::getId)
                    .last("limit 1"));
            if (a == null) {
                continue;
            }
            ScoreResultVO score = scoreService.parseStored(q, a);
            boolean hasScore = score != null && score.getScores() != null;
            if (!hasScore) {
                items.add(new InterviewReportVO.ItemDetail(q, a, null, false));
                continue;
            }
            for (Map.Entry<String, ScoreResultVO.DimensionScore> e : score.getScores().entrySet()) {
                radarAcc.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue().score());
            }
            totalScores.add(score.getTotal());
            if (score.isLowConfidence()) {
                lowConfidenceCount++;
            }
            if (a.getFillerCount() != null) {
                fillerSum += a.getFillerCount();
            }
            if (a.getSpeechRate() != null) {
                speechRateSum += a.getSpeechRate();
            }
            scoredCount++;
            items.add(new InterviewReportVO.ItemDetail(q, a, score, score.isLowConfidence()));
        }

        // 总分与五维雷达（各题均值）
        double avgTotal = totalScores.isEmpty() ? 0
                : totalScores.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        Map<String, Double> radar = new LinkedHashMap<>();
        for (Map.Entry<String, List<Double>> e : radarAcc.entrySet()) {
            radar.put(e.getKey(), BigDecimal.valueOf(
                            e.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0))
                    .setScale(2, RoundingMode.HALF_UP).doubleValue());
        }
        int speechRate = scoredCount == 0 ? 0 : speechRateSum / scoredCount;
        int fillerPerAnswer = scoredCount == 0 ? 0 : fillerSum / scoredCount;

        InterviewReportVO report = new InterviewReportVO(
                BigDecimal.valueOf(avgTotal).setScale(1, RoundingMode.HALF_UP).doubleValue(),
                radar,
                items,
                new InterviewReportVO.SpeechMetrics(speechRate, 0, fillerPerAnswer),
                lowConfidenceCount);

        session.setStatus("finished");
        session.setFinishedAt(java.time.LocalDateTime.now());
        session.setTotalScore(BigDecimal.valueOf(avgTotal).setScale(1, RoundingMode.HALF_UP));
        sessionMapper.updateById(session);

        log.info("interview {} finished: total={} items={} lowConfidence={}",
                session.getId(), report.getTotalScore(), items.size(), lowConfidenceCount);
        return report;
    }
}