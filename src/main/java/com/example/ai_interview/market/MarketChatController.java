package com.example.ai_interview.market;

import com.example.ai_interview.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 会话与消息（求职者/企业均可发起）：会话列表、未读数、消息记录、发送文本/图片/文件。
 * 企业管理端：人才市场邀请求职者（邀请会话）。
 */
@RestController
@RequestMapping("/api/market/chat")
public class MarketChatController {

    private final MarketChatService chatService;

    public MarketChatController(MarketChatService chatService) {
        this.chatService = chatService;
    }

    /** 我的会话列表（按当前角色视角展开，支持 keyword 搜索对方昵称/企业名）。 */
    @GetMapping("/conversations")
    public Result<List<ConversationVO>> conversations(@RequestParam(required = false) String keyword) {
        return Result.ok(chatService.conversations(keyword));
    }

    /** 我的总未读数。 */
    @GetMapping("/unread")
    public Result<Long> unread() {
        return Result.ok(chatService.totalUnread());
    }

    /** 会话消息记录（读取即清零自己的未读数）。 */
    @GetMapping("/conversations/{id}/messages")
    public Result<List<MessageVO>> messages(@PathVariable Long id) {
        return Result.ok(chatService.messages(id));
    }

    /** 发送文本消息。 */
    @PostMapping("/conversations/{id}/messages")
    public Result<MessageVO> send(@PathVariable Long id, @RequestParam String content) {
        return Result.ok(chatService.send(id, content));
    }

    /** 发送图片/文件。 */
    @PostMapping("/conversations/{id}/upload")
    public Result<MessageVO> upload(@PathVariable Long id, @RequestParam MultipartFile file) {
        return Result.ok(chatService.upload(id, file));
    }

    /** 企业邀请求职者：选择本企业发布的岗位，创建邀请会话并发送岗位卡片消息。 */
    @PostMapping("/invite")
    public Result<MessageVO> invite(@RequestParam Long studentId, @RequestParam Long jobId) {
        return Result.ok(chatService.inviteCandidate(studentId, jobId));
    }
}