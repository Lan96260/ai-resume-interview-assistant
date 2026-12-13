package com.example.ai_interview.resume;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 简历经历事件（resume_event）表实体。
 * evidenceRef 为原文逐字摘录，是证据链校验的依据。
 */
@TableName("resume_event")
public class ResumeEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long resumeId;

    /** 事件序号，从 1 开始 */
    private Integer seq;

    /** 教育|实习|项目|校园|技能 */
    private String section;

    private String title;

    private String starSituation;

    private String starTask;

    private String starAction;

    private String starResult;

    private String evidenceRef;

    /** 如 result,evidence */
    private String missingFields;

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

    public Integer getSeq() {
        return seq;
    }

    public void setSeq(Integer seq) {
        this.seq = seq;
    }

    public String getSection() {
        return section;
    }

    public void setSection(String section) {
        this.section = section;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getStarSituation() {
        return starSituation;
    }

    public void setStarSituation(String starSituation) {
        this.starSituation = starSituation;
    }

    public String getStarTask() {
        return starTask;
    }

    public void setStarTask(String starTask) {
        this.starTask = starTask;
    }

    public String getStarAction() {
        return starAction;
    }

    public void setStarAction(String starAction) {
        this.starAction = starAction;
    }

    public String getStarResult() {
        return starResult;
    }

    public void setStarResult(String starResult) {
        this.starResult = starResult;
    }

    public String getEvidenceRef() {
        return evidenceRef;
    }

    public void setEvidenceRef(String evidenceRef) {
        this.evidenceRef = evidenceRef;
    }

    public String getMissingFields() {
        return missingFields;
    }

    public void setMissingFields(String missingFields) {
        this.missingFields = missingFields;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}