package com.example.ai_interview.matchhistory;

import jakarta.validation.constraints.NotNull;

/** 匹配度分析请求体。 */
public class MatchAnalysisRequest {

    @NotNull(message = "请选择要分析的简历")
    private Long resumeId;

    @NotNull(message = "请选择要分析的岗位")
    private Long jobId;

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }
}