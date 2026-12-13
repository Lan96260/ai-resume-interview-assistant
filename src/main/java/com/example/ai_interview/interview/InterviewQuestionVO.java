package com.example.ai_interview.interview;

/** 面试题目出参。 */
public class InterviewQuestionVO {

    private Long id;
    private Integer seq;
    private String dimension;
    private String targetGap;
    private String content;
    private Long parentId;
    private Integer depth;
    private String audioUrl;
    /** 是否为追问 */
    private boolean isFollowup;

    public InterviewQuestionVO() {
    }

    public InterviewQuestionVO(InterviewQuestion q) {
        this.id = q.getId();
        this.seq = q.getSeq();
        this.dimension = q.getDimension();
        this.targetGap = q.getTargetGap();
        this.content = q.getContent();
        this.parentId = q.getParentId();
        this.depth = q.getDepth() == null ? 0 : q.getDepth();
        this.audioUrl = q.getAudioUrl();
        this.isFollowup = q.getDepth() != null && q.getDepth() > 0;
    }

    public InterviewQuestionVO(Long id, Integer seq, String dimension, String targetGap,
                               String content, Long parentId, Integer depth, String audioUrl) {
        this.id = id;
        this.seq = seq;
        this.dimension = dimension;
        this.targetGap = targetGap;
        this.content = content;
        this.parentId = parentId;
        this.depth = depth;
        this.audioUrl = audioUrl;
        this.isFollowup = depth != null && depth > 0;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getSeq() {
        return seq;
    }

    public void setSeq(Integer seq) {
        this.seq = seq;
    }

    public String getDimension() {
        return dimension;
    }

    public void setDimension(String dimension) {
        this.dimension = dimension;
    }

    public String getTargetGap() {
        return targetGap;
    }

    public void setTargetGap(String targetGap) {
        this.targetGap = targetGap;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Long getParentId() {
        return parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public Integer getDepth() {
        return depth;
    }

    public void setDepth(Integer depth) {
        this.depth = depth;
    }

    public String getAudioUrl() {
        return audioUrl;
    }

    public void setAudioUrl(String audioUrl) {
        this.audioUrl = audioUrl;
    }

    public boolean isFollowup() {
        return isFollowup;
    }

    public void setFollowup(boolean followup) {
        isFollowup = followup;
    }
}