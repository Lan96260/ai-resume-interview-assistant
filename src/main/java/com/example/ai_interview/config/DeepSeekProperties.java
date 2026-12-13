package com.example.ai_interview.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * DeepSeek 接入配置（对应 `app.deepseek` 前缀）。
 * <p>mock=true 时 LlmClient 全部走预置响应，不发起真实网络调用，
 * 用于离线演示/断网答辩（M5 25 节「Mock 模式」）。</p>
 */
@ConfigurationProperties(prefix = "app.deepseek")
public class DeepSeekProperties {

    /** 关闭 LLM 真实调用，返回与真实模型 schema 一致的固定 JSON（用于断网演示） */
    private boolean mock = false;
    private String apiKey = "";
    private String baseUrl = "https://api.deepseek.com";
    private String modelChat = "deepseek-chat";
    private String modelReason = "deepseek-reasoner";

    public boolean isMock() {
        return mock;
    }

    public void setMock(boolean mock) {
        this.mock = mock;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModelChat() {
        return modelChat;
    }

    public void setModelChat(String modelChat) {
        this.modelChat = modelChat;
    }

    public String getModelReason() {
        return modelReason;
    }

    public void setModelReason(String modelReason) {
        this.modelReason = modelReason;
    }
}