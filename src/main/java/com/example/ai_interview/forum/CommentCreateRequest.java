package com.example.ai_interview.forum;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 评论请求（M5 13.9 节），单层评论。 */
public class CommentCreateRequest {

    @NotBlank(message = "评论内容不能为空")
    @Size(max = 1000, message = "评论不能超过 1000 字")
    private String content;

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}