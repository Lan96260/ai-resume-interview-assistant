package com.example.ai_interview.resume;

import jakarta.validation.constraints.NotBlank;

/**
 * 校正简历文本请求体。
 */
public class UpdateTextRequest {

    @NotBlank(message = "校正文本不能为空")
    private String rawText;

    public String getRawText() {
        return rawText;
    }

    public void setRawText(String rawText) {
        this.rawText = rawText;
    }
}