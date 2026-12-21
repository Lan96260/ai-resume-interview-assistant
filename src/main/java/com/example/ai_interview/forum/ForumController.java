package com.example.ai_interview.forum;

import com.example.ai_interview.common.Result;
import jakarta.validation.Valid;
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

/**
 * 讨论区接口（M5 13.6 节）。
 * 浏览类 GET 为可选登录；发帖/评论/收藏/举报强制登录（由 AuthInterceptor 控制）。
 */
@RestController
@RequestMapping("/api/forum")
public class ForumController {

    private final ForumService forumService;

    public ForumController(ForumService forumService) {
        this.forumService = forumService;
    }

    /** 省-市白名单树（前端初始化用）。 */
    @GetMapping("/cities")
    public Result<List<java.util.Map<String, Object>>> cities() {
        return Result.ok(forumService.cityTree());
    }

    /** 帖子列表/搜索：cities 逗号分隔且须在白名单；keyword 非空时走搜索并返回 snippet。 */
    @GetMapping("/posts")
    public Result<PageResult<PostVO>> posts(@RequestParam(required = false) List<String> cities,
                                            @RequestParam(required = false) Long companyId,
                                            @RequestParam(required = false) String tag,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(forumService.listPosts(cities, companyId, tag, keyword, page, size));
    }

    /** 发帖（含 AI 审核/脱敏/每日限流）。 */
    @PostMapping("/posts")
    public Result<PostVO> createPost(@Valid @RequestBody PostCreateRequest req) {
        return Result.ok(forumService.createPost(req));
    }

    /** 帖子详情。 */
    @GetMapping("/posts/{id}")
    public Result<PostDetailVO> detail(@PathVariable Long id) {
        return Result.ok(forumService.getPostDetail(id));
    }

    /** 我发布的帖子（含所有状态与审核原因）。 */
    @GetMapping("/posts/mine")
    public Result<PageResult<PostVO>> myPosts(@RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "12") int size,
                                           @RequestParam(required = false) String keyword) {
        return Result.ok(forumService.listMine(page, size, keyword));
    }

    /** 删除自己发布的帖子（软删除 status=deleted，仅作者本人）。 */
    @DeleteMapping("/posts/{id}")
    public Result<Void> deleteMyPost(@PathVariable Long id) {
        forumService.deleteMyPost(id);
        return Result.ok();
    }

    /** 下架自己发布的帖子（published→offline，仅作者本人；下架后可编辑重新提交审核）。 */
    @PostMapping("/posts/{id}/offline")
    public Result<PostVO> offlineMyPost(@PathVariable Long id) {
        return Result.ok(forumService.offlineMyPost(id));
    }

    /** 编辑自己已下架或被驳回的帖子（仅作者本人；保存后重新走 AI 审核/发布）。 */
    @PutMapping("/posts/{id}")
    public Result<PostVO> updateMyPost(@PathVariable Long id, @Valid @RequestBody PostCreateRequest req) {
        return Result.ok(forumService.updateMyPost(id, req));
    }

    /** 收藏（幂等，可重复发）。 */
    @PutMapping("/posts/{id}/favorite")
    public Result<Void> favorite(@PathVariable Long id) {
        forumService.favorite(id);
        return Result.ok();
    }

    /** 取消收藏（幂等）。 */
    @DeleteMapping("/posts/{id}/favorite")
    public Result<Void> unfavorite(@PathVariable Long id) {
        forumService.unfavorite(id);
        return Result.ok();
    }

    /** 发表评论。 */
    @PostMapping("/posts/{id}/comments")
    public Result<CommentVO> comment(@PathVariable Long id, @Valid @RequestBody CommentCreateRequest req) {
        return Result.ok(forumService.createComment(id, req));
    }

    /** 评论列表（时间正序分页）。 */
    @GetMapping("/posts/{id}/comments")
    public Result<PageResult<CommentVO>> comments(@PathVariable Long id,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return Result.ok(forumService.listComments(id, page, size));
    }

    /** 举报帖子/评论（targetType=post|comment）。 */
    @PostMapping("/reports")
    public Result<Void> report(@Valid @RequestBody ReportRequest req) {
        forumService.report(req);
        return Result.ok();
    }

    // ---------- 管理员：论坛管理 ----------

    /** 管理员：帖子列表（status=pending|published|rejected|deleted|all，支持关键词）。 */
    @GetMapping("/admin/posts")
    public Result<PageResult<PostVO>> adminPosts(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "10") int size,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(required = false) String keyword) {
        return Result.ok(forumService.adminPosts(page, size, status, keyword));
    }

    /** 管理员：任意状态帖子详情。 */
    @GetMapping("/admin/posts/{id}")
    public Result<PostDetailVO> adminPostDetail(@PathVariable Long id) {
        return Result.ok(forumService.adminPostDetail(id));
    }

    /** 管理员：审核帖子（action=approve|reject，reject 需 reason）。 */
    @PostMapping("/admin/posts/{id}/audit")
    public Result<PostVO> adminAuditPost(@PathVariable Long id,
                                         @RequestParam String action,
                                         @RequestParam(required = false) String reason) {
        return Result.ok(forumService.adminAuditPost(id, action, reason));
    }

    /** 管理员：帖子下架（reason 必填）。 */
    @PostMapping("/admin/posts/{id}/offline")
    public Result<PostVO> adminOfflinePost(@PathVariable Long id,
                                           @RequestParam String reason) {
        return Result.ok(forumService.adminOfflinePost(id, reason));
    }

    /** 管理员：举报列表（status=open|done|all）。 */
    @GetMapping("/admin/reports")
    public Result<PageResult<java.util.Map<String, Object>>> adminReports(@RequestParam(defaultValue = "1") int page,
                                                                          @RequestParam(defaultValue = "10") int size,
                                                                          @RequestParam(required = false) String status) {
        return Result.ok(forumService.adminReports(page, size, status));
    }

    /** 管理员：处理举报（action=ok（下架目标）|ignore，reason 为处理意见）。 */
    @PostMapping("/admin/reports/{id}/action")
    public Result<Void> adminReportAction(@PathVariable Long id,
                                          @RequestParam String action,
                                          @RequestParam(required = false) String reason) {
        forumService.adminReportAction(id, action, reason);
        return Result.ok();
    }
}