package com.example.ai_interview.forum;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.ai.JsonGuard;
import com.example.ai_interview.ai.PromptLoader;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.jd.JobJdMapper;
import com.example.ai_interview.jd.CompanyNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 公司服务（M5 13.8 / 13.9 节）：联想搜索、查/建公司、AI 问题聚合（summary_v1）。
 * <p>company 表是全站点统一公司主键：JD、讨论区、面试报告共享；圈子聚合摘要按增量 5 条重算。</p>
 */
@Service
public class CompanyService {

    private static final Logger log = LoggerFactory.getLogger(CompanyService.class);

    /** 帖子数比生成时多出多少条才重算（说明书 13.7(2) 节，控成本） */
    private static final int REGEN_THRESHOLD = 5;

    private final CompanyMapper companyMapper;
    private final CompanyIssueSummaryMapper issueSummaryMapper;
    private final ForumPostMapper forumPostMapper;
    private final JsonGuard jsonGuard;
    private final PromptLoader promptLoader;

    public CompanyService(CompanyMapper companyMapper, CompanyIssueSummaryMapper issueSummaryMapper,
                          ForumPostMapper forumPostMapper, JsonGuard jsonGuard, PromptLoader promptLoader) {
        this.companyMapper = companyMapper;
        this.issueSummaryMapper = issueSummaryMapper;
        this.forumPostMapper = forumPostMapper;
        this.jsonGuard = jsonGuard;
        this.promptLoader = promptLoader;
    }

    /** 公司联想：normalized_name/name 前缀 + 包含，前 20 条。 */
    public List<CompanyVO> search(String keyword) {
        if (keyword == null || keyword.trim().length() < 2) {
            return List.of();
        }
        String norm = CompanyNormalizer.normalize(keyword);
        List<Company> rows = companyMapper.selectList(Wrappers.<Company>lambdaQuery()
                .and(q -> q.likeRight(Company::getNormalizedName, norm)
                        .or().likeRight(Company::getName, keyword.trim()))
                .orderByAsc(Company::getId)
                .last("LIMIT 20"));
        List<CompanyVO> out = new ArrayList<>();
        for (Company c : rows) {
            out.add(new CompanyVO(c.getId(), c.getName(), c.getIndustry(), c.getProvince(), c.getCity()));
        }
        return out;
    }

    /** 批量查公司（列表页按 company_id 一次性补齐公司名）。 */
    public List<Company> findBatch(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return companyMapper.selectBatchIds(ids);
    }

    /** 按 id 查公司（供帖子关联校验），不存在抛参数异常。 */
    public Company require(Long id) {
        Company c = companyMapper.selectById(id);
        if (c == null) {
            throw BizException.param("公司不存在");
        }
        return c;
    }

    /**
     * 查或建公司：按 normalized_name + city 匹配，匹配不到则新建。
     * 发帖时未选联想公司（companyId 为空）但填了公司名时走这里。
     */
    @Transactional
    public Company ensureByName(String rawName, String province, String city) {
        String norm = CompanyNormalizer.normalize(rawName);
        if (norm.isBlank()) {
            throw BizException.param("公司名不能为空");
        }
        Company exist = companyMapper.selectOne(Wrappers.<Company>lambdaQuery()
                .eq(Company::getNormalizedName, norm)
                .eq(Company::getCity, city == null ? "" : city)
                .last("LIMIT 1"));
        if (exist != null) {
            return exist;
        }
        Company c = new Company();
        c.setName(rawName.trim());
        c.setNormalizedName(norm);
        c.setProvince(province);
        c.setCity(city);
        c.setCreatedAt(LocalDateTime.now());
        try {
            companyMapper.insert(c);
        } catch (Exception e) {
            // 并发下冲突：唯一键 (normalized_name, city)，回查已有记录
            exist = companyMapper.selectOne(Wrappers.<Company>lambdaQuery()
                    .eq(Company::getNormalizedName, norm)
                    .eq(Company::getCity, city == null ? "" : city)
                    .last("LIMIT 1"));
            if (exist != null) {
                return exist;
            }
            throw BizException.server("公司保存失败");
        }
        return c;
    }

