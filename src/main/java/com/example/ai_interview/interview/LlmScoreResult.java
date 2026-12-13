package com.example.ai_interview.interview;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * LLM-4 评分模型输出（Jackson 反序列化目标，与 score_v1 提示词契约一致）。
 * 五维分数与理由均在此结构中；scores 的 key 固定为 relevance/structure/evidence/clarity/reflection。
 */
public class LlmScoreResult {

    @NotNull(message = "scores 不能缺失")
    @Valid
    private Map<String, Score> scores;

    @NotNull(message = "total 不能缺失")
    private Double total;

    private String comment;

    public Map<String, Score> getScores() {
        return scores;
    }

    public void setScores(Map<String, Score> scores) {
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

    public static class Score {

        @NotNull(message = "score 不能缺失")
        private Double score;

        @NotEmpty(message = "reason 不能为空")
        private String reason;

        @NotEmpty(message = "quote 不能为空")
        private String quote;

        public Double getScore() {
            return score;
        }

        public void setScore(Double score) {
            this.score = score;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public String getQuote() {
            return quote;
        }

        public void setQuote(String quote) {
            this.quote = quote;
        }
    }
}