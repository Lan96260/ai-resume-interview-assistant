package com.example.ai_interview.admin;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ai_interview.ai.AiCallLog;
import com.example.ai_interview.ai.AiCallLogMapper;
import com.example.ai_interview.auth.AdminGuard;
import com.example.ai_interview.auth.User;
import com.example.ai_interview.auth.UserMapper;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.Result;
import com.example.ai_interview.forum.Company;
import com.example.ai_interview.forum.CompanyMapper;
import com.example.ai_interview.forum.ForumComment;
import com.example.ai_interview.forum.ForumCommentMapper;
import com.example.ai_interview.forum.ForumPost;
import com.example.ai_interview.forum.ForumPostMapper;
import com.example.ai_interview.forum.ForumReport;
import com.example.ai_interview.forum.ForumReportMapper;
import com.example.ai_interview.forum.ForumService;
import com.example.ai_interview.forum.PageResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 系统管理员面板接口（个人中心管理员视图）：
 * <ul>
 *   <li>/dashboard 汇总看板：待审核/已处理帖子数、待处理/已处理举报数、访问量、性能趋势图</li>
 *   <li>/posts/pending 待审核帖子列表；/posts/{id}/review 审核通过或驳回</li>
 *   <li>/reports 举报列表；/reports/{id}/handle 标记已处理或忽略</li>
 * </ul>
 * 全部接口仅管理员可见（AdminGuard）。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminGuard adminGuard;
    private final ForumPostMapper postMapper;
    private final ForumReportMapper reportMapper;
    private final ForumCommentMapper commentMapper;
    private final UserMapper userMapper;
    private final CompanyMapper companyMapper;
    private final AiCallLogMapper callLogMapper;
    private final SiteVisitLogMapper siteVisitLogMapper;
    private final SystemPerfService systemPerfService;
    private final ForumService forumService;

    public AdminController(AdminGuard adminGuard,
                           ForumPostMapper postMapper,
                           ForumReportMapper reportMapper,
                           ForumCommentMapper commentMapper,
                           UserMapper userMapper,
                           CompanyMapper companyMapper,
                           AiCallLogMapper callLogMapper,
                           SiteVisitLogMapper siteVisitLogMapper,
                           SystemPerfService systemPerfService,
                           ForumService forumService) {
        this.adminGuard = adminGuard;
        this.postMapper = postMapper;
        this.reportMapper = reportMapper;
        this.commentMapper = commentMapper;
        this.userMapper = userMapper;
        this.companyMapper = companyMapper;
        this.callLogMapper = callLogMapper;
        this.siteVisitLogMapper = siteVisitLogMapper;
        this.systemPerfService = systemPerfService;
        this.forumService = forumService;
    }

    // ---------- 汇总看板 ----------

    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        adminGuard.requireAdmin();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("pendingPosts", postMapper.selectCount(
                Wrappers.<ForumPost>lambdaQuery().eq(ForumPost::getStatus, "pending")));
        body.put("processedPosts", postMapper.selectCount(
                Wrappers.<ForumPost>lambdaQuery().in(ForumPost::getStatus, "published", "rejected")));
        body.put("pendingReports", reportMapper.selectCount(
                Wrappers.<ForumReport>lambdaQuery().eq(ForumReport::getStatus, "open")));
        body.put("handledReports", reportMapper.selectCount(
                Wrappers.<ForumReport>lambdaQuery().in(ForumReport::getStatus, "handled", "dismissed")));
        body.put("totalVisits", siteVisitLogMapper.selectCount(null));
        body.put("todayVisits", siteVisitLogMapper.selectCount(
                Wrappers.<SiteVisitLog>lambdaQuery().ge(SiteVisitLog::getCreatedAt, LocalDate.now().atStartOfDay())));
        body.put("visitTrend", visitTrend());
        body.put("perfTrend", perfTrend());
        return Result.ok(body);
    }

    /** 本机系统运行指标（真实数据）：CPU / GPU / 内存 / 磁盘 I/O / 在线连接数 / 硬件信息。 */
    @GetMapping("/perf")
    public Result<Map<String, Object>> perf() {
        adminGuard.requireAdmin();
        return Result.ok(systemPerfService.snapshot());
    }

    /** 最近约 10 分钟的采样历史（正序），前端进入看板时用其初始化曲线，避免从零开始。 */
    @GetMapping("/perf/history")
    public Result<List<Map<String, Object>>> perfHistory() {
        adminGuard.requireAdmin();
        return Result.ok(systemPerfService.history());
    }

    /** 极轻量探活接口：前端用其往返耗时作为「网络延迟」，避免把 PowerShell 采样耗时算进延迟 */
    @GetMapping("/ping")
    public Result<Map<String, Object>> ping() {
        adminGuard.requireAdmin();
        return Result.ok(Map.of("ok", true));
    }

    /** 近 7 天访问量趋势（含今天）：[{day, count}]。 */
    private List<Map<String, Object>> visitTrend() {
        LocalDate start = LocalDate.now().minusDays(6);
        List<SiteVisitLog> logs = siteVisitLogMapper.selectList(
                Wrappers.<SiteVisitLog>lambdaQuery().ge(SiteVisitLog::getCreatedAt, start.atStartOfDay()));
        Map<String, Long> byDay = logs.stream()
                .collect(Collectors.groupingBy(l -> l.getCreatedAt().toLocalDate().toString(),
                        Collectors.counting()));
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            String day = start.plusDays(i).toString();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("day", day);
            row.put("count", byDay.getOrDefault(day, 0L));
            trend.add(row);
        }
        return trend;
    }

    /** 近 7 天 AI 性能趋势：按天统计调用次数、成功率、平均耗时 ms。 */
    private List<Map<String, Object>> perfTrend() {
        LocalDate start = LocalDate.now().minusDays(6);
        List<AiCallLog> logs = callLogMapper.selectList(
                Wrappers.<AiCallLog>lambdaQuery().ge(AiCallLog::getCreatedAt, start.atStartOfDay()));
        Map<String, List<AiCallLog>> byDay = logs.stream()
                .collect(Collectors.groupingBy(l -> l.getCreatedAt().toLocalDate().toString()));
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            String day = start.plusDays(i).toString();
            List<AiCallLog> dayLogs = byDay.getOrDefault(day, List.of());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("day", day);
            row.put("calls", dayLogs.size());
            if (dayLogs.isEmpty()) {
                row.put("successRate", 0);
                row.put("avgLatencyMs", 0);
            } else {
                long success = dayLogs.stream().filter(l -> l.getSuccess() != null && l.getSuccess() == 1).count();
                row.put("successRate", Math.round(success * 1000.0 / dayLogs.size()) / 10.0);
                double avg = dayLogs.stream()
                        .filter(l -> l.getLatencyMs() != null)
                        .mapToInt(AiCallLog::getLatencyMs).average().orElse(0);
                row.put("avgLatencyMs", Math.round(avg));
            }
            trend.add(row);
        }
        return trend;
    }

    // ---------- 待审核帖子 ----------

    @GetMapping("/posts/pending")
    public Result<PageResult<Map<String, Object>>> pendingPosts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        adminGuard.requireAdmin();
        normalizePage(page, size);
        Page<ForumPost> p = postMapper.selectPage(new Page<>(page, size),
                Wrappers.<ForumPost>lambdaQuery().eq(ForumPost::getStatus, "pending")
                        .orderByAsc(ForumPost::getId));
        List<ForumPost> rows = p.getRecords();
        List<Map<String, Object>> records = new ArrayList<>();
        if (!rows.isEmpty()) {
            Map<Long, String> nicks = nicknames(rows.stream().map(ForumPost::getUserId).toList());
            Map<Long, String> companies = companyNames(rows);
            for (ForumPost post : rows) {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("id", post.getId());
                r.put("title", post.getTitle());
                r.put("tag", post.getTag());
                r.put("authorId", post.getUserId());
                r.put("authorNickname", nicks.getOrDefault(post.getUserId(), "已注销用户"));
                r.put("companyName", companies.get(post.getCompanyId()));
                r.put("city", post.getCity());
                r.put("jobTitle", post.getJobTitle());
                r.put("claimType", post.getClaimType());
                r.put("auditReason", post.getAuditReason());
                r.put("createdAt", post.getCreatedAt());
                records.add(r);
            }
        }
        return Result.ok(new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize()));
    }

    /** 审核帖子：action=approved 通过（status=published）；action=rejected 驳回（status=rejected，可填 reason）。 */
    @PostMapping("/posts/{id}/review")
    @Transactional
    public Result<Void> reviewPost(@PathVariable Long id, @RequestBody Map<String, String> body) {
        adminGuard.requireAdmin();
        ForumPost post = postMapper.selectById(id);
        if (post == null) {
            throw BizException.param("帖子不存在");
        }
        if (!"pending".equals(post.getStatus())) {
            throw BizException.param("该帖子已审核过");
        }
        String action = body.get("action");
        if ("approved".equals(action)) {
            post.setStatus("published");
            post.setAuditReason(null);
        } else if ("rejected".equals(action)) {
            post.setStatus("rejected");
            post.setAuditReason(trimToNull(body.get("reason")));
        } else {
            throw BizException.param("审核操作非法，仅支持 approved/rejected");
        }
        postMapper.updateById(post);
        return Result.ok();
    }

    // ---------- 举报 ----------

    /** 举报列表：status 可为 open/handled/dismissed，接口返回举报人昵称与被举报目标标题。 */
    @GetMapping("/reports")
    public Result<PageResult<Map<String, Object>>> reports(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        adminGuard.requireAdmin();
        normalizePage(page, size);
        QueryWrapper<ForumReport> wrapper = Wrappers.query();
        if (status != null && !status.isBlank()) {
            wrapper.eq("status", status.trim());
        }
        wrapper.orderByAsc("id");
        Page<ForumReport> p = reportMapper.selectPage(new Page<>(page, size), wrapper);
        List<ForumReport> rows = p.getRecords();
        List<Map<String, Object>> records = new ArrayList<>();
        if (!rows.isEmpty()) {
            Map<Long, String> nicks = nicknames(rows.stream().map(ForumReport::getReporterId).toList());
            for (ForumReport r : rows) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", r.getId());
                item.put("targetType", r.getTargetType());
                item.put("targetId", r.getTargetId());
                item.put("reason", r.getReason());
                item.put("reasonLabel", reasonLabel(r.getReason()));
                item.put("detail", r.getDetail());
                item.put("reporterId", r.getReporterId());
                item.put("reporterNickname", nicks.getOrDefault(r.getReporterId(), "匿名用户"));
                item.put("status", r.getStatus());
                item.put("createdAt", r.getCreatedAt());
                item.put("targetTitle", targetTitle(r));
                item.put("targetSnippet", targetSnippet(r));
                records.add(item);
            }
        }
        return Result.ok(new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize()));
    }

    /** 处理举报：action=handled 已处理；action=dismissed 忽略。 */
    @PostMapping("/reports/{id}/handle")
    @Transactional
    public Result<Void> handleReport(@PathVariable Long id, @RequestBody Map<String, String> body) {
        adminGuard.requireAdmin();
        ForumReport r = reportMapper.selectById(id);
        if (r == null) {
            throw BizException.param("举报不存在");
        }
        if (!"open".equals(r.getStatus())) {
            throw BizException.param("该举报已处理过");
        }
        String action = body.get("action");
        if ("handled".equals(action)) {
            r.setStatus("handled");
        } else if ("dismissed".equals(action)) {
            r.setStatus("dismissed");
        } else {
            throw BizException.param("处理操作非法，仅支持 handled/dismissed");
        }
        reportMapper.updateById(r);
        return Result.ok();
    }

    /** 处理举报（前端统一入口）：action=ok（举报通过，被举报内容下架）| ignore（举报不通过，reason 为告知举报方的理由）；无论通过与否均向举报方与被举报方发送系统消息。 */
    @PostMapping("/reports/{id}/action")
    public Result<Void> reportAction(@PathVariable Long id,
                                     @RequestParam String action,
                                     @RequestParam(required = false) String reason) {
        forumService.adminReportAction(id, action, reason);
        return Result.ok();
    }

    // ---------- 组装辅助 ----------

    private String targetTitle(ForumReport r) {
        if ("comment".equals(r.getTargetType())) {
            ForumComment c = commentMapper.selectById(r.getTargetId());
            if (c == null) {
                return "评论已删除";
            }
            ForumPost post = postMapper.selectById(c.getPostId());
            return post == null ? "（帖子已删除）" : post.getTitle();
        }
        ForumPost post = postMapper.selectById(r.getTargetId());
        return post == null ? "（帖子已删除）" : post.getTitle();
    }

    private String targetSnippet(ForumReport r) {
        if ("post".equals(r.getTargetType())) {
            return null;
        }
        ForumComment c = commentMapper.selectById(r.getTargetId());
        if (c == null) {
            return "评论已删除";
        }
        String content = c.getContent() == null ? "" : c.getContent();
        return content.length() > 50 ? content.substring(0, 50) + "…" : content;
    }

    private String reasonLabel(String reason) {
        if (reason == null) {
            return "";
        }
        return switch (reason) {
            case "false_info" -> "虚假信息";
            case "attack" -> "人身攻击";
            case "privacy" -> "隐私泄露";
            case "ad" -> "广告营销";
            case "other" -> "其他";
            default -> reason;
        };
    }

    private Map<Long, String> nicknames(List<Long> userIds) {
        Map<Long, String> out = new HashMap<>();
        List<Long> ids = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return out;
        }
        List<User> users = userMapper.selectBatchIds(ids);
        for (User u : users) {
            out.put(u.getId(), u.getNickname() == null || u.getNickname().isBlank()
                    ? "用户" + u.getId() : u.getNickname());
        }
        return out;
    }

    private Map<Long, String> companyNames(List<ForumPost> posts) {
        Set<Long> ids = posts.stream().map(ForumPost::getCompanyId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> out = new HashMap<>();
        if (ids.isEmpty()) {
            return out;
        }
        List<Company> companies = companyMapper.selectBatchIds(ids);
        for (Company c : companies) {
            out.put(c.getId(), c.getName());
        }
        return out;
    }

    private void normalizePage(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw BizException.param("分页参数非法");
        }
    }

    private String trimToNull(String s) {
        return s == null ? null : (s.trim().isEmpty() ? null : s.trim());
    }
}