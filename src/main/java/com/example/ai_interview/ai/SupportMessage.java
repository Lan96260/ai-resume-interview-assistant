package com.example.ai_interview.ai;

/** 客服会话单条消息（角色 + 文本内容）。 */
public record SupportMessage(String role, String content) {
}