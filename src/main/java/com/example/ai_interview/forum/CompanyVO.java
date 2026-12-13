package com.example.ai_interview.forum;

import java.util.List;

/** 公司联想结果（M5 13.9 节）。 */
public class CompanyVO {

    private Long id;
    private String name;
    private String industry;
    private String province;
    private String city;

    public CompanyVO() {
    }

    public CompanyVO(Long id, String name, String industry, String province, String city) {
        this.id = id;
        this.name = name;
        this.industry = industry;
        this.province = province;
        this.city = city;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIndustry() {
        return industry;
    }

    public void setIndustry(String industry) {
        this.industry = industry;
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

    public static final class IssueVO {

        private String name;
        private Integer mentionCount;
        private List<Long> samplePostIds;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public Integer getMentionCount() {
            return mentionCount;
        }

        public void setMentionCount(Integer mentionCount) {
            this.mentionCount = mentionCount;
        }

        public List<Long> getSamplePostIds() {
            return samplePostIds;
        }

        public void setSamplePostIds(List<Long> samplePostIds) {
            this.samplePostIds = samplePostIds;
        }
    }

    /** 公司聚合摘要（M5 13.7(2) 节）。 */
    public static final class SummaryVO {

        private Long companyId;
        private String companyName;
        private Integer postCount;
        private java.time.LocalDateTime generatedAt;
        private List<IssueVO> issues;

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

        public Integer getPostCount() {
            return postCount;
        }

        public void setPostCount(Integer postCount) {
            this.postCount = postCount;
        }

        public java.time.LocalDateTime getGeneratedAt() {
            return generatedAt;
        }

        public void setGeneratedAt(java.time.LocalDateTime generatedAt) {
            this.generatedAt = generatedAt;
        }

        public List<IssueVO> getIssues() {
            return issues;
        }

        public void setIssues(List<IssueVO> issues) {
            this.issues = issues;
        }
    }

    /** summary_v1 输出契约。 */
    public static final class SummaryResult {

        public List<IssueItem> issues;

        public static final class IssueItem {

            public String name;
            public Integer mentionCount;
            public List<Long> samplePostIds;
        }
    }
}