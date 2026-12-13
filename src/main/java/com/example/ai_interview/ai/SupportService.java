package com.example.ai_interview.ai;

import com.example.ai_interview.common.UserContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * AI 客服会话服务：将对话历史组装为 DeepSeek prompt，
 * 通过 LlmClient 流式调用并逐块转发为 SSE {@code delta} 事件。
 * 首次打开（messages 为空）时由 AI 主动发出问候语。
 */
@Service
public class SupportService {

    private static final Logger log = LoggerFactory.getLogger(SupportService.class);

    private static final long SSE_TIMEOUT_MS = 180_000L;

    private final LlmClient llmClient;
    private final ObjectMapper jacksonMapper;
    private final ExecutorService sseExecutor = Executors.newCachedThreadPool();

    public SupportService(LlmClient llmClient, ObjectMapper jacksonMapper) {
        this.llmClient = llmClient;
        this.jacksonMapper = jacksonMapper;
    }

    /** 发起客服会话：首次打开主动问候，之后携带历史续聊。异步执行，UserContext 提前保存恢复。 */
    public SseEmitter chat(List<SupportMessage> history) {
        Long userId = UserContext.getUserId();
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);

        sseExecutor.execute(() -> {
            UserContext.setUserId(userId);
            try {
                boolean greeting = history == null || history.isEmpty();
                String prompt = buildPrompt(greeting, history);
                llmClient.chatStream(prompt, null, 0.7, 600, "support", delta -> sendDelta(emitter, delta));
                sendJson(emitter, "done", "{}");
                log.info("support {} done userId={}", greeting ? "greeting" : "chat", userId);
                emitter.complete();
            } catch (Exception e) {
                log.error("support sse error: {}", e.getMessage());
                sendJson(emitter, "error", "{\"message\":\"" + escape(e.getMessage()) + "\"}");
                emitter.complete();
            } finally {
                UserContext.clear();
            }
        });
        return emitter;
    }

    /** 组装 DeepSeek prompt：系统设定 + 会话历史（首条由 AI 主动问候） */
    private String buildPrompt(boolean greeting, List<SupportMessage> history) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是「兼程 AI · 简历面试助手」平台的在线智能客服，名叫小程。")
                .append("你可以解答平台使用问题：简历上传与优化、AI 模拟面试、岗位市场与投递、讨论区发布浏览、企业端招聘、账号与隐私等。")
                .append("回复语气亲切友好、简洁明了，一般不超过 150 字，直接用中文作答，不要使用 Markdown 标题和列表符号。");
        if (greeting) {
            sb.append("\n\n用户第一次打开客服窗口，请主动发出一条简短友好的开场问候（60 字以内），")
                    .append("介绍你「兼程 AI」的在线智能客服身份，并邀请用户说出想要咨询的问题。直接输出问候语正文。");
        } else {
            sb.append("\n\n以下是本次会话的对话历史：\n");
            for (SupportMessage m : history) {
                sb.append(m.role()).append("：").append(m.content()).append("\n");
            }
            sb.append("\n请基于以上历史，针对用户最新提问给出有帮助的回答。");
        }
        return sb.toString();
    }

    private void sendDelta(SseEmitter emitter, String delta) {
        try {
            emitter.send(SseEmitter.event().name("delta")
                    .data(jacksonMapper.writeValueAsString(Map.of("d", delta))));
        } catch (IOException e) {
            throw new IllegalStateException("client disconnected", e);
        }
    }

    private void sendJson(SseEmitter emitter, String name, String json) {
        try {
            emitter.send(SseEmitter.event().name(name).data(json));
        } catch (IOException ignore) {
            // 客户端已断开
        }
    }

    private String escape(String raw) {
        return raw == null ? "" : raw.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}