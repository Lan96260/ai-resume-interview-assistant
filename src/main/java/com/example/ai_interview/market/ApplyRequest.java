package com.example.ai_interview.market;

/**
 * 投递请求：岗位 id + 投递使用的简历 id，岗位快照由服务端从岗位写入。
 */
public class ApplyRequest {

    private Long jobId;

    /** 投递时选择的简历 id（resume 表） */
    private Long resumeId;

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
    }
}