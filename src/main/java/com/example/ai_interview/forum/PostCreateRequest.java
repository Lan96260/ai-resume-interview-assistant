package com.example.ai_interview.forum;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 发帖请求（M5 13.9 节）。
 * tag: avoid 避雷 | interview 面经 | ask 提问；claimType: firsthand|heard|rumor（合规必选）。
 */
public class PostCreateRequest {

    /** 从公司联想选择；为空表示不绑定公司 */
    private Long companyId;

    /** 未选 companyId 时可填公司名，服务端归一化查重/建库 */
    private String companyName;

    private String jobTitle;

    @NotBlank(message = "请选择标签（避雷/面经/提问）")
    private String tag;

    @NotBlank(message = "标题不能为空")
    @Size(max = 120, message = "标题不能超过 120 字")
    private String title;

    @NotBlank(message = "正文不能为空")
    private String content;

    private String province;

    private String city;

    @NotBlank(message = "请选择陈述类型（亲历/听说/传闻）")
    private String claimType;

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

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = tag;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getProvince() {
        return province;
    }

    public void setProvince(String province) {
        this.province = province;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getClaimType() {
        return claimType;
    }

    public void setClaimType(String claimType) {
        this.claimType = claimType;
    }
}