    /**
     * 公司问题聚合：读取 company_issue_summary，若为空或增量超阈值则调用 summary_v1 重算。
     * AI 失败时返回空 issues（不阻塞页面），下次访问再试。
     */
    public CompanyVO.SummaryVO getOrGenerateSummary(Long companyId) {
        Company company = companyMapper.selectById(companyId);
        if (company == null) {
            throw BizException.param("公司不存在");
        }
        long postCount = forumPostMapper.selectCount(Wrappers.<ForumPost>lambdaQuery()
                .eq(ForumPost::getCompanyId, companyId)
                .eq(ForumPost::getStatus, "published"));

        List<CompanyIssueSummary> rows = issueSummaryMapper.selectList(
                Wrappers.<CompanyIssueSummary>lambdaQuery()
                        .eq(CompanyIssueSummary::getCompanyId, companyId)
                        .orderByDesc(CompanyIssueSummary::getMentionCount));

        CompanyVO.SummaryVO vo = new CompanyVO.SummaryVO();
        vo.setCompanyId(companyId);
        vo.setCompanyName(company.getName());
        vo.setPostCount((int) postCount);
        if (rows.isEmpty()) {
            vo.setGeneratedAt(null);
            vo.setIssues(List.of());
        } else {
            int genCount = rows.get(0).getPostCountAtGenerate() == null ? 0 : rows.get(0).getPostCountAtGenerate();
            if (postCount > genCount + REGEN_THRESHOLD) {
                regenerate(company, postCount);
                rows = issueSummaryMapper.selectList(Wrappers.<CompanyIssueSummary>lambdaQuery()
                        .eq(CompanyIssueSummary::getCompanyId, companyId)
                        .orderByDesc(CompanyIssueSummary::getMentionCount));
            }
            vo.setIssues(toIssues(rows));
            vo.setGeneratedAt(rows.isEmpty() ? null : rows.get(0).getGeneratedAt());
        }
        return vo;
    }

    /** 首次/增量重算聚合（手册 13.7(2)）。 */
    @Transactional
    protected void regenerate(Company company, long postCount) {
        List<ForumPost> latest = forumPostMapper.selectList(Wrappers.<ForumPost>lambdaQuery()
                .eq(ForumPost::getCompanyId, company.getId())
                .eq(ForumPost::getStatus, "published")
                .orderByDesc(ForumPost::getCreatedAt)
                .last("LIMIT 50"));
        if (latest.isEmpty()) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (ForumPost p : latest) {
            String content = abbrev(p.getContent(), 120);
            sb.append(p.getId()).append("|").append(abbrev(p.getTitle(), 40)).append("|").append(content).append("\n");
        }
        String prompt = promptLoader.render("summary_v1", Map.of(
                "company", company.getName(),
                "postCount", String.valueOf(postCount),
                "posts", sb.toString()));
        CompanyVO.SummaryResult result = null;
        try {
            result = jsonGuard.callJson(prompt, CompanyVO.SummaryResult.class, "summary");
        } catch (Exception e) {
            log.warn("summary_v1 failed for company {}: {}", company.getId(), e.getMessage());
        }
        if (result == null || result.issues == null || result.issues.isEmpty()) {
            return;
        }
        // 清旧写新，保证幂等
        issueSummaryMapper.delete(Wrappers.<CompanyIssueSummary>lambdaQuery()
                .eq(CompanyIssueSummary::getCompanyId, company.getId()));
        for (CompanyVO.SummaryResult.IssueItem item : result.issues) {
            if (item.name == null || item.name.isBlank()) {
                continue;
            }
            CompanyIssueSummary row = new CompanyIssueSummary();
            row.setCompanyId(company.getId());
            row.setIssue(item.name.trim());
            row.setMentionCount(item.mentionCount == null ? 0 : item.mentionCount);
            row.setSamplePostIds(joinIds(item.samplePostIds));
            row.setPostCountAtGenerate((int) postCount);
            row.setGeneratedAt(LocalDateTime.now());
            issueSummaryMapper.insert(row);
        }
    }

    private List<CompanyVO.IssueVO> toIssues(List<CompanyIssueSummary> rows) {
        List<CompanyVO.IssueVO> out = new ArrayList<>();
        for (CompanyIssueSummary r : rows) {
            CompanyVO.IssueVO iv = new CompanyVO.IssueVO();
            iv.setName(r.getIssue());
            iv.setMentionCount(r.getMentionCount());
            iv.setSamplePostIds(parseIds(r.getSamplePostIds()));
            out.add(iv);
        }
        return out;
    }

    private String joinIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Long id : ids) {
            if (id != null) {
                if (!sb.isEmpty()) {
                    sb.append(",");
                }
                sb.append(id);
            }
        }
        return sb.toString();
    }

    private List<Long> parseIds(String s) {
        List<Long> out = new ArrayList<>();
        if (s == null || s.isBlank()) {
            return out;
        }
        for (String part : s.split(",")) {
            try {
                out.add(Long.parseLong(part.trim()));
            } catch (NumberFormatException ignored) {
                // 跳过非法 id
            }
        }
        return out;
    }

    private String abbrev(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}