package com.example.ai_interview.market;

import java.time.LocalDateTime;

/**
 * 企业公开信息 VO（企业主页/关注列表/岗位详情中的企业卡片）。
 */
public class CompanyVO {

    private Long id;
    private String companyName;
    private String industry;
    private String companyDesc;
    private String avatarColor;
    private String logoText;
    /** 在招岗位数 */
    private Long activeJobCount;
    /** 被关注数 */
    private Long followerCount;
    /** 当前登录者是否已关注 */
    private boolean followed;
    /** 行业（多选，JSON 字符串） */
    private String industryList;
    /** 当前登录者是否已拉黑 */
    private boolean blacklisted;
    /** 企业资料审核状态：none/pending/approved/rejected */
    private String auditStatus;
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public String getLogoText() {
        return logoText;
    }

    public void setLogoText(String logoText) {
        this.logoText = logoText;
    }

    public Long getActiveJobCount() {
        return activeJobCount;
    }

    public void setActiveJobCount(Long activeJobCount) {
        this.activeJobCount = activeJobCount;
    }

    public Long getFollowerCount() {
        return followerCount;
    }

    public void setFollowerCount(Long followerCount) {
        this.followerCount = followerCount;
    }

    public boolean isFollowed() {
        return followed;
    }

    public void setFollowed(boolean followed) {
        this.followed = followed;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getIndustryList() {
        return industryList;
    }

    public void setIndustryList(String industryList) {
        this.industryList = industryList;
    }

    public boolean isBlacklisted() {
        return blacklisted;
    }

    public void setBlacklisted(boolean blacklisted) {
        this.blacklisted = blacklisted;
    }

    public String getAuditStatus() {
        return auditStatus;
    }

    public void setAuditStatus(String auditStatus) {
        this.auditStatus = auditStatus;
    }
}