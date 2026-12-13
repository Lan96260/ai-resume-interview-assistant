package com.example.ai_interview.interview;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** 「先生成汇总 JD（不开始面试）」请求体：仅需待汇总的收藏/投递岗位 id。 */
public class AggregateJdRequest {

    @NotEmpty(message = "请至少选择一个岗位 JD")
    private List<Long> jobIds;

    public List<Long> getJobIds() {
        return jobIds;
    }

    public void setJobIds(List<Long> jobIds) {
        this.jobIds = jobIds;
    }
}