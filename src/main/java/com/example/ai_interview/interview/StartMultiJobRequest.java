package com.example.ai_interview.interview;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** 基于收藏/投递岗位多选 JD 汇总后开始面试的请求体。mode: voice（默认）| text */
public class StartMultiJobRequest {

    @NotNull(message = "resumeId 不能为空")
    private Long resumeId;

    @NotEmpty(message = "请至少选择一个岗位 JD")
    private List<Long> jobIds;

    /** voice|text，默认 voice */
    private String mode;

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
    }

    public List<Long> getJobIds() {
        return jobIds;
    }

    public void setJobIds(List<Long> jobIds) {
        this.jobIds = jobIds;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }
}