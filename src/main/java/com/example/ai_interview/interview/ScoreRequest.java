package com.example.ai_interview.interview;

import jakarta.validation.constraints.NotNull;

/** 评分请求体（5.4 节）。 */
public class ScoreRequest {

    @NotNull(message = "questionId 不能为空")
    private Long questionId;

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }
}