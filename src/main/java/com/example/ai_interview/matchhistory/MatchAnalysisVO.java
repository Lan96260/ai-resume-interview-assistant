package com.example.ai_interview.matchhistory;

import com.example.ai_interview.jd.MatchResultVO;

import java.time.LocalDateTime;

/** 匹配度分析结果 VO：历史记录元信息 + 匹配结果快照。 */
public class MatchAnalysisVO {

    private Long id;
    private Long resumeId;
    private Long jobId;
    private String jobTitle;
    private String companyName;
    private Integer score;
    private MatchResultVO result;
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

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

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public MatchResultVO getResult() {
        return result;
    }

    public void setResult(MatchResultVO result) {
        this.result = result;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}