package com.example.ai_interview.jd;

import java.util.List;

/** 匹配结果（5.3 节接口契约）。 */
public class MatchResultVO {

    /** 综合匹配分 0-100 */
    private int score;
    private List<CapabilityItem> covered;
    private List<GapItem> gaps;
    /** 该公司讨论区联动（M5 13.9 节）：帖子数与高频吐槽最多 3 条 */
    private CommunityBlock community;

    public MatchResultVO() {
    }

    public MatchResultVO(int score, List<CapabilityItem> covered, List<GapItem> gaps) {
        this.score = score;
        this.covered = covered;
        this.gaps = gaps;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public List<CapabilityItem> getCovered() {
        return covered;
    }

    public void setCovered(List<CapabilityItem> covered) {
        this.covered = covered;
    }

    public List<GapItem> getGaps() {
        return gaps;
    }

    public void setGaps(List<GapItem> gaps) {
        this.gaps = gaps;
    }

    public CommunityBlock getCommunity() {
        return community;
    }

    public void setCommunity(CommunityBlock community) {
        this.community = community;
    }

    public record CapabilityItem(String capability, double weight, Long evidenceEventId) {
    }

    public record GapItem(String capability, double weight, String suggestion) {
    }

    /** 公司讨论区联动块（M5 13.9 节）：postCount 帖子数，topIssues 最多 3 条高频问题。 */
    public record CommunityBlock(int postCount, List<String> topIssues) {
    }
}