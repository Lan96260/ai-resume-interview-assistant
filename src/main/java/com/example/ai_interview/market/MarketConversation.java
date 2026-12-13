package com.example.ai_interview.market;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 会话（market_conversation 表）：求职者与企业一对一，uk(student_id, company_id)。
 */
@TableName("market_conversation")
public class MarketConversation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long studentId;

    private Long companyId;

    /** 关联岗位（未投递对话可为空） */
    private Long jobId;

    private String lastMessage;

    /** student|company */
    private String lastSender;

    private Integer unreadStudent;

    private Integer unreadCompany;

    private LocalDateTime updatedAt;

    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

    public String getLastMessage() {
        return lastMessage;
    }

    public void setLastMessage(String lastMessage) {
        this.lastMessage = lastMessage;
    }

    public String getLastSender() {
        return lastSender;
    }

    public void setLastSender(String lastSender) {
        this.lastSender = lastSender;
    }

    public Integer getUnreadStudent() {
        return unreadStudent;
    }

    public void setUnreadStudent(Integer unreadStudent) {
        this.unreadStudent = unreadStudent;
    }

    public Integer getUnreadCompany() {
        return unreadCompany;
    }

    public void setUnreadCompany(Integer unreadCompany) {
        this.unreadCompany = unreadCompany;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}