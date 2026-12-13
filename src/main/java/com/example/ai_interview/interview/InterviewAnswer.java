package com.example.ai_interview.interview;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 面试回答（interview_answer 表实体）。 */
@TableName("interview_answer")
public class InterviewAnswer {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long questionId;

    private String audioUrl;

    private String asrText;

    private BigDecimal asrConfidence;

    private Integer durationMs;

    private Integer speechRate;

    private Integer fillerCount;

    private Integer responseLatencyMs;

    private Integer interrupted;

    /** 五维分数与理由（JSON 字符串） */
    private String scoreJson;

    private BigDecimal scoreStd;

    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public String getAudioUrl() {
        return audioUrl;
    }

    public void setAudioUrl(String audioUrl) {
        this.audioUrl = audioUrl;
    }

    public String getAsrText() {
        return asrText;
    }

    public void setAsrText(String asrText) {
        this.asrText = asrText;
    }

    public BigDecimal getAsrConfidence() {
        return asrConfidence;
    }

    public void setAsrConfidence(BigDecimal asrConfidence) {
        this.asrConfidence = asrConfidence;
    }

    public Integer getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Integer durationMs) {
        this.durationMs = durationMs;
    }

    public Integer getSpeechRate() {
        return speechRate;
    }

    public void setSpeechRate(Integer speechRate) {
        this.speechRate = speechRate;
    }

    public Integer getFillerCount() {
        return fillerCount;
    }

    public void setFillerCount(Integer fillerCount) {
        this.fillerCount = fillerCount;
    }

    public Integer getResponseLatencyMs() {
        return responseLatencyMs;
    }

    public void setResponseLatencyMs(Integer responseLatencyMs) {
        this.responseLatencyMs = responseLatencyMs;
    }

    public Integer getInterrupted() {
        return interrupted;
    }

    public void setInterrupted(Integer interrupted) {
        this.interrupted = interrupted;
    }

    public String getScoreJson() {
        return scoreJson;
    }

    public void setScoreJson(String scoreJson) {
        this.scoreJson = scoreJson;
    }

    public BigDecimal getScoreStd() {
        return scoreStd;
    }

    public void setScoreStd(BigDecimal scoreStd) {
        this.scoreStd = scoreStd;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}