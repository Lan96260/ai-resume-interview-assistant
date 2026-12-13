package com.example.ai_interview.market;

/**
 * 候选人状态操作请求（企业端）：把 status 推进到 viewed/interview_invited/hired/rejected。
 */
public class CandidateActionRequest {

    private String status;
    /** 备注（面试时间/拒绝原因等） */
    private String note;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}