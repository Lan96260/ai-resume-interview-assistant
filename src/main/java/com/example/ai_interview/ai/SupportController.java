package com.example.ai_interview.ai;

import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.InMemoryRateLimiter;
import com.example.ai_interview.common.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * AI 客服接口（设置弹窗「我的客服」入口）。
 * 游客 / 求职者 / 企业 / 管理员均可访问，无需登录即可发起会话。
 * 首次调用（messages 为空）由 DeepSeek 主动发出问候语，之后携带会话上下文续聊。
 */
@RestController
@RequestMapping("/api/support/chat")
public class SupportController {

    private static final int MAX_MESSAGES = 20;
    private static final int MAX_CONTENT_LEN = 4000;

    private final SupportService supportService;
    private final InMemoryRateLimiter rateLimiter;

    public SupportController(SupportService supportService, InMemoryRateLimiter rateLimiter) {
        this.supportService = supportService;
        this.rateLimiter = rateLimiter;
    }

    /** SSE 流式客服会话：首次打开主动问候，后续携带 messages 上下文续聊 */
    @PostMapping(produces = "text/event-stream")
    public SseEmitter chat(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
        String ip = RequestUtils.clientIp(request);
        if (!rateLimiter.tryAcquire("support:chat:" + ip, 20, 60_000L)) {
            throw BizException.tooMany("客服请求过于频繁，请稍后再试");
        }
        Object rawMessages = body == null ? null : body.get("messages");
        if (rawMessages != null && !(rawMessages instanceof List)) {
            throw BizException.param("messages 必须为数组");
        }
        List<?> raw = rawMessages == null ? List.of() : (List<?>) rawMessages;
        List<SupportMessage> messages = raw.stream()
                .limit(MAX_MESSAGES)
                .filter(item -> item instanceof Map)
                .map(item -> {
                    Map<?, ?> m = (Map<?, ?>) item;
                    String role = m.get("role") == null ? "user" : String.valueOf(m.get("role"));
                    String content = m.get("content") == null ? "" : String.valueOf(m.get("content"));
                    if (content.length() > MAX_CONTENT_LEN) {
                        content = content.substring(0, MAX_CONTENT_LEN);
                    }
                    return new SupportMessage("user".equals(role) ? "user" : "assistant", content);
                })
                .toList();
        return supportService.chat(messages);
    }
}