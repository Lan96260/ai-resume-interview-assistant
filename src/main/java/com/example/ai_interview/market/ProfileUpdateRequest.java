package com.example.ai_interview.market;

import jakarta.validation.constraints.Size;

/**
 * 求职者资料更新请求。
 */
public class ProfileUpdateRequest {

    @Size(max = 64, message = "昵称不能超过 64 字")
    private String nickname;
    @Size(max = 64, message = "学校不能超过 64 字")
    private String school;
    @Size(max = 64, message = "专业不能超过 64 字")
    private String major;
    @Size(max = 32, message = "手机号不能超过 32 字")
    private String phone;
    @Size(max = 20, message = "头像配色不合法")
    private String avatarColor;

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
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

    public String getAvatarColor() {
        return avatarColor;
    }

    public void setAvatarColor(String avatarColor) {
        this.avatarColor = avatarColor;
    }
}