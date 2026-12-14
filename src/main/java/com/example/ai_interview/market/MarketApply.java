package com.example.ai_interview.market;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 投递申请（market_apply 表），冗余岗位与公司快照字段（岗位下架后仍可展示）。
 * 状态流：submitted → viewed → interview_invited → hired；/ rejected(企业拒绝) / withdrawn(学生撤回)。
 */
@TableName("market_apply")
public class MarketApply {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 求职者用户 id */
    private Long userId;

    private Long jobId;

    /** 投递时选择的简历 id（resume 表，仅回传展示用，表结构不含该列，故标记为非映射字段） */
    @TableField(exist = false)
    private Long resumeId;

    /** 投递时的简历文件名快照（求职者删除简历后仍可查看） */
    private String resumeFileName;

    /** 投递时的简历文本快照（求职者删除简历后仍可查看） */
    private String resumeRawText;

    /** 投递次数（撤回/被拒后再次投递 +1） */
    private Integer applyCount;

    private String jobTitle;

    private Long companyId;

    private String companyName;

    private String logoText;

    private String logoColor;

    private String salaryText;

    private String workType;

    private String city;

    private String category;

    /** submitted|viewed|interview_invited|hired|rejected|withdrawn */
    private String status;

    private LocalDateTime applyAt;

    /** 最后进度更新时间（企业操作候选人状态时刷新） */
    private LocalDateTime lastUpdateAt;

    /** 企业备注（拒绝原因/面试时间等） */
    private String note;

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

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
    }

    public String getResumeFileName() {
        return resumeFileName;
    }

    public void setResumeFileName(String resumeFileName) {
        this.resumeFileName = resumeFileName;
    }

    public String getResumeRawText() {
        return resumeRawText;
    }

    public void setResumeRawText(String resumeRawText) {
        this.resumeRawText = resumeRawText;
    }

    public Integer getApplyCount() {
        return applyCount;
    }

    public void setApplyCount(Integer applyCount) {
        this.applyCount = applyCount;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getLogoText() {
        return logoText;
    }

    public void setLogoText(String logoText) {
        this.logoText = logoText;
    }

    public String getLogoColor() {
        return logoColor;
    }

    public void setLogoColor(String logoColor) {
        this.logoColor = logoColor;
    }

    public String getSalaryText() {
        return salaryText;
    }

    public void setSalaryText(String salaryText) {
        this.salaryText = salaryText;
    }

    public String getWorkType() {
        return workType;
    }

    public void setWorkType(String workType) {
        this.workType = workType;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getApplyAt() {
        return applyAt;
    }

    public void setApplyAt(LocalDateTime applyAt) {
        this.applyAt = applyAt;
    }

    public LocalDateTime getLastUpdateAt() {
        return lastUpdateAt;
    }

    public void setLastUpdateAt(LocalDateTime lastUpdateAt) {
        this.lastUpdateAt = lastUpdateAt;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}