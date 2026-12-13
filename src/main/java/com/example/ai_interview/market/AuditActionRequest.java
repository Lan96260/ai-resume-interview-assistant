package com.example.ai_interview.market;

/**
 * 管理员审核操作请求：result=approved|rejected，description 为驳回说明。
 */
public class AuditActionRequest {

    private String result;
    private String description;

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}