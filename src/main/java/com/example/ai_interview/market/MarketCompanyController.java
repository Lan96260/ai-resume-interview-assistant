package com.example.ai_interview.market;

import com.example.ai_interview.auth.UserVO;
import com.example.ai_interview.common.Result;
import com.example.ai_interview.forum.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 企业端：企业资料、岗位发布/编辑/提交审核/下架、候选人处理、企业看板。
 */
@RestController
@RequestMapping("/api/market/company")
public class MarketCompanyController {

    private final MarketCompanyService companyService;

    public MarketCompanyController(MarketCompanyService companyService) {
        this.companyService = companyService;
    }

    /** 企业资料。 */
    @GetMapping("/me")
    public Result<Map<String, Object>> profile() {
        return Result.ok(companyService.profile());
    }

    /** 更新企业资料。 */
    @PostMapping("/me")
    public Result<UserVO> updateProfile(@RequestBody CompanyProfileUpdateRequest req) {
        return Result.ok(UserVO.from(companyService.updateProfile(req)));
    }

    /** 企业看板：岗位各状态数/投递统计/今日新增。 */
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(companyService.stats());
    }

    /** 我的岗位列表（全状态，可按状态筛选）。 */
    @GetMapping("/jobs")
    public Result<PageResult<JobVO>> myJobs(@RequestParam(required = false) String status,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "12") int size) {
        return Result.ok(companyService.myJobs(status, page, size));
    }

    /** 岗位详情（含驳回原因）。 */
    @GetMapping("/jobs/{id}")
    public Result<JobVO> jobDetail(@PathVariable Long id) {
        return Result.ok(companyService.jobDetail(id));
    }

    /** 创建岗位（草稿）。 */
    @PostMapping("/jobs")
    public Result<JobVO> createJob(@RequestBody JobCreateRequest req) {
        return Result.ok(companyService.createJob(req));
    }

    /** 编辑草稿/被驳回岗位。 */
    @PutMapping("/jobs/{id}")
    public Result<JobVO> updateJob(@PathVariable Long id, @RequestBody JobCreateRequest req) {
        return Result.ok(companyService.updateJob(id, req));
    }

    /** 提交审核。 */
    @PostMapping("/jobs/{id}/submit")
    public Result<JobVO> submit(@PathVariable Long id) {
        return Result.ok(companyService.submitForAudit(id));
    }

    /** 下架在招岗位。 */
    @PostMapping("/jobs/{id}/offline")
    public Result<JobVO> offline(@PathVariable Long id) {
        return Result.ok(companyService.offline(id));
    }

    /** 删除岗位（同时清理其投递/收藏/审核/举报记录，关联会话保留）。 */
    @DeleteMapping("/jobs/{id}")
    public Result<Void> deleteJob(@PathVariable Long id) {
        companyService.deleteJob(id);
        return Result.ok();
    }

    /** 候选人列表。 */
    @GetMapping("/candidates")
    public Result<PageResult<ApplyVO>> candidates(@RequestParam(required = false) Long jobId,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "12") int size) {
        return Result.ok(companyService.candidates(jobId, status, page, size));
    }

    /** 候选人状态操作（已查看/约面试/录用/拒绝）。 */
    @PutMapping("/candidates/{id}/status")
    public Result<ApplyVO> candidateAction(@PathVariable Long id, @RequestBody CandidateActionRequest req) {
        return Result.ok(companyService.candidateAction(id, req));
    }

    // ---------- 数据看板 / 人才市场 / 候选人收藏 ----------

    /** 近一周收到投递的每日数量（折线图数据）。 */
    @GetMapping("/apply-trend")
    public Result<List<Map<String, Object>>> applyTrend() {
        return Result.ok(companyService.applyTrend());
    }

    /** 人才市场：求职者列表，支持关键词搜索与仅收藏筛选。 */
    @GetMapping("/talent-market")
    public Result<PageResult<CandidateVO>> talentMarket(@RequestParam(required = false) String keyword,
                                                        @RequestParam(defaultValue = "false") boolean onlyFavorites,
                                                        @RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "12") int size) {
        return Result.ok(companyService.candidatesMarket(keyword, onlyFavorites ? 1L : 0L, page, size));
    }

    /** 人才市场：求职者详情。 */
    @GetMapping("/talent-market/{id}")
    public Result<Map<String, Object>> talentDetail(@PathVariable Long id) {
        return Result.ok(companyService.candidateDetail(id));
    }

    /** 收藏/取消收藏候选人（幂等切换），返回当前是否已收藏。 */
    @PostMapping("/candidate-favorites/{id}/toggle")
    public Result<Boolean> toggleCandidateFavorite(@PathVariable Long id) {
        return Result.ok(companyService.toggleCandidateFavorite(id));
    }

    /** 我收藏的候选人（分页）。 */
    @GetMapping("/candidate-favorites")
    public Result<PageResult<CandidateVO>> myCandidateFavorites(@RequestParam(defaultValue = "1") int page,
                                                                @RequestParam(defaultValue = "12") int size) {
        return Result.ok(companyService.myCandidateFavorites(page, size));
    }

    // ---------- 企业拉黑求职者（黑名单管理） ----------

    /** 将求职者加入黑名单：加入后该求职者不再出现在本企业的人才市场。 */
    @PostMapping("/talent-market/{id}/blacklist")
    public Result<Boolean> blacklistCandidate(@PathVariable Long id) {
        return Result.ok(companyService.blacklistCandidate(id));
    }

    /** 黑名单列表（分页）：本企业拉黑的求职者。 */
    @GetMapping("/blacklist")
    public Result<PageResult<CandidateVO>> candidateBlacklist(@RequestParam(defaultValue = "1") int page,
                                                              @RequestParam(defaultValue = "12") int size) {
        return Result.ok(companyService.candidateBlacklist(page, size));
    }

    /** 批量移出黑名单（支持多选批量操作）。 */
    @PostMapping("/blacklist/remove")
    public Result<Integer> removeBlacklist(@RequestBody List<Long> studentIds) {
        return Result.ok(companyService.removeBlacklist(studentIds));
    }
}