package com.example.ai_interview.market;

/**
 * 管理员重置用户密码请求：newPassword 为管理员设定的新密码。
 */
public class ResetPasswordRequest {

    private String newPassword;

    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }
}