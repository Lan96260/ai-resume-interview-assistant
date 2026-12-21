package com.example.ai_interview.market;

import com.example.ai_interview.auth.UserVO;
import com.example.ai_interview.common.Result;
import com.example.ai_interview.forum.PageResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 市场（求职者端）：岗位浏览/搜索/详情、收藏、关注企业、投递/撤回、我的投递/收藏/关注、资料。
 * 浏览类 GET 接口可选登录；写接口强制登录。
 */
@RestController
@RequestMapping("/api/market")
public class MarketController {

    private final MarketService marketService;

    public MarketController(MarketService marketService) {
        this.marketService = marketService;
    }

    /** 岗位分类及在招数量。 */
    @GetMapping("/categories")
    public Result<List<CategoryVO>> categories() {
        return Result.ok(marketService.categories());
    }

    /** 岗位列表/搜索（仅展示在招岗位，可选登录）。 */
    @GetMapping("/jobs")
    public Result<PageResult<JobVO>> jobs(@RequestParam(required = false) String category,
                                          @RequestParam(required = false) String workType,
                                          @RequestParam(required = false) String city,
                                          @RequestParam(required = false) String keyword,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "12") int size) {
        return Result.ok(marketService.listJobs(category, workType, city, keyword, page, size));
    }

    /** 岗位详情（可选登录）。 */
    @GetMapping("/jobs/{id}")
    public Result<JobVO> jobDetail(@PathVariable Long id) {
        return Result.ok(marketService.jobDetail(id));
    }

    /** 企业公开主页（可选登录）。 */
    @GetMapping("/companies/{id}")
    public Result<Map<String, Object>> companyPage(@PathVariable Long id) {
        return Result.ok(marketService.companyPage(id));
    }

    /** 收藏/取消收藏岗位。 */
    @PutMapping("/jobs/{id}/favorite")
    public Result<Boolean> toggleFavorite(@PathVariable Long id) {
        return Result.ok(marketService.toggleFavorite(id));
    }

    /** 我的收藏（支持分类与关键词过滤）。 */
    @GetMapping("/favorites")
    public Result<PageResult<JobVO>> favorites(@RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "12") int size,
                                               @RequestParam(required = false) String category,
                                               @RequestParam(required = false) String keyword) {
        return Result.ok(marketService.myFavorites(page, size, category, keyword));
    }

    /** 上传头像（返回最新用户信息）。 */
    @PostMapping("/avatar")
    public Result<UserVO> uploadAvatar(@RequestParam("file") MultipartFile file) {
        return Result.ok(marketService.uploadAvatar(file));
    }

    /** 模拟面试可选岗位源：我的收藏 + 我的投递 中的岗位。 */
    @GetMapping("/interview-jobs")
    public Result<List<JobVO>> interviewJobs() {
        return Result.ok(marketService.myInterviewJobs());
    }

    /** 关注/取消关注企业。 */
    @PutMapping("/companies/{id}/follow")
    public Result<Boolean> toggleFollow(@PathVariable Long id) {
        return Result.ok(marketService.toggleFollow(id));
    }

    /** 我关注的企业。 */
    @GetMapping("/follows")
    public Result<PageResult<CompanyVO>> follows(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "10") int size) {
        return Result.ok(marketService.myFollows(page, size));
    }

    /** 拉黑/取消拉黑企业（幂等切换），返回当前是否已拉黑。 */
    @PutMapping("/companies/{id}/blacklist")
    public Result<Boolean> toggleBlacklist(@PathVariable Long id) {
        return Result.ok(marketService.toggleBlacklist(id));
    }

    /** 当前求职者是否已拉黑某企业。 */
    @GetMapping("/companies/{id}/blacklisted")
    public Result<Boolean> blacklisted(@PathVariable Long id) {
        return Result.ok(marketService.isBlacklisted(id));
    }

    /** 我拉黑的企业列表。 */
    @GetMapping("/blacklist")
    public Result<PageResult<CompanyVO>> myBlacklist(@RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(marketService.myBlacklist(page, size));
    }

    /** 举报岗位（求职者端，管理员审核）。 */
    @PostMapping("/jobs/{id}/report")
    public Result<Long> reportJob(@PathVariable Long id,
                                  @RequestParam String reason,
                                  @RequestParam(required = false) String detail) {
        return Result.ok(marketService.reportJob(id, reason, detail));
    }

    /** 投递岗位。 */
    @PostMapping("/applies")
    public Result<ApplyVO> apply(@RequestBody ApplyRequest req) {
        return Result.ok(marketService.apply(req));
    }

    /** 我的投递列表。 */
    @GetMapping("/applies/mine")
    public Result<PageResult<ApplyVO>> myApplies(@RequestParam(required = false) String status,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "12") int size) {
        return Result.ok(marketService.myApplies(status, page, size));
    }

    /** 撤回投递。 */
    @PostMapping("/applies/{id}/withdraw")
    public Result<ApplyVO> withdraw(@PathVariable Long id) {
        return Result.ok(marketService.withdraw(id));
    }

    /** 我的求职者资料。 */
    @GetMapping("/profile")
    public Result<com.example.ai_interview.auth.UserVO> profile() {
        return Result.ok(com.example.ai_interview.auth.UserVO.from(marketService.profile()));
    }

    /** 更新求职者资料。 */
    @PostMapping("/profile")
    public Result<com.example.ai_interview.auth.UserVO> updateProfile(@Valid @RequestBody ProfileUpdateRequest req) {
        return Result.ok(marketService.updateProfile(req));
    }
}