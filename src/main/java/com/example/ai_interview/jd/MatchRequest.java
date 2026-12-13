package com.example.ai_interview.jd;

import jakarta.validation.constraints.NotNull;

/** 能力匹配请求体（5.3 节）。 */
public class MatchRequest {

    @NotNull(message = "resumeId 不能为空")
    private Long resumeId;

    @NotNull(message = "jdId 不能为空")
    private Long jdId;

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
}