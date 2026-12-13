package com.example.ai_interview.infra;

import com.example.ai_interview.ai.LlmClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.Executors;

/**
 * 冒烟验证接口（对应《开发交接说明书》1.4 节 V1 ping / V2 SSE / V5 Redis / V6 LLM）。
 * 用途：M1 阶段验证 Spring Boot 4.2.0 兼容性；生产业务不依赖这些端点。
 */
@RestController
@RequestMapping("/api/smoke")
public class SmokeController {

    private final StringRedisTemplate redisTemplate;
    private final LlmClient llmClient;

    public SmokeController(StringRedisTemplate redisTemplate, LlmClient llmClient) {
        this.redisTemplate = redisTemplate;
        this.llmClient = llmClient;
    }

    /** V1：空启动验证 */
    @GetMapping("/ping")
    public String ping() {
        return "pong";
    }

    /** V5：Redis 连通验证 */
    @GetMapping("/redis")
    public String redis() {
        String key = "smoke:ping";
        redisTemplate.opsForValue().set(key, "ok");
        return "redis=" + redisTemplate.opsForValue().get(key);
    }

    /** V2：SseEmitter 可用性验证（每秒推一条，共 3 条） */
    @GetMapping("/sse")
    public SseEmitter sse() {
        SseEmitter emitter = new SseEmitter(10_000L);
        var executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            try {
                for (int i = 1; i <= 3; i++) {
                    emitter.send(SseEmitter.event().name("tick").data("seq=" + i));
                    Thread.sleep(1000);
                }
                emitter.complete();
            } catch (IOException | InterruptedException e) {
                emitter.completeWithError(e);
            } finally {
                executor.shutdown();
            }
        });
        return emitter;
    }

    /** V6：DeepSeek 实调验证（无需登录） */
    @GetMapping("/llm")
    public String llm() {
        String reply = llmClient.chat("请只回复四个字：链路正常", null, 0.0, 50);
        return "llm=" + reply;
    }
}