package com.example.ai_interview.market;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ai_interview.auth.User;
import com.example.ai_interview.auth.UserMapper;
import com.example.ai_interview.auth.UserVO;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.forum.PageResult;
import com.example.ai_interview.resume.Resume;
import com.example.ai_interview.resume.ResumeMapper;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 企业端服务：企业资料、岗位草稿/编辑/提交审核/下架、候选人管理、企业看板。
 */
@Service
public class MarketCompanyService {

    private final MarketJobMapper jobMapper;
    private final MarketApplyMapper applyMapper;
    private final MarketJobAuditMapper auditMapper;
    private final MarketFollowMapper followMapper;
    private final MarketFavoriteMapper favoriteMapper;
    private final MarketCandidateFavoriteMapper candidateFavoriteMapper;
    private final MarketUserBlacklistMapper blacklistMapper;
    private final MarketCompanyBlacklistMapper companyBlacklistMapper;
    private final MarketConversationMapper conversationMapper;
    private final MarketChatMessageMapper messageMapper;
    private final UserMapper userMapper;
    private final ResumeMapper resumeMapper;
    private final ObjectMapper objectMapper;

    public MarketCompanyService(MarketJobMapper jobMapper,
                                MarketApplyMapper applyMapper,
                                MarketJobAuditMapper auditMapper,
                                MarketFollowMapper followMapper,
                                MarketFavoriteMapper favoriteMapper,
                                MarketCandidateFavoriteMapper candidateFavoriteMapper,
                                MarketUserBlacklistMapper blacklistMapper,
                                MarketCompanyBlacklistMapper companyBlacklistMapper,
                                MarketConversationMapper conversationMapper,
                                MarketChatMessageMapper messageMapper,
                                UserMapper userMapper,
                                ResumeMapper resumeMapper,
                                ObjectMapper objectMapper) {
        this.jobMapper = jobMapper;
        this.applyMapper = applyMapper;
        this.auditMapper = auditMapper;
        this.followMapper = followMapper;
        this.favoriteMapper = favoriteMapper;
        this.candidateFavoriteMapper = candidateFavoriteMapper;
        this.blacklistMapper = blacklistMapper;
        this.companyBlacklistMapper = companyBlacklistMapper;
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
        this.userMapper = userMapper;
        this.resumeMapper = resumeMapper;
        this.objectMapper = objectMapper;
    }

    // ---------- 企业资料 ----------

