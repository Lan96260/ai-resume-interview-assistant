package com.example.ai_interview.interview;

import jakarta.validation.constraints.NotNull;

/** 开始面试请求体（5.4 节）。mode: voice（默认）| text */
public class StartInterviewRequest {

    @NotNull(message = "resumeId 不能为空")
    private Long resumeId;

    @NotNull(message = "jdId 不能为空")
    private Long jdId;

    /** voice|text，默认 voice */
    private String mode;

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
    }

    public Long getJdId() {
        return jdId;
    }

    public void setJdId(Long jdId) {
        this.jdId = jdId;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }
}