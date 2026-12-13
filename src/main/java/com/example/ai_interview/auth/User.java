package com.example.ai_interview.auth;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 用户表实体。
 */
@TableName("`user`")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String email;

    private String passwordHash;

    private String nickname;

    private String role;

    /** 企业名称（company 角色） */
    private String companyName;

    /** 企业所属行业 */
    private String industry;

    /** 企业简介 */
    private String companyDesc;

    /** 头像底色（前端展示用徽标色） */
    private String avatarColor;

    /** 学校（求职者） */
    private String school;

    /** 专业（求职者） */
    private String major;

    /** 联系电话（求职者投递联系方式） */
    private String phone;

    /** 头像 URL（本地上传头像的静态资源路径，可空） */
    private String avatarUrl;

    /** 账号状态：active|banned */
    private String status;

    /** 企业所属行业（JSON数组，最多3项） */
    private String industryList;

    /** 营业执照/证明附件URL */
    private String businessLicenseUrl;

    /** 企业资料审核状态：pending|approved|rejected */
    private String auditStatus;

    /** 企业资料审核驳回原因 */
    private String auditReason;

    /** 企业联系人（企业资料审核展示） */
    private String contactName;

    /** 企业联系电话 */
    private String contactPhone;

    /** 企业资料审核处理时间 */
    private LocalDateTime auditHandledAt;

    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getIndustry() {
        return industry;
    }

    public void setIndustry(String industry) {
        this.industry = industry;
    }

    public String getCompanyDesc() {
        return companyDesc;
    }

    public void setCompanyDesc(String companyDesc) {
        this.companyDesc = companyDesc;
    }

    public String getAvatarColor() {
        return avatarColor;
    }

    public void setAvatarColor(String avatarColor) {
        this.avatarColor = avatarColor;
    }

    public String getSchool() {
        return school;
    }

    public void setSchool(String school) {
        this.school = school;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getIndustryList() {
        return industryList;
    }

    public void setIndustryList(String industryList) {
        this.industryList = industryList;
    }

    public String getBusinessLicenseUrl() {
        return businessLicenseUrl;
    }

    public void setBusinessLicenseUrl(String businessLicenseUrl) {
        this.businessLicenseUrl = businessLicenseUrl;
    }

    public String getAuditStatus() {
        return auditStatus;
    }

    public void setAuditStatus(String auditStatus) {
        this.auditStatus = auditStatus;
    }

    public String getAuditReason() {
        return auditReason;
    }

    public void setAuditReason(String auditReason) {
        this.auditReason = auditReason;
    }

    public String getContactName() {
        return contactName;
    }

    public void setContactName(String contactName) {
        this.contactName = contactName;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public LocalDateTime getAuditHandledAt() {
        return auditHandledAt;
    }

    public void setAuditHandledAt(LocalDateTime auditHandledAt) {
        this.auditHandledAt = auditHandledAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}