    /** 企业账号自身资料（含关注者数与在招岗位数、行业多选、营业执照、审核状态）。 */
    public Map<String, Object> profile() {
        Long uid = companyId();
        User company = userMapper.selectById(uid);
        Map<String, Object> m = new HashMap<>();
        m.put("id", company.getId());
        m.put("email", company.getEmail());
        m.put("companyName", company.getCompanyName());
        m.put("nickname", company.getNickname());
        m.put("industry", company.getIndustry());
        m.put("industryList", parseJsonList(company.getIndustryList()));
        m.put("companyDesc", company.getCompanyDesc());
        m.put("avatarColor", company.getAvatarColor());
        m.put("avatarUrl", company.getAvatarUrl());
        m.put("businessLicenseUrl", company.getBusinessLicenseUrl());
        m.put("auditStatus", company.getAuditStatus());
        m.put("auditReason", company.getAuditReason());
        m.put("contactName", company.getContactName());
        m.put("contactPhone", company.getContactPhone());
        m.put("followerCount", followMapper.selectCount(Wrappers.<MarketFollow>lambdaQuery()
                .eq(MarketFollow::getCompanyId, uid)));
        m.put("activeJobCount", jobMapper.selectCount(Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getCompanyId, uid)
                .eq(MarketJob::getStatus, MarketConstants.JOB_PUBLISHED)));
        return m;
    }

    /** 更新企业资料（名称/行业多选/简介/营业执照等），保存即提交管理员审核（audit_status=pending）。
     *  未通过审核的企业不能发布岗位。 */
    public User updateProfile(CompanyProfileUpdateRequest req) {
        Long uid = companyId();
        User company = userMapper.selectById(uid);
        boolean changed = false;
        if (req.getCompanyName() != null && !req.getCompanyName().isBlank()) {
            company.setCompanyName(req.getCompanyName().trim());
            company.setNickname(req.getCompanyName().trim());
            changed = true;
        }
        if (req.getIndustryList() != null && !req.getIndustryList().isEmpty()) {
            if (req.getIndustryList().size() > 3) {
                throw BizException.param("最多选择 3 个行业");
            }
            Set<String> uniq = req.getIndustryList().stream().filter(s -> s != null && !s.isBlank())
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            if (uniq.isEmpty()) {
                throw BizException.param("请至少选择 1 个行业");
            }
            company.setIndustryList(toJson(uniq));
            company.setIndustry(new ArrayList<>(uniq).get(0));
            changed = true;
        }
        if (req.getCompanyDesc() != null) {
            company.setCompanyDesc(req.getCompanyDesc().trim());
            changed = true;
        }
        if (req.getAvatarColor() != null) {
            company.setAvatarColor(req.getAvatarColor());
            changed = true;
        }
        if (req.getAvatarUrl() != null) {
            company.setAvatarUrl(req.getAvatarUrl());
            changed = true;
        }
        if (req.getBusinessLicenseUrl() != null) {
            company.setBusinessLicenseUrl(req.getBusinessLicenseUrl());
            changed = true;
        }
        if (req.getContactName() != null) {
            company.setContactName(req.getContactName().trim());
            changed = true;
        }
        if (req.getContactPhone() != null) {
            company.setContactPhone(req.getContactPhone().trim());
            changed = true;
        }
        company.setAuditStatus("pending");
        company.setAuditReason(null);
        userMapper.updateById(company);
        return company;
    }

    // ---------- 岗位管理 ----------

    /** 我的岗位列表（全状态，最近更新在前），支持按状态筛选。 */
    public PageResult<JobVO> myJobs(String status, int page, int size) {
        Long uid = companyId();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        var wrapper = Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getCompanyId, uid)
                .eq(status != null && !status.isBlank(), MarketJob::getStatus, status)
                .orderByDesc(MarketJob::getUpdatedAt);
        Page<MarketJob> p = jobMapper.selectPage(new Page<>(page, size), wrapper);
        List<JobVO> records = p.getRecords().stream()
                .map(j -> new MarketJobConverter(objectMapper).toFullVO(j))
                .collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /** 岗位详情（含已驳回原因），仅供本企业查看。 */
    public JobVO jobDetail(Long jobId) {
        Long uid = companyId();
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null || !job.getCompanyId().equals(uid)) {
            throw BizException.forbidden("无权查看该岗位");
        }
        return new MarketJobConverter(objectMapper).toFullVO(job);
    }

    /** 创建岗位（存为草稿）。 */
    public JobVO createJob(JobCreateRequest req) {
        Long uid = companyId();
        User company = userMapper.selectById(uid);
        MarketJob job = new MarketJob();
        job.setCompanyId(uid);
        String companyName = company.getCompanyName() == null ? company.getNickname() : company.getCompanyName();
        job.setCompanyName(companyName);
        job.setLogoText(logoText(company));
        job.setLogoColor(company.getAvatarColor() == null ? "accent" : company.getAvatarColor());
        job.setStatus(MarketConstants.JOB_DRAFT);
        applyRequest(job, req);
        job.setPublishCount(0);
        job.setApplyCount(0);
        job.setFavoriteCount(0);
        job.setViewCount(0);
        job.setCreatedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        jobMapper.insert(job);
        return new MarketJobConverter(objectMapper).toFullVO(job);
    }

    /** 编辑草稿/被驳回岗位（published 不允许直接编辑，需先下架）。 */
    public JobVO updateJob(Long jobId, JobCreateRequest req) {
        Long uid = companyId();
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null || !job.getCompanyId().equals(uid)) {
            throw BizException.forbidden("无权修改该岗位");
        }
        if (!MarketConstants.JOB_DRAFT.equals(job.getStatus())
                && !MarketConstants.JOB_REJECTED.equals(job.getStatus())) {
            throw BizException.param("仅草稿或被驳回的岗位可编辑，请先下架在招岗位");
        }
        applyRequest(job, req);
        job.setUpdatedAt(LocalDateTime.now());
        jobMapper.updateById(job);
        return new MarketJobConverter(objectMapper).toFullVO(job);
    }

    /** 提交审核：draft/rejected/offline 可提交，创建审核记录，状态置 pending。
     *  企业资料必须已通过管理员审核（audit_status=approved）才能发布岗位。 */
    @Transactional
    public JobVO submitForAudit(Long jobId) {
        Long uid = companyId();
        User company = userMapper.selectById(uid);
        if (company != null && !"approved".equals(company.getAuditStatus())) {
            throw BizException.param("企业资料未通过管理员审核，无法发布岗位，请先在「企业管理-编辑企业资料」提交资料审核");
        }
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null || !job.getCompanyId().equals(uid)) {
            throw BizException.forbidden("无权操作该岗位");
        }
        if (MarketConstants.JOB_PUBLISHED.equals(job.getStatus())
                || MarketConstants.JOB_PENDING.equals(job.getStatus())) {
            throw BizException.param("该岗位当前状态不可提交审核");
        }
        MarketJobAudit audit = new MarketJobAudit();
        audit.setJobId(job.getId());
        audit.setTitle(job.getTitle());
        audit.setCompanyId(uid);
        audit.setCompanyName(job.getCompanyName());
        audit.setCategory(job.getCategory());
        audit.setSubmitAt(LocalDateTime.now());
        audit.setStatus("pending");
        audit.setRisk(riskLevel(job));
        auditMapper.insert(audit);

        job.setStatus(MarketConstants.JOB_PENDING);
        job.setPublishCount((job.getPublishCount() == null ? 0 : job.getPublishCount()) + 1);
        job.setPublishedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        jobMapper.updateById(job);
        return new MarketJobConverter(objectMapper).toFullVO(job);
    }

    /** 下架在招岗位：published → offline，候选人与会话不受影响。 */
    public JobVO offline(Long jobId) {
        Long uid = companyId();
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null || !job.getCompanyId().equals(uid)) {
            throw BizException.forbidden("无权操作该岗位");
        }
        if (!MarketConstants.JOB_PUBLISHED.equals(job.getStatus())) {
            throw BizException.param("仅可在招岗位下架");
        }
        job.setStatus(MarketConstants.JOB_OFFLINE);
        job.setUpdatedAt(LocalDateTime.now());
        jobMapper.updateById(job);
        return new MarketJobConverter(objectMapper).toFullVO(job);
    }

    // ---------- 候选人 ----------

    /** 候选人列表：本企业全部投递，可筛岗位/状态。 */
    public PageResult<ApplyVO> candidates(Long jobId, String status, int page, int size) {
        Long uid = companyId();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        var wrapper = Wrappers.<MarketApply>lambdaQuery()
                .eq(MarketApply::getCompanyId, uid)
                .eq(jobId != null, MarketApply::getJobId, jobId)
                .eq(status != null && !status.isBlank(), MarketApply::getStatus, status)
                .orderByDesc(MarketApply::getApplyAt);
        Page<MarketApply> p = applyMapper.selectPage(new Page<>(page, size), wrapper);
        List<ApplyVO> records = p.getRecords().stream()
                .map(a -> toApplyVO(a)).collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /**
     * 候选人状态操作：submitted→viewed/interview_invited/hired/rejected。
     * 终态（hired/rejected）不可再推进。
     */
    @Transactional
    public ApplyVO candidateAction(Long applyId, CandidateActionRequest req) {
        Long uid = companyId();
        if (req.getStatus() == null || req.getStatus().isBlank()) {
            throw BizException.param("请选择候选人操作");
        }
        MarketApply apply = applyMapper.selectById(applyId);
        if (apply == null || !apply.getCompanyId().equals(uid)) {
            throw BizException.forbidden("无权操作该候选人");
        }
        String target = req.getStatus().trim();
        boolean allowed = MarketConstants.APPLY_VIEWED.equals(target)
                || MarketConstants.APPLY_INTERVIEW_INVITED.equals(target)
                || MarketConstants.APPLY_HIRED.equals(target)
                || MarketConstants.APPLY_REJECTED.equals(target);
        if (!allowed) {
            throw BizException.param("非法的候选人操作");
        }
        if (MarketConstants.APPLY_WITHDRAWN.equals(apply.getStatus())
                || MarketConstants.APPLY_HIRED.equals(apply.getStatus())) {
            throw BizException.param("该投递已是终态，不可再操作");
        }
        apply.setStatus(target);
        apply.setLastUpdateAt(LocalDateTime.now());
        if (req.getNote() != null && !req.getNote().isBlank()) {
            apply.setNote(req.getNote().trim());
        }
        applyMapper.updateById(apply);
        return toApplyVO(apply);
    }

    // ---------- 企业看板 ----------

    /** 企业看板：岗位各状态数、投递统计、今日新增。 */
    public Map<String, Object> stats() {
        Long uid = companyId();
        Map<String, Object> m = new HashMap<>();

        long draft = jobMapper.selectCount(Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getCompanyId, uid).eq(MarketJob::getStatus, MarketConstants.JOB_DRAFT));
        long pending = jobMapper.selectCount(Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getCompanyId, uid).eq(MarketJob::getStatus, MarketConstants.JOB_PENDING));
        long published = jobMapper.selectCount(Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getCompanyId, uid).eq(MarketJob::getStatus, MarketConstants.JOB_PUBLISHED));
        long offline = jobMapper.selectCount(Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getCompanyId, uid).eq(MarketJob::getStatus, MarketConstants.JOB_OFFLINE));
        long rejected = jobMapper.selectCount(Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getCompanyId, uid).eq(MarketJob::getStatus, MarketConstants.JOB_REJECTED));
        m.put("jobs", Map.of("draft", draft, "pending", pending, "published", published,
                "offline", offline, "rejected", rejected));

        long totalApplies = applyMapper.selectCount(Wrappers.<MarketApply>lambdaQuery()
                .eq(MarketApply::getCompanyId, uid));
        long newApplies = applyMapper.selectCount(Wrappers.<MarketApply>lambdaQuery()
                .eq(MarketApply::getCompanyId, uid)
                .ge(MarketApply::getApplyAt, LocalDateTime.now().withHour(0).withMinute(0).withSecond(0)));
        m.put("totalApplies", totalApplies);
        m.put("todayApplies", newApplies);

        Map<String, Long> byStatus = applyMapper.selectList(Wrappers.<MarketApply>lambdaQuery()
                        .eq(MarketApply::getCompanyId, uid)).stream()
                .filter(a -> a.getStatus() != null)
                .collect(Collectors.groupingBy(MarketApply::getStatus, Collectors.counting()));
        m.put("applyByStatus", byStatus);

        Long followers = followMapper.selectCount(Wrappers.<MarketFollow>lambdaQuery()
                .eq(MarketFollow::getCompanyId, uid));
        m.put("followers", followers);
        m.put("profile", profile());
        return m;
    }

    // ---------- 数据看板 ----------

    /** 企业数据看板：近 7 天收到的投递按日期统计（含空缺日期补 0），用于折线图。 */
    public List<Map<String, Object>> applyTrend() {
        Long uid = companyId();
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            LocalDateTime start = day.atStartOfDay();
            LocalDateTime end = day.plusDays(1).atStartOfDay();
            long count = applyMapper.selectCount(Wrappers.<MarketApply>lambdaQuery()
                    .eq(MarketApply::getCompanyId, uid)
                    .ge(MarketApply::getApplyAt, start)
                    .lt(MarketApply::getApplyAt, end));
            Map<String, Object> point = new java.util.LinkedHashMap<>();
            point.put("date", day.format(DateTimeFormatter.ofPattern("MM-dd")));
            point.put("dateKey", day.toString());
            point.put("count", count);
            result.add(point);
        }
        return result;
    }

    // ---------- 人才市场 ----------

    /** 求职者列表（人才市场）：展示求职者公开资料（已拉黑的求职者不再展示），可按昵称/学校/专业/技能关键词搜索。 */
    public PageResult<CandidateVO> candidatesMarket(String keyword, Long favorite,
                                                    int page, int size) {
        Long uid = companyId();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && kw.length() > 50) {
            throw BizException.param("搜索关键词最多 50 字");
        }
        Set<Long> blackIds = companyBlacklistIds(uid);
        var wrapper = Wrappers.<User>lambdaQuery()
                .eq(User::getRole, "user")
                .eq(User::getStatus, "active")
                .notIn(!blackIds.isEmpty(), User::getId, blackIds)
                .and(kw != null && !kw.isEmpty(), w -> w
                        .like(User::getNickname, kw).or()
                        .like(User::getSchool, kw).or()
                        .like(User::getMajor, kw))
                .orderByDesc(User::getCreatedAt);
        Page<User> p = userMapper.selectPage(new Page<>(page, size), wrapper);
        Set<Long> favIds = new java.util.HashSet<>();
        if (favorite != null && favorite == 1) {
            candidateFavoriteMapper.selectList(Wrappers.<MarketCandidateFavorite>lambdaQuery()
                            .eq(MarketCandidateFavorite::getCompanyId, uid))
                    .forEach(f -> favIds.add(f.getStudentId()));
            wrapper = Wrappers.<User>lambdaQuery()
                    .eq(User::getRole, "user")
                    .in(User::getId, favIds.isEmpty() ? List.of(-1L) : new ArrayList<>(favIds))
                    .notIn(!blackIds.isEmpty(), User::getId, blackIds)
                    .orderByDesc(User::getCreatedAt);
            p = userMapper.selectPage(new Page<>(page, size), wrapper);
        }
        List<CandidateVO> records = p.getRecords().stream()
                .map(u -> toCandidateVO(u, uid))
                .collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /** 求职者详情（人才市场）：公开资料 + 在招相关统计 + 是否已收藏 + 是否已被拉黑。 */
    public Map<String, Object> candidateDetail(Long userId) {
        Long uid = companyId();
        User student = userMapper.selectById(userId);
        if (student == null || !"user".equals(student.getRole())) {
            throw BizException.param("求职者不存在");
        }
        CandidateVO vo = toCandidateVO(student, uid);
        Map<String, Object> m = new HashMap<>();
        m.put("candidate", vo);
        m.put("favorited", candidateFavoriteMapper.selectCount(Wrappers.<MarketCandidateFavorite>lambdaQuery()
                .eq(MarketCandidateFavorite::getCompanyId, uid)
                .eq(MarketCandidateFavorite::getStudentId, userId)) > 0);
        m.put("blacklisted", companyBlacklistMapper.selectCount(Wrappers.<MarketCompanyBlacklist>lambdaQuery()
                .eq(MarketCompanyBlacklist::getCompanyId, uid)
                .eq(MarketCompanyBlacklist::getStudentId, userId)) > 0);
        m.put("appliedJobs", applyMapper.selectCount(Wrappers.<MarketApply>lambdaQuery()
                .eq(MarketApply::getCompanyId, uid)
                .eq(MarketApply::getUserId, userId)));
        return m;
    }

    // ---------- 企业拉黑求职者（黑名单管理） ----------

    /** 将求职者加入黑名单（幂等）：加入后该求职者不再出现在本企业的人才市场。 */
    @Transactional
    public boolean blacklistCandidate(Long userId) {
        Long uid = companyId();
        User student = userMapper.selectById(userId);
        if (student == null || !"user".equals(student.getRole())) {
            throw BizException.param("求职者不存在");
        }
        MarketCompanyBlacklist exist = companyBlacklistMapper.selectOne(
                Wrappers.<MarketCompanyBlacklist>lambdaQuery()
                        .eq(MarketCompanyBlacklist::getCompanyId, uid)
                        .eq(MarketCompanyBlacklist::getStudentId, userId));
        if (exist != null) {
            return false;
        }
        MarketCompanyBlacklist b = new MarketCompanyBlacklist();
        b.setCompanyId(uid);
        b.setStudentId(userId);
        b.setCreatedAt(LocalDateTime.now());
        companyBlacklistMapper.insert(b);
        return true;
    }

    /** 黑名单列表（企业端）分页：展示被本企业拉黑的求职者公开资料。 */
    public PageResult<CandidateVO> candidateBlacklist(int page, int size) {
        Long uid = companyId();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        Page<MarketCompanyBlacklist> p = companyBlacklistMapper.selectPage(new Page<>(page, size),
                Wrappers.<MarketCompanyBlacklist>lambdaQuery()
                        .eq(MarketCompanyBlacklist::getCompanyId, uid)
                        .orderByDesc(MarketCompanyBlacklist::getCreatedAt));
        List<Long> ids = p.getRecords().stream().map(MarketCompanyBlacklist::getStudentId).toList();
        List<CandidateVO> records = Collections.emptyList();
        if (!ids.isEmpty()) {
            Map<Long, User> userMap = userMapper.selectBatchIds(ids).stream()
                    .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a, LinkedHashMap::new));
            records = ids.stream()
                    .filter(userMap::containsKey)
                    .map(id -> toCandidateVO(userMap.get(id), uid))
                    .collect(Collectors.toList());
        }
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /** 批量移出黑名单（仅限本企业拉黑的数据），返回成功移出条数。 */
    @Transactional
    public int removeBlacklist(List<Long> studentIds) {
        Long uid = companyId();
        if (studentIds == null || studentIds.isEmpty()) {
            throw BizException.param("请选择要移出的求职者");
        }
        return companyBlacklistMapper.delete(Wrappers.<MarketCompanyBlacklist>lambdaQuery()
                .eq(MarketCompanyBlacklist::getCompanyId, uid)
                .in(MarketCompanyBlacklist::getStudentId, studentIds));
    }

    private Set<Long> companyBlacklistIds(Long uid) {
        return companyBlacklistMapper.selectList(Wrappers.<MarketCompanyBlacklist>lambdaQuery()
                        .eq(MarketCompanyBlacklist::getCompanyId, uid))
                .stream()
                .map(MarketCompanyBlacklist::getStudentId)
                .collect(Collectors.toSet());
    }

    /** 收藏/取消收藏候选人（幂等切换），返回当前是否已收藏。 */
    @Transactional
    public boolean toggleCandidateFavorite(Long userId) {
        Long uid = companyId();
        User student = userMapper.selectById(userId);
        if (student == null || !"user".equals(student.getRole())) {
            throw BizException.param("求职者不存在");
        }
        MarketCandidateFavorite exist = candidateFavoriteMapper.selectOne(
                Wrappers.<MarketCandidateFavorite>lambdaQuery()
                        .eq(MarketCandidateFavorite::getCompanyId, uid)
                        .eq(MarketCandidateFavorite::getStudentId, userId));
        if (exist != null) {
            candidateFavoriteMapper.deleteById(exist.getId());
            return false;
        }
        MarketCandidateFavorite f = new MarketCandidateFavorite();
        f.setCompanyId(uid);
        f.setStudentId(userId);
        f.setCreatedAt(LocalDateTime.now());
        candidateFavoriteMapper.insert(f);
        return true;
    }

    /** 我收藏的候选人（企业端）分页列表。 */
    public PageResult<CandidateVO> myCandidateFavorites(int page, int size) {
        Long uid = companyId();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        Page<MarketCandidateFavorite> p = candidateFavoriteMapper.selectPage(new Page<>(page, size),
                Wrappers.<MarketCandidateFavorite>lambdaQuery()
                        .eq(MarketCandidateFavorite::getCompanyId, uid)
                        .orderByDesc(MarketCandidateFavorite::getCreatedAt));
        List<Long> ids = p.getRecords().stream().map(MarketCandidateFavorite::getStudentId).toList();
        List<CandidateVO> records = ids.isEmpty() ? Collections.emptyList()
                : userMapper.selectBatchIds(ids).stream()
                .map(u -> toCandidateVO(u, uid))
                .collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    private CandidateVO toCandidateVO(User u, Long companyId) {
        CandidateVO vo = new CandidateVO();
        vo.setId(u.getId());
        vo.setNickname(u.getNickname());
        vo.setAvatarColor(u.getAvatarColor() == null ? "accent" : u.getAvatarColor());
        vo.setAvatarUrl(u.getAvatarUrl());
        vo.setSchool(u.getSchool());
        vo.setMajor(u.getMajor());
        vo.setPhone(u.getPhone());
        vo.setCreatedAt(u.getCreatedAt());
        vo.setFavorited(candidateFavoriteMapper.selectCount(Wrappers.<MarketCandidateFavorite>lambdaQuery()
                .eq(MarketCandidateFavorite::getCompanyId, companyId)
                .eq(MarketCandidateFavorite::getStudentId, u.getId())) > 0);
        vo.setApplyCount(applyMapper.selectCount(Wrappers.<MarketApply>lambdaQuery()
                .eq(MarketApply::getUserId, u.getId())));
        return vo;
    }

    // ---------- 内部工具 ----------

    /** 把请求字段写入岗位（校验 + 统一默认），并生成薪资展示文案。 */
    private void applyRequest(MarketJob job, JobCreateRequest req) {
        if (req.getTitle() == null || req.getTitle().isBlank()) {
            throw BizException.param("请填写岗位名称");
        }
        if (req.getTitle().length() > 60) {
            throw BizException.param("岗位名称过长");
        }
        if (req.getCategory() == null || !MarketConstants.CATEGORIES.contains(req.getCategory())) {
            throw BizException.param("请选择有效岗位分类");
        }
        if (req.getWorkType() == null || !MarketConstants.WORK_TYPES.contains(req.getWorkType())) {
            throw BizException.param("请选择有效工作类型");
        }
        if (req.getCity() == null || req.getCity().isBlank()) {
            throw BizException.param("请填写工作城市");
        }
        if (req.getDescription() == null || req.getDescription().isBlank()) {
            throw BizException.param("请填写岗位描述");
        }
        if (req.getSalaryMin() == null && req.getSalaryMax() == null) {
            throw BizException.param("请填写薪资范围");
        }
        if (req.getSalaryMin() != null && req.getSalaryMax() != null
                && req.getSalaryMin().compareTo(req.getSalaryMax()) > 0) {
            throw BizException.param("最低薪资不能高于最高薪资");
        }
        String payUnit = req.getPayUnit() == null || req.getPayUnit().isBlank()
                ? "/天" : req.getPayUnit();
        if (!MarketConstants.PAY_UNITS.contains(payUnit)) {
            throw BizException.param("非法的薪资单位");
        }
        job.setTitle(req.getTitle().trim());
        job.setCategory(req.getCategory());
        job.setWorkType(req.getWorkType());
        job.setSalaryMin(req.getSalaryMin());
        job.setSalaryMax(req.getSalaryMax());
        job.setPayUnit(payUnit);
        job.setSalaryText(MarketService.salaryText(req.getSalaryMin(), req.getSalaryMax(), payUnit));
        job.setCity(req.getCity().trim());
        job.setDistrict(req.getDistrict() == null ? null : req.getDistrict().trim());
        job.setLocationText(req.getLocationText() == null ? null : req.getLocationText().trim());
        job.setDescription(req.getDescription().trim());
        job.setTags(toJsonList(req.getTags()));
        job.setRequirements(toJsonList(req.getRequirements()));
        Integer hiring = req.getHiringCount() == null ? 1 : req.getHiringCount();
        job.setHiringCount(Math.max(1, Math.min(99, hiring)));
    }

    /** 简单启发式风控：命中关键词越多风险越高。 */
    private String riskLevel(MarketJob job) {
        String text = String.join(" ",
                List.of(job.getTitle(), job.getDescription(), job.getTags() == null ? "" : job.getTags()));
        int hits = 0;
        for (String kw : MarketConstants.RISK_KEYWORDS) {
            if (text.contains(kw)) {
                hits++;
            }
        }
        if (hits >= 2) {
            return MarketConstants.RISK_HIGH;
        }
        if (hits == 1) {
            return MarketConstants.RISK_MEDIUM;
        }
        return MarketConstants.RISK_LOW;
    }

    private String toJsonList(List<String> list) {
        if (list == null || list.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            return "[]";
        }
    }

    private String toJson(Set<String> set) {
        if (set == null || set.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(new ArrayList<>(set));
        } catch (Exception e) {
            return "[]";
        }
    }

    /** 解析 JSON 数组字符串为 List<String>，失败返回空列表。 */
    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private Long companyId() {
        Long uid = UserContext.getUserId();
        if (uid == null) {
            throw BizException.unauthorized("请先登录");
        }
        User u = userMapper.selectById(uid);
        if (u == null || !"company".equals(u.getRole())) {
            throw BizException.forbidden("仅企业账号可操作");
        }
        return uid;
    }

    private ApplyVO toApplyVO(MarketApply a) {
        ApplyVO vo = new ApplyVO();
        vo.setId(a.getId());
        vo.setUserId(a.getUserId());
        vo.setJobId(a.getJobId());
        vo.setJobTitle(a.getJobTitle());
        vo.setCompanyId(a.getCompanyId());
        vo.setCompanyName(a.getCompanyName());
        vo.setLogoText(a.getLogoText());
        vo.setLogoColor(a.getLogoColor());
        vo.setSalaryText(a.getSalaryText());
        vo.setWorkType(a.getWorkType());
        vo.setCity(a.getCity());
        vo.setCategory(a.getCategory());
        vo.setStatus(a.getStatus());
        vo.setApplyAt(a.getApplyAt());
        vo.setLastUpdateAt(a.getLastUpdateAt());
        vo.setNote(a.getNote());
        // 投递时选择的简历信息（企业端「查看资料」展示）：优先用投递时冗余的快照，旧数据回退实时读取 resume 表
        vo.setResumeId(a.getResumeId());
        vo.setApplyCount(a.getApplyCount());
        String fn = a.getResumeFileName();
        String raw = a.getResumeRawText();
        if (fn == null && raw == null) {
            if (a.getResumeId() != null) {
                Resume resume = resumeMapper.selectById(a.getResumeId());
                if (resume != null) {
                    fn = resume.getFileName();
                    raw = resume.getRawText();
                }
            }
        }
        vo.setResumeFileName(fn);
        vo.setResumeRawText(raw);
        User student = userMapper.selectById(a.getUserId());
        if (student != null) {
            vo.setStudentName(student.getNickname());
            vo.setSchool(student.getSchool());
            vo.setMajor(student.getMajor());
            vo.setPhone(student.getPhone());
        }
        return vo;
    }

    private String logoText(User u) {
        String name = u.getCompanyName() == null ? u.getNickname() : u.getCompanyName();
        if (name == null || name.isBlank()) {
            return "企";
        }
        return name.substring(0, 1);
    }

    /**
     * 企业内部视角 VO 转换器：保留 status/auditReason 等管理字段。
     */
    public static class MarketJobConverter {

        private final ObjectMapper objectMapper;

        public MarketJobConverter(ObjectMapper objectMapper) {
            this.objectMapper = objectMapper;
        }

        public JobVO toFullVO(MarketJob j) {
            JobVO vo = new JobVO();
            vo.setId(j.getId());
            vo.setCompanyId(j.getCompanyId());
            vo.setCompanyName(j.getCompanyName());
            vo.setLogoText(j.getLogoText());
            vo.setLogoColor(j.getLogoColor());
            vo.setTitle(j.getTitle());
            vo.setWorkType(j.getWorkType());
            vo.setCategory(j.getCategory());
            vo.setSalaryMin(j.getSalaryMin());
            vo.setSalaryMax(j.getSalaryMax());
            vo.setPayUnit(j.getPayUnit());
            vo.setSalaryText(j.getSalaryText());
            vo.setCity(j.getCity());
            vo.setDistrict(j.getDistrict());
            vo.setLocationText(j.getLocationText());
            vo.setTags(parseList(j.getTags()));
            vo.setRequirements(parseList(j.getRequirements()));
            vo.setDescription(j.getDescription());
            vo.setHiringCount(j.getHiringCount());
            vo.setStatus(j.getStatus());
            vo.setAuditReason(j.getAuditReason());
            vo.setApplyCount(j.getApplyCount());
            vo.setFavoriteCount(j.getFavoriteCount());
            vo.setViewCount(j.getViewCount());
            vo.setPublishedAt(j.getPublishedAt());
            vo.setCreatedAt(j.getCreatedAt());
            return vo;
        }

        private List<String> parseList(String json) {
            if (json == null || json.isBlank()) {
                return Collections.emptyList();
            }
            try {
                return objectMapper.readValue(json, new TypeReference<List<String>>() {
                });
            } catch (Exception e) {
                return Collections.emptyList();
            }
        }
    }
}