package com.example.ai_interview.jd;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 能力差距（capability_gap 表实体）。status=covered|gap。 */
@TableName("capability_gap")
public class CapabilityGap {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long resumeId;

    private Long jdId;

    private String capability;

    /** 0-1，缺口优先级 */
    private BigDecimal weight;

    private String status;

    /** covered 时有值 */
    private Long evidenceEventId;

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

    public Long getJdId() {
        return jdId;
    }

    public void setJdId(Long jdId) {
        this.jdId = jdId;
    }

    public String getCapability() {
        return capability;
    }

    public void setCapability(String capability) {
        this.capability = capability;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getEvidenceEventId() {
        return evidenceEventId;
    }

    public void setEvidenceEventId(Long evidenceEventId) {
        this.evidenceEventId = evidenceEventId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}