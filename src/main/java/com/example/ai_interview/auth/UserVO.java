package com.example.ai_interview.auth;

/**
 * 对外暴露的用户视图（不携带密码）。
 */
public class UserVO {

    private Long id;
    private String email;
    private String nickname;
    private String role;
    private String companyName;
    private String industry;
    private String companyDesc;
    private String avatarColor;
    private String avatarUrl;
    private String school;
    private String major;
    private String phone;
    private String status;
    private String auditStatus;
    /** 密码哈希串（系统管理端用户管理展示用，仅在管理员接口填充） */
    private String passwordHash;
    private java.time.LocalDateTime createdAt;

    public static UserVO from(User user) {
        UserVO vo = new UserVO();
        vo.id = user.getId();
        vo.email = user.getEmail();
        vo.nickname = user.getNickname();
        vo.role = user.getRole();
        vo.companyName = user.getCompanyName();
        vo.industry = user.getIndustry();
        vo.companyDesc = user.getCompanyDesc();
        vo.avatarColor = user.getAvatarColor();
        vo.avatarUrl = user.getAvatarUrl();
        vo.school = user.getSchool();
        vo.major = user.getMajor();
        vo.phone = user.getPhone();
        vo.status = user.getStatus();
        vo.auditStatus = user.getAuditStatus();
        vo.createdAt = user.getCreatedAt();
        return vo;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getNickname() {
        return nickname;
    }

    public String getRole() {
        return role;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getIndustry() {
        return industry;
    }

    public String getCompanyDesc() {
        return companyDesc;
    }

    public String getAvatarColor() {
        return avatarColor;
    }

    public String getSchool() {
        return school;
    }

    public String getMajor() {
        return major;
    }

    public String getPhone() {
        return phone;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getStatus() {
        return status;
    }

    public String getAuditStatus() {
        return auditStatus;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public java.time.LocalDateTime getCreatedAt() {
        return createdAt;
    }
}