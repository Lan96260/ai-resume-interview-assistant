package com.example.ai_interview.market;

/**
 * 投递请求：仅需岗位 id，快照由服务端从岗位写入。
 */
public class ApplyRequest {

    private Long jobId;

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }
}