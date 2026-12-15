package com.example.ai_interview.market;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ai_interview.auth.AdminGuard;
import com.example.ai_interview.auth.User;
import com.example.ai_interview.auth.UserMapper;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserAuditCleanupService;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.forum.PageResult;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理端服务（市场模块）：平台看板、岗位审核、用户（求职者/企业）管理。
 */
@Service
public class MarketAdminService {

    private final AdminGuard adminGuard;
    private final UserMapper userMapper;
    private final MarketJobMapper jobMapper;
    private final MarketJobAuditMapper auditMapper;
    private final MarketApplyMapper applyMapper;
    private final MarketConversationMapper conversationMapper;
    private final MarketChatMessageMapper messageMapper;
    private final MarketJobReportMapper jobReportMapper;
    private final BCryptPasswordEncoder encoder;
    private final ObjectMapper objectMapper;
    private final UserAuditCleanupService auditCleanupService;

    public MarketAdminService(AdminGuard adminGuard,
                              UserMapper userMapper,
                              MarketJobMapper jobMapper,
                              MarketJobAuditMapper auditMapper,
                              MarketApplyMapper applyMapper,
                              MarketConversationMapper conversationMapper,
                              MarketChatMessageMapper messageMapper,
                              MarketJobReportMapper jobReportMapper,
                              BCryptPasswordEncoder encoder,
                              ObjectMapper objectMapper,
                              UserAuditCleanupService auditCleanupService) {
        this.adminGuard = adminGuard;
        this.userMapper = userMapper;
        this.jobMapper = jobMapper;
        this.auditMapper = auditMapper;
        this.applyMapper = applyMapper;
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
        this.jobReportMapper = jobReportMapper;
        this.encoder = encoder;
        this.objectMapper = objectMapper;
        this.auditCleanupService = auditCleanupService;
    }

    /** 平台看板统计。 */
    public Map<String, Object> stats() {
        adminGuard.requireAdmin();
        LocalDateTime todayStart = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);

        Map<String, Long> userByRole = userMapper.selectList(Wrappers.<User>lambdaQuery()).stream()
                .filter(u -> u.getRole() != null)
                .collect(Collectors.groupingBy(User::getRole, Collectors.counting()));
        Map<String, Long> userByStatus = userMapper.selectList(Wrappers.<User>lambdaQuery()).stream()
                .filter(u -> u.getStatus() != null)
                .collect(Collectors.groupingBy(User::getStatus, Collectors.counting()));

        Map<String, Long> jobByStatus = jobMapper.selectList(Wrappers.<MarketJob>lambdaQuery()).stream()
                .filter(j -> j.getStatus() != null)
                .collect(Collectors.groupingBy(MarketJob::getStatus, Collectors.counting()));

        long pendingAudits = auditMapper.selectCount(Wrappers.<MarketJobAudit>lambdaQuery()
                .eq(MarketJobAudit::getStatus, "pending"));

        Map<String, Object> m = new java.util.HashMap<>();
        m.put("users", userByRole);
        m.put("usersStatus", userByStatus);
        m.put("studentCount", userByRole.getOrDefault("user", 0L));
        m.put("companyCount", userByRole.getOrDefault("company", 0L));
        m.put("bannedCount", userByStatus.getOrDefault("banned", 0L));
        m.put("totalUsers", userMapper.selectCount(Wrappers.<User>lambdaQuery()));

        m.put("jobs", jobByStatus);
        m.put("totalJobs", jobMapper.selectCount(Wrappers.<MarketJob>lambdaQuery()));
        m.put("publishedJobs", jobByStatus.getOrDefault(MarketConstants.JOB_PUBLISHED, 0L));
        m.put("pendingAudits", pendingAudits);

