package com.example.ai_interview.market;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 系统广播一次性下发记录（app_broadcast_record 表），biz_key 唯一防重复。 */
@TableName("app_broadcast_record")
public class AppBroadcastRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 广播业务键，如 welcome_broadcast_v1 */
    private String bizKey;

    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getBizKey() {
        return bizKey;
    }

    public void setBizKey(String bizKey) {
        this.bizKey = bizKey;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}