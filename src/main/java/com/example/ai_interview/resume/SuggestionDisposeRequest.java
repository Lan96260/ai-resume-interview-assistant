package com.example.ai_interview.resume;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 建议处置请求体：status ∈ pending|accepted|rejected|edited，edited 时带 editedText。
 */
public class SuggestionDisposeRequest {

    @NotBlank(message = "status 不能为空")
    @Pattern(regexp = "accepted|rejected|edited", message = "status 只能是 accepted|rejected|edited")
    private String status;

    private String editedText;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getEditedText() {
        return editedText;
    }

    public void setEditedText(String editedText) {
        this.editedText = editedText;
    }
}