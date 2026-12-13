package com.example.ai_interview.jd;

import jakarta.validation.constraints.NotBlank;

/** JD 录入请求体（5.3 节）。 */
public class JdCreateRequest {

    @NotBlank(message = "title 不能为空")
    private String title;

    @NotBlank(message = "company 不能为空")
    private String company;

    @NotBlank(message = "content 不能为空")
    private String content;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}