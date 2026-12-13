package com.example.ai_interview.interview;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * LLM-3 出题模型输出（Jackson 反序列化目标，与 ask_v1 提示词契约一致）。
 */
public class LlmAskResult {

    @NotEmpty(message = "question 不能为空")
    private String question;

    @NotEmpty(message = "dimension 不能为空")
    @Pattern(regexp = "relevance|structure|evidence|clarity|reflection",
            message = "dimension 只能是五维之一")
    private String dimension;

    private String targetGap;

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getDimension() {
        return dimension;
    }

    public void setDimension(String dimension) {
        this.dimension = dimension;
    }

    public String getTargetGap() {
        return targetGap;
    }

    public void setTargetGap(String targetGap) {
        this.targetGap = targetGap;
    }
}