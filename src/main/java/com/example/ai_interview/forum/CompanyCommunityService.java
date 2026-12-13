package com.example.ai_interview.forum;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.jd.MatchResultVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 公司讨论区联动（M5 13.9 (3) 节）：按公司取已发布帖子数与高频问题，
 * 供 /api/match 返回 community 字段。只按 companyId 聚合，不过滤城市。
 */
@Component
public class CompanyCommunityService {

    private final CompanyMapper companyMapper;
    private final ForumPostMapper postMapper;
    private final CompanyIssueSummaryMapper summaryMapper;

    public CompanyCommunityService(CompanyMapper companyMapper, ForumPostMapper postMapper,
                                   CompanyIssueSummaryMapper summaryMapper) {
        this.companyMapper = companyMapper;
        this.postMapper = postMapper;
        this.summaryMapper = summaryMapper;
    }

    /** 按公司名（normalized_name）查该公司讨论区联动信息。 */
    public MatchResultVO.CommunityBlock resolveByNormalizedCompany(String normalizedName) {
        if (normalizedName == null || normalizedName.isBlank()) {
            return new MatchResultVO.CommunityBlock(0, List.of());
        }
        Company company = companyMapper.selectOne(Wrappers.<Company>lambdaQuery()
                .eq(Company::getNormalizedName, normalizedName)
                .last("LIMIT 1"));
        if (company == null) {
            return new MatchResultVO.CommunityBlock(0, List.of());
        }
        long postCount = postMapper.selectCount(Wrappers.<ForumPost>lambdaQuery()
                .eq(ForumPost::getCompanyId, company.getId())
                .eq(ForumPost::getStatus, "published"));
        List<CompanyIssueSummary> rows = summaryMapper.selectList(Wrappers.<CompanyIssueSummary>lambdaQuery()
                .eq(CompanyIssueSummary::getCompanyId, company.getId())
                .orderByDesc(CompanyIssueSummary::getMentionCount)
                .last("LIMIT 3"));
        List<String> topIssues = new ArrayList<>();
        for (CompanyIssueSummary r : rows) {
            topIssues.add(r.getIssue());
        }
        return new MatchResultVO.CommunityBlock((int) postCount, topIssues);
    }
}