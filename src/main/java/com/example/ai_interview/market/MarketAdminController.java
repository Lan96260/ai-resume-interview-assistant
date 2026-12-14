package com.example.ai_interview.market;

import com.example.ai_interview.auth.UserVO;
import com.example.ai_interview.common.Result;
import com.example.ai_interview.forum.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理端（市场模块）：平台看板、岗位审核队列、求职者/企业用户管理、岗位下架、举报审核、企业资料审核。
 */
@RestController
@RequestMapping("/api/market/admin")
public class MarketAdminController {

    private final MarketAdminService adminService;

    public MarketAdminController(MarketAdminService adminService) {
        this.adminService = adminService;
    }

    /** 平台看板统计。 */
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(adminService.stats());
    }

    /** 审核队列（pending 默认）。 */
    @GetMapping("/audits")
    public Result<PageResult<AuditVO>> audits(@RequestParam(required = false) String status,
                                              @RequestParam(required = false) String risk,
                                              @RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "12") int size) {
        return Result.ok(adminService.audits(status, risk, page, size));
    }

    /** 审核操作：通过 / 驳回。 */
    @PostMapping("/audits/{id}/action")
    public Result<JobVO> auditAction(@PathVariable Long id, @RequestBody AuditActionRequest req) {
        return Result.ok(adminService.auditAction(id, req));
    }

    /** 用户列表（求职者/企业）。 */
    @GetMapping("/users")
    public Result<PageResult<UserVO>> users(@RequestParam(required = false) String role,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "12") int size) {
        return Result.ok(adminService.users(role, status, keyword, page, size));
    }

    /** 封禁 / 解封用户。 */
    @PostMapping("/users/{id}/action")
    public Result<UserVO> userAction(@PathVariable Long id, @RequestParam String action) {
        return Result.ok(adminService.userAction(id, action));
    }

    /** 管理员重置用户密码：设定新密码，用户使用新密码登录。 */
    @PostMapping("/users/{id}/reset-password")
    public Result<UserVO> resetPassword(@PathVariable Long id, @RequestBody ResetPasswordRequest req) {
        return Result.ok(adminService.resetPassword(id, req));
    }

    /** 岗位详情（管理员，供下架/举报审核预览）。 */
    @GetMapping("/jobs/{id}")
    public Result<JobVO> jobDetail(@PathVariable Long id) {
        return Result.ok(adminService.jobDetail(id));
    }

    /** 违规岗位下架。 */
    @PostMapping("/jobs/{id}/offline")
    public Result<JobVO> offlineJob(@PathVariable Long id, @RequestParam(required = false) String reason) {
        return Result.ok(adminService.offlineJob(id, reason));
    }

    /** 举报列表（默认待处理）。 */
    @GetMapping("/reports")
    public Result<PageResult<JobReportVO>> reports(@RequestParam(required = false) String status,
                                                   @RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "12") int size) {
        return Result.ok(adminService.reports(status, page, size));
    }

    /** 举报处理：confirm → 违规下架；dismiss → 举报不成立。 */
    @PostMapping("/reports/{id}/action")
    public Result<JobReportVO> reportAction(@PathVariable Long id,
                                            @RequestParam String action,
                                            @RequestParam(required = false) String note) {
        return Result.ok(adminService.reportAction(id, action, note));
    }

    /** 企业资料待审核列表。 */
    @GetMapping("/company-audits")
    public Result<List<CompanyAuditVO>> companyAudits() {
        return Result.ok(adminService.companyAudits());
    }

    /** 企业资料审核：approve / reject。 */
    @PostMapping("/company-audits/{id}/action")
    public Result<CompanyAuditVO> companyAuditAction(@PathVariable Long id,
                                                     @RequestParam String action,
                                                     @RequestParam(required = false) String reason) {
        return Result.ok(adminService.companyAuditAction(id, action, reason));
    }
}