        m.put("totalApplies", applyMapper.selectCount(Wrappers.<MarketApply>lambdaQuery()));
        m.put("todayApplies", applyMapper.selectCount(Wrappers.<MarketApply>lambdaQuery()
                .ge(MarketApply::getApplyAt, todayStart)));
        m.put("conversations", conversationMapper.selectCount(Wrappers.<MarketConversation>lambdaQuery()));
        m.put("messages", messageMapper.selectCount(Wrappers.<MarketChatMessage>lambdaQuery()));
        return m;
    }

    // ---------- 审核队列 ----------

    /**
     * 审核队列：默认待审核，可按状态 (pending|done) / 风险 (low|medium|high) 筛选。
     * 返回完整岗位内容便于管理员审查。
     */
    public PageResult<AuditVO> audits(String status, String risk, int page, int size) {
        adminGuard.requireAdmin();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        var wrapper = Wrappers.<MarketJobAudit>lambdaQuery()
                .eq(status != null && !status.isBlank(), MarketJobAudit::getStatus, status)
                .eq(risk != null && !risk.isBlank(), MarketJobAudit::getRisk, risk)
                .orderByAsc(MarketJobAudit::getStatus).orderByDesc(MarketJobAudit::getSubmitAt);
        Page<MarketJobAudit> p = auditMapper.selectPage(new Page<>(page, size), wrapper);
        List<AuditVO> records = p.getRecords().stream()
                .map(a -> toAuditVO(a)).collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /**
     * 审核操作：approved → 岗位发布(published)；rejected → 岗位驳回(rejected) + 驳回理由。
     * 仅 pending 可处理，防重复操作。平台规则与 AIjianLi 一致：审核通过即上架，驳回说明反馈企业。
     */
    @Transactional
    public JobVO auditAction(Long auditId, AuditActionRequest req) {
        adminGuard.requireAdmin();
        MarketJobAudit audit = auditMapper.selectById(auditId);
        if (audit == null) {
            throw BizException.param("审核记录不存在");
        }
        if (!"pending".equals(audit.getStatus())) {
            throw BizException.param("该审核记录已处理");
        }
        if ("rejected".equals(req.getResult())
                && (req.getDescription() == null || req.getDescription().isBlank())) {
            throw BizException.param("驳回时必须填写驳回理由");
        }
        MarketJob job = jobMapper.selectById(audit.getJobId());
        if (job == null) {
            throw BizException.param("岗位不存在");
        }
        boolean approved = "approved".equals(req.getResult());
        if (!approved && !"rejected".equals(req.getResult())) {
            throw BizException.param("非法审核结果");
        }

        if (approved) {
            job.setStatus(MarketConstants.JOB_PUBLISHED);
            if (job.getPublishedAt() == null) {
                job.setPublishedAt(LocalDateTime.now());
            }
        } else {
            job.setStatus(MarketConstants.JOB_REJECTED);
            job.setAuditReason(req.getDescription().trim());
            job.setPublishedAt(null);
        }
        job.setUpdatedAt(LocalDateTime.now());
        jobMapper.updateById(job);

        audit.setStatus("done");
        audit.setResult(approved ? "approved" : "rejected");
        audit.setDescription(req.getDescription() == null ? null : req.getDescription().trim());
        audit.setCheckedAt(LocalDateTime.now());
        audit.setCheckedBy(UserContext.getUserId());
        auditMapper.updateById(audit);
        MarketJob fresh = jobMapper.selectById(job.getId());
        return new MarketCompanyService.MarketJobConverter(objectMapper).toFullVO(fresh);
    }

    // ---------- 岗位下架（违规直接下架） ----------

    /** 管理员查看岗位详情（含被驳回原因）。 */
    public JobVO jobDetail(Long jobId) {
        adminGuard.requireAdmin();
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null) {
            throw BizException.param("岗位不存在");
        }
        return new MarketCompanyService.MarketJobConverter(objectMapper).toFullVO(job);
    }

    /** 管理员下架岗位：核验通过后直接改 offline，并写 job_audit 记录便于留痕。 */
    @Transactional
    public JobVO offlineJob(Long jobId, String reason) {
        adminGuard.requireAdmin();
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null) {
            throw BizException.param("岗位不存在");
        }
        if (!MarketConstants.JOB_PUBLISHED.equals(job.getStatus())
                && !MarketConstants.JOB_PENDING.equals(job.getStatus())) {
            throw BizException.param("仅可下架招聘中或审核中的岗位");
        }
        job.setStatus(MarketConstants.JOB_OFFLINE);
        job.setAuditReason(reason == null || reason.isBlank() ? "管理员下架" : reason.trim());
        job.setUpdatedAt(LocalDateTime.now());
        jobMapper.updateById(job);

        MarketJobAudit audit = auditMapper.selectOne(Wrappers.<MarketJobAudit>lambdaQuery()
                .eq(MarketJobAudit::getJobId, jobId)
                .orderByDesc(MarketJobAudit::getSubmitAt));
        if (audit != null && !"done".equals(audit.getStatus())) {
            audit.setStatus("done");
            audit.setResult("rejected");
            audit.setDescription(reason == null || reason.isBlank() ? "管理员下架" : reason.trim());
            audit.setCheckedAt(LocalDateTime.now());
            audit.setCheckedBy(UserContext.getUserId());
            auditMapper.updateById(audit);
        }
        MarketJob fresh = jobMapper.selectById(jobId);
        return new MarketCompanyService.MarketJobConverter(objectMapper).toFullVO(fresh);
    }

    // ---------- 岗位举报审核 ----------

    /** 举报列表：默认待处理，可按状态筛选；携带岗位与举报人信息。 */
    public PageResult<JobReportVO> reports(String status, int page, int size) {
        adminGuard.requireAdmin();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        var wrapper = Wrappers.<MarketJobReport>lambdaQuery()
                .eq(status != null && !status.isBlank(), MarketJobReport::getStatus, status)
                .orderByAsc(MarketJobReport::getStatus)
                .orderByDesc(MarketJobReport::getCreatedAt);
        Page<MarketJobReport> p = jobReportMapper.selectPage(new Page<>(page, size), wrapper);
        List<JobReportVO> records = p.getRecords().stream().map(r -> {
            JobReportVO vo = new JobReportVO();
            vo.setId(r.getId());
            vo.setJobId(r.getJobId());
            vo.setJobTitle(r.getJobTitle());
            vo.setCompanyId(r.getCompanyId());
            vo.setCompanyName(r.getCompanyName());
            vo.setReporterId(r.getReporterId());
            vo.setReporterName(r.getReporterName());
            vo.setReason(r.getReason());
            vo.setDetail(r.getDetail());
            vo.setStatus(r.getStatus());
            vo.setCreatedAt(r.getCreatedAt());
            MarketJob job = jobMapper.selectById(r.getJobId());
            if (job != null) {
                vo.setJobStatus(job.getStatus());
                vo.setJob(new MarketCompanyService.MarketJobConverter(objectMapper).toFullVO(job));
            }
            return vo;
        }).collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /** 举报处理：confirm → 下架岗位并标记；dismiss → 判定不违规。 */
    @Transactional
    public JobReportVO reportAction(Long reportId, String action, String note) {
        adminGuard.requireAdmin();
        MarketJobReport r = jobReportMapper.selectById(reportId);
        if (r == null) {
            throw BizException.param("举报不存在");
        }
        if (!MarketConstants.REPORT_PENDING.equals(r.getStatus())) {
            throw BizException.param("该举报已处理");
        }
        boolean confirm = "confirm".equals(action);
        if (!confirm && !"dismiss".equals(action)) {
            throw BizException.param("非法操作");
        }
        if (confirm) {
            MarketJob job = jobMapper.selectById(r.getJobId());
            if (job != null) {
                job.setStatus(MarketConstants.JOB_OFFLINE);
                job.setAuditReason(note == null || note.isBlank() ? "经举报核实违规，已下架" : note.trim());
                job.setUpdatedAt(LocalDateTime.now());
                jobMapper.updateById(job);
            }
            r.setStatus(MarketConstants.REPORT_DONE);
            r.setResult("confirmed");
            r.setHandleNote(note == null || note.isBlank() ? "违规属实，岗位已下架" : note.trim());
        } else {
            r.setStatus(MarketConstants.REPORT_DONE);
            r.setResult("dismissed");
            r.setHandleNote(note == null || note.isBlank() ? "举报不成立" : note.trim());
        }
        r.setHandledAt(LocalDateTime.now());
        r.setHandledBy(UserContext.getUserId());
        jobReportMapper.updateById(r);
        return toReportVO(jobReportMapper.selectById(reportId));
    }

    // ---------- 企业资料审核 ----------

    /** 企业待审核资料列表（audit_status=pending 的企业）。 */
    public List<CompanyAuditVO> companyAudits() {
        adminGuard.requireAdmin();
        return userMapper.selectList(Wrappers.<User>lambdaQuery()
                        .eq(User::getRole, "company")
                        .eq(User::getAuditStatus, MarketConstants.AUDIT_PENDING)
                        .ne(User::getStatus, "deleted")) // 已注销/已删除账号不再进入企业资料审核队列
                .stream().map(this::toCompanyAuditVO).collect(Collectors.toList());
    }

    /** 企业资料审核：approve → 可发布岗位；reject → 填写理由。 */
    @Transactional
    public CompanyAuditVO companyAuditAction(Long userId, String action, String reason) {
        adminGuard.requireAdmin();
        User company = userMapper.selectById(userId);
        if (company == null || !"company".equals(company.getRole())) {
            throw BizException.param("企业不存在");
        }
        boolean approve = "approve".equals(action);
        if (!approve && !"reject".equals(action)) {
            throw BizException.param("非法操作");
        }
        if (approve) {
            company.setAuditStatus(MarketConstants.AUDIT_APPROVED);
            company.setAuditReason(null);
        } else {
            if (reason == null || reason.isBlank()) {
                throw BizException.param("驳回时必须填写理由");
            }
            company.setAuditStatus(MarketConstants.AUDIT_REJECTED);
            company.setAuditReason(reason.trim());
        }
        company.setAuditHandledAt(LocalDateTime.now());
        userMapper.updateById(company);
        return toCompanyAuditVO(userMapper.selectById(userId));
    }

    private CompanyAuditVO toCompanyAuditVO(User c) {
        CompanyAuditVO vo = new CompanyAuditVO();
        vo.setUserId(c.getId());
        vo.setCompanyName(c.getCompanyName());
        vo.setContactName(c.getContactName());
        vo.setContactPhone(c.getContactPhone());
        vo.setEmail(c.getEmail());
        vo.setIndustryList(c.getIndustryList());
        vo.setCompanyDesc(c.getCompanyDesc());
        vo.setAvatarColor(c.getAvatarColor());
        vo.setAvatarUrl(c.getAvatarUrl());
        vo.setBusinessLicenseUrl(c.getBusinessLicenseUrl());
        vo.setAuditStatus(c.getAuditStatus());
        vo.setAuditReason(c.getAuditReason());
        vo.setAuditHandledAt(c.getAuditHandledAt());
        vo.setCreatedAt(c.getCreatedAt());
        return vo;
    }

    private JobReportVO toReportVO(MarketJobReport r) {
        JobReportVO vo = new JobReportVO();
        vo.setId(r.getId());
        vo.setJobId(r.getJobId());
        vo.setJobTitle(r.getJobTitle());
        vo.setCompanyId(r.getCompanyId());
        vo.setCompanyName(r.getCompanyName());
        vo.setReporterId(r.getReporterId());
        vo.setReporterName(r.getReporterName());
        vo.setReason(r.getReason());
        vo.setDetail(r.getDetail());
        vo.setStatus(r.getStatus());
        vo.setResult(r.getResult());
        vo.setHandleNote(r.getHandleNote());
        vo.setCreatedAt(r.getCreatedAt());
        vo.setHandledAt(r.getHandledAt());
        MarketJob job = jobMapper.selectById(r.getJobId());
        if (job != null) {
            vo.setJobStatus(job.getStatus());
            vo.setJob(new MarketCompanyService.MarketJobConverter(objectMapper).toFullVO(job));
        }
        return vo;
    }

    // ---------- 用户管理 ----------

    /** 用户列表：可按角色/状态/关键词筛选，分页返回（不携带密码）。 */
    public PageResult<com.example.ai_interview.auth.UserVO> users(
            String role, String status, String keyword, int page, int size) {
        adminGuard.requireAdmin();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        var wrapper = Wrappers.<User>lambdaQuery()
                .ne(User::getStatus, "deleted") // 已删除账号不展示
                .eq(role != null && !role.isBlank(), User::getRole, role)
                .eq(status != null && !status.isBlank(), User::getStatus, status)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(User::getEmail, keyword).or()
                        .like(User::getNickname, keyword).or()
                        .like(User::getCompanyName, keyword))
                .orderByDesc(User::getCreatedAt);
        Page<User> p = userMapper.selectPage(new Page<>(page, size), wrapper);
        List<com.example.ai_interview.auth.UserVO> records = p.getRecords().stream()
                .map(u -> {
                    com.example.ai_interview.auth.UserVO vo = com.example.ai_interview.auth.UserVO.from(u);
                    vo.setPasswordHash(u.getPasswordHash()); // 管理端展示密码哈希（BCrypt 不可逆，仅用于排查/比对）
                    return vo;
                }).collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /** 封禁/解封用户（含企业账号），被封禁后无法登录/操作。 */
    public com.example.ai_interview.auth.UserVO userAction(Long userId, String action) {
        adminGuard.requireAdmin();
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.param("用户不存在");
        }
        if ("admin".equals(user.getRole())) {
            throw BizException.param("不能操作管理员账号");
        }
        String target;
        if ("delete".equals(action)) {
            // 管理员删除账号：软删除（status=deleted），保留历史数据便于追溯
            target = "deleted";
        } else if ("ban".equals(action)) {
            target = "banned";
        } else if ("unban".equals(action)) {
            target = "active";
        } else {
            throw BizException.param("非法操作");
        }
        user.setStatus(target);
        userMapper.updateById(user);
        // 管理员删除账号：全量级联清理其全部业务数据，其他用户不再看到该用户发出的任何信息
        if ("delete".equals(action)) {
            auditCleanupService.cleanupAllByUser(userId);
        }
        return com.example.ai_interview.auth.UserVO.from(user);
    }

    /** 管理员重置用户密码：设定新密码，用户使用新密码登录。 */
    public com.example.ai_interview.auth.UserVO resetPassword(Long userId, ResetPasswordRequest req) {
        adminGuard.requireAdmin();
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.param("用户不存在");
        }
        if ("admin".equals(user.getRole())) {
            throw BizException.param("不能操作管理员账号");
        }
        String newPassword = req == null ? null : req.getNewPassword();
        if (newPassword == null || newPassword.isBlank() || newPassword.length() < 6 || newPassword.length() > 64) {
            throw BizException.param("新密码长度需在 6-64 位之间");
        }
        user.setPasswordHash(encoder.encode(newPassword));
        userMapper.updateById(user);
        return com.example.ai_interview.auth.UserVO.from(user);
    }

    private AuditVO toAuditVO(MarketJobAudit a) {
        AuditVO vo = new AuditVO();
        vo.setId(a.getId());
        vo.setJobId(a.getJobId());
        vo.setTitle(a.getTitle());
        vo.setCompanyId(a.getCompanyId());
        vo.setCompanyName(a.getCompanyName());
        vo.setCategory(a.getCategory());
        vo.setSubmitAt(a.getSubmitAt());
        vo.setRisk(a.getRisk());
        vo.setRiskReason(MarketCompanyService.translateRiskReason(a.getRiskReason()));
        vo.setStatus(a.getStatus());
        vo.setResult(a.getResult());
        vo.setDescription(a.getDescription());
        vo.setCheckedAt(a.getCheckedAt());
        MarketJob job = jobMapper.selectById(a.getJobId());
        if (job != null) {
            vo.setJob(new MarketCompanyService.MarketJobConverter(objectMapper).toFullVO(job));
        }
        return vo;
    }
}