package com.example.ai_interview.market;

import java.time.LocalDateTime;

/**
 * 企业资料审核 VO（管理员端展示待审核企业资料）。
 */
public class CompanyAuditVO {

    private Long userId;
    private String companyName;
    private String contactName;
    private String contactPhone;
    private String email;
    private String industryList;
    private String companyDesc;
    private String avatarColor;
    private String avatarUrl;
    private String businessLicenseUrl;
    private String auditStatus;
    private String auditReason;
    private LocalDateTime auditHandledAt;
    private LocalDateTime createdAt;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getIndustryList() { return industryList; }
    public void setIndustryList(String industryList) { this.industryList = industryList; }
    public String getCompanyDesc() { return companyDesc; }
    public void setCompanyDesc(String companyDesc) { this.companyDesc = companyDesc; }
    public String getAvatarColor() { return avatarColor; }
    public void setAvatarColor(String avatarColor) { this.avatarColor = avatarColor; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getBusinessLicenseUrl() { return businessLicenseUrl; }
    public void setBusinessLicenseUrl(String businessLicenseUrl) { this.businessLicenseUrl = businessLicenseUrl; }
    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }
    public String getAuditReason() { return auditReason; }
    public void setAuditReason(String auditReason) { this.auditReason = auditReason; }
    public LocalDateTime getAuditHandledAt() { return auditHandledAt; }
    public void setAuditHandledAt(LocalDateTime auditHandledAt) { this.auditHandledAt = auditHandledAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}