package com.example.ai_interview.market;

import com.example.ai_interview.auth.AdminGuard;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.Result;
import com.example.ai_interview.forum.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 系统消息与官方会话（三端通用）：
 * 系统消息列表/已读；官方会话列表/消息/发送（管理员视角与用户视角共用，带"官方"标识）。
 */
@RestController
@RequestMapping("/api/market/notice")
public class MarketNoticeController {

    private final MarketNoticeService noticeService;
    private final AdminGuard adminGuard;

    public MarketNoticeController(MarketNoticeService noticeService, AdminGuard adminGuard) {
        this.noticeService = noticeService;
        this.adminGuard = adminGuard;
    }

    /** 我的系统消息列表。 */
    @GetMapping("/system-messages")
    public Result<PageResult<MarketNoticeService.SystemMessageVO>> systemMessages(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(noticeService.mySystemMessages(page, size));
    }

    /** 系统消息未读数。 */
    @GetMapping("/system-unread")
    public Result<Long> systemUnread() {
        return Result.ok(noticeService.systemUnread());
    }

    /** 标记全部系统消息已读。 */
    @PostMapping("/system-mark-read")
    public Result<Void> systemMarkRead() {
        noticeService.markSystemRead();
        return Result.ok();
    }

    /** 我的官方会话列表。 */
    @GetMapping("/official/conversations")
    public Result<List<MarketNoticeService.OfficialConversationVO>> officialConversations() {
        return Result.ok(noticeService.officialConversations());
    }

    /** 官方会话未读数。 */
    @GetMapping("/official/unread")
    public Result<Long> officialUnread() {
        return Result.ok(noticeService.officialUnread());
    }

    /** 打开官方会话消息（读取即清零对应未读）。 */
    @GetMapping("/official/conversations/{id}/messages")
    public Result<List<MarketNoticeService.OfficialMessageVO>> officialMessages(@PathVariable Long id) {
        return Result.ok(noticeService.officialMessages(id));
    }

    /** 发送官方消息（管理员对用户 / 用户对管理员）。 */
    @PostMapping("/official/conversations/{id}/messages")
    public Result<MarketNoticeService.OfficialMessageVO> sendOfficial(@PathVariable Long id,
                                                                     @RequestParam String content) {
        return Result.ok(noticeService.sendOfficial(id, content));
    }

    /** 管理员：为指定用户创建/获取官方会话并返回会话 id。 */
    @PostMapping("/official/ensure")
    public Result<Map<String, Object>> ensureOfficial(@RequestParam Long userId) {
        adminGuard.requireAdmin();
        Long convId = noticeService.ensureOfficialConversation(userId);
        return Result.ok(Map.of("conversationId", convId));
    }

    /** 求职者/企业：为自己创建/获取官方会话并返回会话 id（点击系统消息时使用）。 */
    @PostMapping("/official/self")
    public Result<Map<String, Object>> ensureSelfOfficial() {
        Long convId = noticeService.ensureSelfOfficialConversation();
        return Result.ok(Map.of("conversationId", convId));
    }

    /** 管理员：对存量用户一次性下发欢迎广播（仅执行一次，防重复）。 */
    @PostMapping("/admin/broadcast-welcome")
    public Result<Void> broadcastWelcome() {
        adminGuard.requireAdmin();
        noticeService.broadcastWelcomeOnce();
        return Result.ok();
    }
}