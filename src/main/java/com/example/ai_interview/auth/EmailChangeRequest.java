package com.example.ai_interview.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 修改邮箱请求。修改邮箱属敏感操作，需输入当前登录邮箱（旧邮箱）验证。
 * 邮箱必须带点号域名（形如 user@mail.com）。
 */
public class EmailChangeRequest {

    @NotBlank(message = "旧邮箱不能为空")
    @Pattern(regexp = "^\\S+@\\S+\\.\\S+$", message = "邮箱格式不正确")
    @Size(max = 128, message = "邮箱过长")
    private String oldEmail;

    @NotBlank(message = "新邮箱不能为空")
    @Pattern(regexp = "^\\S+@\\S+\\.\\S+$", message = "邮箱格式不正确")
    @Size(max = 128, message = "邮箱过长")
    private String newEmail;

    public String getOldEmail() {
        return oldEmail;
    }

    public void setOldEmail(String oldEmail) {
        this.oldEmail = oldEmail;
    }

    public String getNewEmail() {
        return newEmail;
    }

    public void setNewEmail(String newEmail) {
        this.newEmail = newEmail;
    }
}