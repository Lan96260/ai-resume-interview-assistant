package com.example.ai_interview.market;

import java.util.List;

/**
 * 求职市场业务常量：岗位状态、投递状态、岗位分类、兼职类型、薪资单位、风控关键词。
 */
public final class MarketConstants {

    private MarketConstants() {
    }

    // ---------- 岗位状态 ----------
    public static final String JOB_DRAFT = "draft";
    public static final String JOB_PENDING = "pending";
    public static final String JOB_PUBLISHED = "published";
    public static final String JOB_OFFLINE = "offline";
    public static final String JOB_REJECTED = "rejected";

    // ---------- 投递状态 ----------
    public static final String APPLY_SUBMITTED = "submitted";
    public static final String APPLY_VIEWED = "viewed";
    public static final String APPLY_INTERVIEW_INVITED = "interview_invited";
    public static final String APPLY_HIRED = "hired";
    public static final String APPLY_REJECTED = "rejected";
    public static final String APPLY_WITHDRAWN = "withdrawn";

    // ---------- 兼职类型 ----------
    public static final List<String> WORK_TYPES = List.of(
            "part_time", "internship", "project", "full_time");

    // ---------- 岗位分类 ----------
    public static final List<String> CATEGORIES = List.of(
            "餐饮零售", "家教辅导", "技术研发", "市场营销", "行政助理",
            "物流配送", "设计创意", "翻译校对", "数据标注", "活动执行");

    // ---------- 薪资单位 ----------
    public static final List<String> PAY_UNITS = List.of("/时", "/天", "/月", "/单");

    // ---------- 风控关键词（命中即提升审核风险） ----------
    public static final List<String> RISK_KEYWORDS = List.of(
            "先交费", "押金", "培训费", "刷单", "传销", "日结300", "日结500",
            "高薪兼职", "轻松月入", "无需经验即可日赚", "投资", "发展下线", "买课");

    // ---------- 审核风险档位 ----------
    public static final String RISK_LOW = "low";
    public static final String RISK_MEDIUM = "medium";
    public static final String RISK_HIGH = "high";

    // 岗位举报状态
    public static final String REPORT_PENDING = "pending";
    public static final String REPORT_DONE = "done";

    // 企业资料审核状态
    public static final String AUDIT_PENDING = "pending";
    public static final String AUDIT_APPROVED = "approved";
    public static final String AUDIT_REJECTED = "rejected";
}