package com.example.ai_interview.market;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 管理员-用户官方会话（market_official_conversation 表），uk(user_id, user_role)。 */
@TableName("market_official_conversation")
public class MarketOfficialConversation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 对端用户 id（求职者或企业） */
    private Long userId;

    /** user|company */
    private String userRole;

    private String lastMessage;

    /** admin|user */
    private String lastSender;

    private int unreadUser;

    private int unreadAdmin;

    private LocalDateTime updatedAt;

    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserRole() {
        return userRole;
    }

    public void setUserRole(String userRole) {
        this.userRole = userRole;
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

    public int getUnreadUser() {
        return unreadUser;
    }

    public void setUnreadUser(int unreadUser) {
        this.unreadUser = unreadUser;
    }

    public int getUnreadAdmin() {
        return unreadAdmin;
    }

    public void setUnreadAdmin(int unreadAdmin) {
        this.unreadAdmin = unreadAdmin;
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