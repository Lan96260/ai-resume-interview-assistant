package com.example.ai_interview.interview;

import java.util.List;
import java.util.Map;

/** 面试总报告（A10 验收：总分、雷达图、逐题明细、语速/填充词）。 */
public class InterviewReportVO {

    private Double totalScore;
    private Map<String, Double> radar;
    private List<ItemDetail> items;
    private SpeechMetrics speech;
    /** 评分置信度较低（score_std > 1.0）的题目数 */
    private int lowConfidenceCount;

    public InterviewReportVO() {
    }

    public InterviewReportVO(Double totalScore, Map<String, Double> radar, List<ItemDetail> items,
                             SpeechMetrics speech, int lowConfidenceCount) {
        this.totalScore = totalScore;
        this.radar = radar;
        this.items = items;
        this.speech = speech;
        this.lowConfidenceCount = lowConfidenceCount;
    }

    public Double getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(Double totalScore) {
        this.totalScore = totalScore;
    }

    public Map<String, Double> getRadar() {
        return radar;
    }

    public void setRadar(Map<String, Double> radar) {
        this.radar = radar;
    }

    public List<ItemDetail> getItems() {
        return items;
    }

    public void setItems(List<ItemDetail> items) {
        this.items = items;
    }

    public SpeechMetrics getSpeech() {
        return speech;
    }

    public void setSpeech(SpeechMetrics speech) {
        this.speech = speech;
    }

    public int getLowConfidenceCount() {
        return lowConfidenceCount;
    }

    public void setLowConfidenceCount(int lowConfidenceCount) {
        this.lowConfidenceCount = lowConfidenceCount;
    }

    public static class ItemDetail {

        private InterviewQuestionVO question;
        private String answer;
        private Double questionTotal;
        private Map<String, ScoreResultVO.DimensionScore> scores;
        private String comment;
        private Double scoreStd;
        private boolean lowConfidence;

        public ItemDetail() {
        }

        public ItemDetail(InterviewQuestion q, InterviewAnswer a, ScoreResultVO score, boolean lowConfidence) {
            this.question = new InterviewQuestionVO(q);
            this.answer = a.getAsrText();
            this.lowConfidence = lowConfidence;
            if (score != null) {
                this.questionTotal = score.getTotal();
                this.scores = score.getScores();
                this.comment = score.getComment();
                this.scoreStd = score.getScoreStd();
            }
        }

        public InterviewQuestionVO getQuestion() {
            return question;
        }

        public void setQuestion(InterviewQuestionVO question) {
            this.question = question;
        }

        public String getAnswer() {
            return answer;
        }

        public void setAnswer(String answer) {
            this.answer = answer;
        }

        public Double getQuestionTotal() {
            return questionTotal;
        }

        public void setQuestionTotal(Double questionTotal) {
            this.questionTotal = questionTotal;
        }

        public Map<String, ScoreResultVO.DimensionScore> getScores() {
            return scores;
        }

        public void setScores(Map<String, ScoreResultVO.DimensionScore> scores) {
            this.scores = scores;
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
    }

    public static class SpeechMetrics {

        /** 语速（字/分），文字版根据字数估算 */
        private int speechRate;
        /** 停顿次数，文字版为 0 */
        private int pauseCount;
        /** 平均每答填充词数 */
        private int fillerCount;

        public SpeechMetrics() {
        }

        public SpeechMetrics(int speechRate, int pauseCount, int fillerCount) {
            this.speechRate = speechRate;
            this.pauseCount = pauseCount;
            this.fillerCount = fillerCount;
        }

        public int getSpeechRate() {
            return speechRate;
        }

        public void setSpeechRate(int speechRate) {
            this.speechRate = speechRate;
        }

        public int getPauseCount() {
            return pauseCount;
        }

        public void setPauseCount(int pauseCount) {
            this.pauseCount = pauseCount;
        }

        public int getFillerCount() {
            return fillerCount;
        }

        public void setFillerCount(int fillerCount) {
            this.fillerCount = fillerCount;
        }
    }
}