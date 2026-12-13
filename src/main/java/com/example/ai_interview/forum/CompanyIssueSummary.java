package com.example.ai_interview.forum;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 公司问题聚合摘要（company_issue_summary 表），AI summary_v1 产出。 */
@TableName("company_issue_summary")
public class CompanyIssueSummary {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long companyId;

    private String issue;

    private Integer mentionCount;

    private String samplePostIds;

    private Integer postCountAtGenerate;

    private LocalDateTime generatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getIssue() {
        return issue;
    }

    public void setIssue(String issue) {
        this.issue = issue;
    }

    public Integer getMentionCount() {
        return mentionCount;
    }

    public void setMentionCount(Integer mentionCount) {
        this.mentionCount = mentionCount;
    }

    public String getSamplePostIds() {
        return samplePostIds;
    }

    public void setSamplePostIds(String samplePostIds) {
        this.samplePostIds = samplePostIds;
    }

    public Integer getPostCountAtGenerate() {
        return postCountAtGenerate;
    }

    public void setPostCountAtGenerate(Integer postCountAtGenerate) {
        this.postCountAtGenerate = postCountAtGenerate;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }
}