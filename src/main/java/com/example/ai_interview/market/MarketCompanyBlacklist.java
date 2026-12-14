package com.example.ai_interview.market;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 企业拉黑求职者（market_company_blacklist 表），uk(company_id, student_id)。 */
@TableName("market_company_blacklist")
public class MarketCompanyBlacklist {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 企业用户 id（拉黑者） */
    private Long companyId;

    /** 被拉黑的求职者用户 id */
    private Long studentId;

    private LocalDateTime createdAt;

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

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}