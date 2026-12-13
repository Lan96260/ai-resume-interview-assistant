package com.example.ai_interview.jd;

import jakarta.validation.constraints.NotBlank;

/** JD 重命名请求体（5.3 节，用户自定义 JD 标题）。 */
public class JdRenameRequest {

    @NotBlank(message = "title 不能为空")
    private String title;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}