package com.example.ai_interview.interview;

import jakarta.validation.constraints.NotEmpty;

/**
 * LLM-5 追问模型输出（Jackson 反序列化目标，与 followup_v1 提示词契约一致）。
 */
public class LlmFollowupResult {

    @NotEmpty(message = "question 不能为空")
    private String question;

    private Boolean shouldContinue;

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public Boolean getShouldContinue() {
        return shouldContinue;
    }

    public void setShouldContinue(Boolean shouldContinue) {
        this.shouldContinue = shouldContinue;
    }
}