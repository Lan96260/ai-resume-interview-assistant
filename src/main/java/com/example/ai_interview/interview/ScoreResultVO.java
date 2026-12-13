package com.example.ai_interview.interview;

import java.util.Map;

/** 单题评分结果（A8 验收）。 */
public class ScoreResultVO {

    private Long questionId;
    private Map<String, DimensionScore> scores;
    private Double total;
    private String comment;
    private Double scoreStd;
    private boolean lowConfidence;

    public ScoreResultVO() {
    }

    public ScoreResultVO(Long questionId, Map<String, DimensionScore> scores, Double total,
                         String comment, Double scoreStd, boolean lowConfidence) {
        this.questionId = questionId;
        this.scores = scores;
        this.total = total;
        this.comment = comment;
        this.scoreStd = scoreStd;
        this.lowConfidence = lowConfidence;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public Map<String, DimensionScore> getScores() {
        return scores;
    }

    public void setScores(Map<String, DimensionScore> scores) {
        this.scores = scores;
    }

    public Double getTotal() {
        return total;
    }

    public void setTotal(Double total) {
        this.total = total;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Double getScoreStd() {
        return scoreStd;
    }

    public void setScoreStd(Double scoreStd) {
        this.scoreStd = scoreStd;
    }

    public boolean isLowConfidence() {
        return lowConfidence;
    }

    public void setLowConfidence(boolean lowConfidence) {
        this.lowConfidence = lowConfidence;
    }

    public record DimensionScore(double score, String reason, String quote) {
    }
}