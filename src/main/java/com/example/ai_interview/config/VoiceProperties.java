package com.example.ai_interview.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 语音侧车接入配置（对应 `app.voice` 前缀）。
 */
@ConfigurationProperties(prefix = "app.voice")
public class VoiceProperties {

    /** 语音侧车基地址：http://127.0.0.1:8001 */
    private String baseUrl = "http://127.0.0.1:8001";

    /** 连接超时（毫秒） */
    private int connectTimeoutMs = 3_000;

    /** 读超时（毫秒）；ASR/TTS 一次调用通常 <10s */
    private int readTimeoutMs = 20_000;

    /** TTS 默认音色 */
    private String defaultVoice = "longxiaochun";

    /** 应用启动时是否自动拉起语音侧车（幂等，仅当 base-url 不可达时执行） */
    private boolean autoStart = true;

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public void setConnectTimeoutMs(int connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }

    public String getDefaultVoice() {
        return defaultVoice;
    }

    public void setDefaultVoice(String defaultVoice) {
        this.defaultVoice = defaultVoice;
    }

    public boolean isAutoStart() {
        return autoStart;
    }

    public void setAutoStart(boolean autoStart) {
        this.autoStart = autoStart;
    }
}