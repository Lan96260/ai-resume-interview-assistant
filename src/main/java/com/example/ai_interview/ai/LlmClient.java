package com.example.ai_interview.ai;

import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.config.DeepSeekProperties;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.Consumer;

/**
 * DeepSeek 统一网关。
 * <p>职责：OpenAI 兼容协议调用、超时/429/5xx 指数退避重试、单用户/全局并发钳制（文档 10.3 节），
 * 以及全场景 ai_call_log 埋点（token 数 / 耗时 / 成功失败，供成本核算）与 Mock 模式（断网答辩演示）。</p>
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private static final int GLOBAL_CONCURRENCY = 20;
    private static final int USER_CONCURRENCY = 2;
    private static final int MAX_ATTEMPTS = 3;
    private static final long[] BACKOFF_MS = {1000L, 2000L, 4000L};
    private static final int TIMEOUT_MS = 60_000;
    /** Mock 模式估算 token：每 2 个字符约 1 token */
    private static final int MOCK_TOKENS_PER_CHARS = 2;

    private final DeepSeekProperties props;
    private final ObjectMapper objectMapper;
    private final AiCallLogMapper callLogMapper;
    private final RestClient restClient;
    private final Semaphore globalSemaphore = new Semaphore(GLOBAL_CONCURRENCY);
    private final ConcurrentHashMap<Long, Semaphore> userSemaphores = new ConcurrentHashMap<>();

    public LlmClient(DeepSeekProperties props, ObjectMapper objectMapper, AiCallLogMapper callLogMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
        this.callLogMapper = callLogMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT_MS);
        factory.setReadTimeout(TIMEOUT_MS);
        this.restClient = RestClient.builder()
                .baseUrl(props.getBaseUrl())
                .requestFactory(factory)
                .build();
    }

    /**
     * 文本对话入口（便捷重载，scene 默认为 null）。
     *
     * @param prompt      提示词
     * @param model       模型名；null 时用 deepseek-chat
     * @param temperature 温度；null 使用默认。注意 deepseek-reasoner 不接受 temperature。
     * @param maxTokens   最大生成长度；null 使用默认 800
     * @return 模型原始输出文本
     */
    public String chat(String prompt, @Nullable String model,
                       @Nullable Double temperature, @Nullable Integer maxTokens) {
        return chat(prompt, model, temperature, maxTokens, null);
    }

    /**
     * 文本对话入口。返回模型回复的文本内容（不含 JSON 包装）。
     *
     * @param prompt      提示词
     * @param model       模型名；null 时用 deepseek-chat
     * @param temperature 温度；null 使用默认。注意 deepseek-reasoner 不接受 temperature。
     * @param maxTokens   最大生成长度；null 使用默认 800
     * @param scene       ai_call_log 场景（extract|rewrite|match|ask|score|followup|moderation|summary|chat），null 记 chat
     * @return 模型原始输出文本
     */
    public String chat(String prompt, @Nullable String model,
                       @Nullable Double temperature, @Nullable Integer maxTokens,
                       @Nullable String scene) {
        long start = System.nanoTime();
        String effectiveModel = model != null && !model.isBlank() ? model : props.getModelChat();
        String sceneName = scene == null || scene.isBlank() ? "chat" : scene;
        AiCallLog callLog = new AiCallLog();
        callLog.setScene(sceneName);
        callLog.setModel(effectiveModel);
        callLog.setCreatedAt(LocalDateTime.now());
        callLog.setSuccess(0);

        try {
            // Mock 模式（文档 13.6 Mock / M5 25 项）：不发起真实网络调用，返回与真实 schema 一致的固定 JSON
            if (props.isMock()) {
                String reply = mockReply(sceneName, prompt);
                callLog.setPromptTokens(estimateTokens(prompt));
                callLog.setCompletionTokens(estimateTokens(reply));
                callLog.setSuccess(1);
                log.info("mock llm call scene={} model={} tokens={}/{}",
                        sceneName, effectiveModel, callLog.getPromptTokens(), callLog.getCompletionTokens());
                return reply;
            }

            if (props.getApiKey() == null || props.getApiKey().isBlank()) {
                throw BizException.model("DeepSeek API Key 未配置，请设置环境变量 DEEPSEEK_API_KEY");
            }
            Long userId = UserContext.getUserId();
            Semaphore userSemaphore = userId == null ? null : userSemaphores.computeIfAbsent(userId, k -> new Semaphore(USER_CONCURRENCY));

            try {
                acquire(globalSemaphore);
                if (userSemaphore != null) {
                    acquire(userSemaphore);
                }
                Exception last = null;
                for (int i = 0; i < MAX_ATTEMPTS; i++) {
                    try {
                        ChatReply reply = doChat(prompt, effectiveModel, temperature, maxTokens);
                        callLog.setPromptTokens(reply.promptTokens);
                        callLog.setCompletionTokens(reply.completionTokens);
                        callLog.setSuccess(1);
                        return reply.content;
                    } catch (HttpServerErrorException | HttpClientErrorException.TooManyRequests | ResourceAccessException e) {
                        last = e;
                        if (i < MAX_ATTEMPTS - 1) {
                            log.warn("llm call failed (attempt {}): {}, retry after {}ms", i + 1, e.getClass().getSimpleName(), BACKOFF_MS[i]);
                            sleep(BACKOFF_MS[i]);
                        }
                    }
                }
                throw BizException.model("模型调用失败: " + (last != null ? last.getMessage() : "unknown"));
            } catch (BizException e) {
                throw e;
            } catch (Exception e) {
                throw BizException.model("模型调用异常: " + e.getMessage());
            } finally {
                if (userSemaphore != null) {
                    userSemaphore.release();
                    // 信号量空闲后回收，避免 userSemaphores 只增不清（长期运行内存增长风险）。
                    // remove(k,v) 带值校验，并发下不会误删其他线程正在使用的信号量实例。
                    if (userSemaphore.availablePermits() == USER_CONCURRENCY) {
                        userSemaphores.remove(userId, userSemaphore);
                    }
                }
                globalSemaphore.release();
            }
        } catch (BizException e) {
            callLog.setErrorMsg(truncate(e.getMessage(), 500));
            throw e;
        } finally {
            callLog.setLatencyMs((int) ((System.nanoTime() - start) / 1_000_000));
            safeInsert(callLog);
        }
    }

    /**
     * 流式对话入口（客服场景）：prompt 逐块送达 onDelta，供 SseEmitter 转发给前端流式渲染。
     * 与 {@link #chat} 一致：复用并发钳制、Mock 降级、ai_call_log 成本埋点；不重试（流式断点续传成本高）。
     */
    public void chatStream(String prompt, @Nullable String model,
                           @Nullable Double temperature, @Nullable Integer maxTokens,
                           @Nullable String scene, Consumer<String> onDelta) {
        long start = System.nanoTime();
        String effectiveModel = model != null && !model.isBlank() ? model : props.getModelChat();
        String sceneName = scene == null || scene.isBlank() ? "chat" : scene;
        AiCallLog callLog = new AiCallLog();
        callLog.setScene(sceneName);
        callLog.setModel(effectiveModel);
        callLog.setCreatedAt(LocalDateTime.now());
        callLog.setSuccess(0);
        StringBuilder full = new StringBuilder();

        try {
            if (props.isMock()) {
                String reply = mockReply(sceneName, prompt);
                callLog.setPromptTokens(estimateTokens(prompt));
                callLog.setCompletionTokens(estimateTokens(reply));
                callLog.setSuccess(1);
                log.info("mock llm stream scene={} model={} tokens={}/{}",
                        sceneName, effectiveModel, callLog.getPromptTokens(), callLog.getCompletionTokens());
                int step = Math.max(1, reply.length() / 16);
                for (int i = 0; i < reply.length(); i += step) {
                    String chunk = reply.substring(i, Math.min(reply.length(), i + step));
                    full.append(chunk);
                    onDelta.accept(chunk);
                    sleep(70);
                }
                return;
            }

            if (props.getApiKey() == null || props.getApiKey().isBlank()) {
                throw BizException.model("DeepSeek API Key 未配置，请设置环境变量 DEEPSEEK_API_KEY");
            }
            Long userId = UserContext.getUserId();
            Semaphore userSemaphore = userId == null ? null : userSemaphores.computeIfAbsent(userId, k -> new Semaphore(USER_CONCURRENCY));
            try {
                acquire(globalSemaphore);
                if (userSemaphore != null) {
                    acquire(userSemaphore);
                }
                doChatStream(prompt, effectiveModel, temperature, maxTokens, full, onDelta);
                callLog.setPromptTokens(estimateTokens(prompt));
                callLog.setCompletionTokens(estimateTokens(full.toString()));
                callLog.setSuccess(1);
            } finally {
                if (userSemaphore != null) {
                    userSemaphore.release();
                    // 信号量空闲后回收，避免 userSemaphores 只增不清（长期运行内存增长风险）。
                    // remove(k,v) 带值校验，并发下不会误删其他线程正在使用的信号量实例。
                    if (userSemaphore.availablePermits() == USER_CONCURRENCY) {
                        userSemaphores.remove(userId, userSemaphore);
                    }
                }
                globalSemaphore.release();
            }
        } catch (BizException e) {
            callLog.setErrorMsg(truncate(e.getMessage(), 500));
            throw e;
        } catch (Exception e) {
            callLog.setErrorMsg(truncate(e.getMessage(), 500));
            throw BizException.model("模型调用异常: " + e.getMessage());
        } finally {
            callLog.setLatencyMs((int) ((System.nanoTime() - start) / 1_000_000));
            safeInsert(callLog);
        }
    }

    /**
     * 真实模型流式调用：stream=true，逐行解析 SSE 的 {@code data:} 负载，
     * 增量文本（choices[0].delta.content）逐块回调 onDelta。
     */
    private void doChatStream(String prompt, String model, @Nullable Double temperature,
                              @Nullable Integer maxTokens, StringBuilder full, Consumer<String> onDelta) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", List.of(Map.of("role", "user", "content", prompt)));
        boolean isReasoner = model != null && model.toLowerCase().contains("reasoner");
        if (!isReasoner) {
            body.put("temperature", temperature != null ? temperature : 0.3);
            body.put("enable_thinking", false);
        }
        body.put("max_tokens", maxTokens != null ? maxTokens : 800);
        body.put("stream", true);

        restClient.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + props.getApiKey())
                .header("Content-Type", "application/json")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .body(body)
                .exchange((request, response) -> {
                    if (response.getStatusCode().isError()) {
                        throw new RuntimeException("模型调用失败: " + response.getStatusCode());
                    }
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            if (!line.startsWith("data:")) {
                                continue;
                            }
                            String data = line.substring(5).trim();
                            if (data.isEmpty() || "[DONE]".equals(data)) {
                                continue;
                            }
                            try {
                                JsonNode node = objectMapper.readTree(data);
                                JsonNode delta = node.path("choices").path(0).path("delta").path("content");
                                if (!delta.isMissingNode() && !delta.isNull()) {
                                    String chunk = delta.asText();
                                    if (!chunk.isEmpty()) {
                                        full.append(chunk);
                                        onDelta.accept(chunk);
                                    }
                                }
                            } catch (Exception ignored) {
                                // 逐块解析失败（如 usage 行）不影响后续增量
                            }
                        }
                    }
                    return null;
                });
    }

    /** 真实模型调用；返回内容 + usage token 数。 */
    private ChatReply doChat(String prompt, String model, @Nullable Double temperature, @Nullable Integer maxTokens) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", List.of(Map.of("role", "user", "content", prompt)));
        // deepseek-reasoner 不接受 temperature / top_p（文档 10.2 节）
        boolean isReasoner = model != null && model.toLowerCase().contains("reasoner");
        if (!isReasoner) {
            body.put("temperature", temperature != null ? temperature : 0.3);
            // 百炼推理模型（deepseek-v4-pro 等）默认开启思维链，会占满 max_tokens 预算，
            // 导致 content 为空或 JSON 被截断。关闭 thinking 让预算全部用于正式输出。
            body.put("enable_thinking", false);
        }
        body.put("max_tokens", maxTokens != null ? maxTokens : 800);
        body.put("stream", false);

        String response = restClient.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + props.getApiKey())
                .header("Content-Type", "application/json")
                .body(body)
                .retrieve()
                .body(String.class);
        return parseReply(response);
    }

    private ChatReply parseReply(String response) {
        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            String text = content.isMissingNode() || content.isNull() ? root.toString() : content.asText();
            JsonNode usage = root.path("usage");
            Integer promptTokens = usage.has("prompt_tokens") ? usage.get("prompt_tokens").asInt() : null;
            Integer completionTokens = usage.has("completion_tokens") ? usage.get("completion_tokens").asInt() : null;
            return new ChatReply(text, promptTokens, completionTokens);
        } catch (Exception e) {
            return new ChatReply(response, null, null);
        }
    }

    /**
     * Mock 模式返回：与各 scene 的真实模型输出 schema 完全一致，可直接通过 JsonGuard 三层校验。
     * 供断网/无 Key 答辩演示，token 数按字符估算以支撑成本统计演示。
     */
    private String mockReply(String scene, String prompt) {
        switch (scene) {
            case "extract":
                return "{\"events\":["
                        + "{\"section\":\"工作经历\",\"title\":\"电商后台订单模块开发\","
                        + "\"star\":{\"situation\":\"公司订单量快速增长\",\"task\":\"承担订单模块后端开发，保障下单/支付链路稳定\","
                        + "\"action\":\"负责订单表设计、接口开发与压测优化\",\"result\":\"订单接口 QPS 提升 40% 并稳定运行\"},"
                        + "\"evidenceRef\":\"在校期间完成电商项目经历\",\"missingFields\":[]}"
                        + "]}";
            case "rewrite":
                return "{\"suggestions\":["
                        + "{\"eventIds\":[],\"type\":\"missing\",\"original\":\"\",\"missingField\":\"result\","
                        + "\"hint\":\"建议补充结果维度：优化前后对比数据或验收结论，让成果可被量化\"}"
                        + "]}";
            case "match":
                return "{\"capabilities\":["
                        + "{\"name\":\"Java 后端开发\",\"weight\":0.8,\"status\":\"gap\",\"evidenceEventId\":null,"
                        + "\"suggestion\":\"建议补充真实项目中的高并发处理经验，如消息队列与缓存的使用\"},"
                        + "{\"name\":\"团队协作\",\"weight\":0.2,\"status\":\"gap\",\"evidenceEventId\":null,"
                        + "\"suggestion\":\"补充跨团队协作经历\"}"
                        + "]}";
            case "ask":
                return "{\"question\":\"请介绍一个你在项目中攻克的最有挑战的问题，并说明你当时如何定位根因？\","
                        + "\"dimension\":\"relevance\",\"targetGap\":\"Java 后端开发\"}";
            case "followup":
                return "{\"question\":\"刚才提到的压测优化，具体通过哪些手段将 QPS 提升了 40%？\",\"shouldContinue\":false}";
            case "score":
                return "{\"scores\":{"
                        + "\"relevance\":{\"score\":4.0,\"reason\":\"回答贴合岗位要求，围绕项目攻坚展开\",\"quote\":\"最有挑战的问题\"},"
                        + "\"structure\":{\"score\":3.5,\"reason\":\"按背景-行动-结果组织，逻辑清晰\",\"quote\":\"负责订单表设计\"},"
                        + "\"evidence\":{\"score\":3.0,\"reason\":\"有量化结果支撑，但链路细节略少\",\"quote\":\"QPS 提升 40%\"},"
                        + "\"clarity\":{\"score\":4.0,\"reason\":\"表达流畅，术语使用准确\",\"quote\":\"定位根因\"},"
                        + "\"reflection\":{\"score\":3.5,\"reason\":\"有复盘意识\",\"quote\":\"如何定位根因\"}},"
                        + "\"total\":18.0,\"comment\":\"整体表现良好，建议补充更多量化细节\"}";
            case "moderation":
                return "{\"risk\":\"low\",\"categories\":[],\"reason\":\"内容合规，未命中风险项\",\"action\":\"pass\"}";
            case "summary":
                return "{\"issues\":[{\"name\":\"面试流程规范\",\"mentionCount\":3,\"samplePostIds\":[1,2,3]},"
                        + "{\"name\":\"技术面注重原理\",\"mentionCount\":2,\"samplePostIds\":[2,4]}]}";
            case "jdmerge":
                return "{\"content\":\"这是多岗位 JD 的深度汇总（Mock 模式）。\\n"
                        + "核心职责：负责多个不同岗位的综合招聘需求，涵盖岗位职责、技能要求与软素质要求。\\n"
                        + "技能要求：具备相关岗位的核心技术能力，掌握通用办公与协作工具。\\n"
                        + "软性要求：责任心强，沟通表达清晰，具备良好的学习能力与团队协作精神。\\n"
                        + "面试考察重点：岗位胜任力、项目经验与方法论、沟通协作与学习成长。\"}";
            case "support":
                if (prompt.contains("开场问候") || prompt.contains("第一次打开")) {
                    return "你好呀，我是兼程 AI 智能客服 🎧 关于简历优化、模拟面试、岗位市场、讨论区使用等问题都可以问我～有什么需要帮忙的吗？";
                }
                return supportChatReply(prompt);
            default:
                return "链路正常";
        }
    }

    /** Mock 模式客服续聊：解析对话历史中最后一条用户消息，按主题给出针对性回复，问什么都接得住。 */
    private String supportChatReply(String prompt) {
        String lastAsk = "";
        for (String line : prompt.split("\n")) {
            if (line.startsWith("user：")) {
                lastAsk = line.substring("user：".length()).trim();
            }
        }
        if (lastAsk.isBlank()) {
            return "已收到你的消息～关于简历优化、模拟面试、岗位市场或讨论区使用，告诉我你具体想了解哪方面？";
        }
        String ask = lastAsk.length() > 30 ? lastAsk.substring(0, 30) + "…" : lastAsk;
        if (lastAsk.contains("简历")) {
            return "针对「" + ask + "」：建议突出项目中的量化成果（如 QPS 提升 40%），按「背景-行动-结果」组织经历。你可以在「简历优化」一键生成 STAR 化描述，再做岗位匹配度分析～";
        }
        if (lastAsk.contains("面试")) {
            return "针对「" + ask + "」：先用「AI 模拟面试」摸底，系统会按岗位要求追问并生成评分。回答中多用数据支撑结论，复盘时补上反思维度更佳～";
        }
        if (lastAsk.contains("岗位") || lastAsk.contains("市场") || lastAsk.contains("投递") || lastAsk.contains("招聘")) {
            return "关于「" + ask + "」：你可以在「岗位市场」浏览并投递职位，系统支持多岗位 JD 汇总，帮你对比职责与技能要求，快速找到更匹配的机会～";
        }
        if (lastAsk.contains("讨论区") || lastAsk.contains("发帖")) {
            return "关于「" + ask + "」：登录后即可浏览和发布面经、行业话题，记得遵守发帖规范。积极参与优质讨论能获得更多曝光～";
        }
        if (lastAsk.contains("账号") || lastAsk.contains("登录") || lastAsk.contains("注册") || lastAsk.contains("隐私")) {
            return "关于「" + ask + "」：平台支持游客体验，登录后可完整使用简历、面试、岗位等功能。可在设置中管理个人资料与隐私选项～";
        }
        return "你问的是「" + ask + "」。小程建议结合「简历优化 / AI 模拟面试 / 岗位市场 / 讨论区」四大板块来实践效果更好～再说具体一点，我也能给出更精准的答案。";
    }

    /** Mock 模式 token 估算：文本长度 / 2，最小 1。 */
    private int estimateTokens(String text) {
        if (text == null || text.isBlank()) {
            return 1;
        }
        return Math.max(1, text.length() / MOCK_TOKENS_PER_CHARS);
    }

    private void safeInsert(AiCallLog callLog) {
        try {
            callLogMapper.insert(callLog);
        } catch (Exception e) {
            log.warn("ai_call_log write failed", e);
        }
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    private void acquire(Semaphore semaphore) {
        try {
            if (!semaphore.tryAcquire(10, java.util.concurrent.TimeUnit.SECONDS)) {
                throw BizException.model("模型并发已满，请稍后重试");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw BizException.model("请求被中断");
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 查询 DeepSeek 账号余额（成本看板展示）。
     * <p>走 DeepSeek 官方 {@code GET /user/balance}（balance_infos 数组）。
     * 查询失败不影响看板主流程：忽略该渠道，前端显示「未配置」提示。</p>
     */
    public List<Map<String, Object>> queryBalance() {
        List<Map<String, Object>> out = new ArrayList<>();
        if (props.isMock()) {
            return out;
        }
        try {
            if (props.getApiKey() != null && !props.getApiKey().isBlank()) {
                queryDeepSeekBalance(out);
            }
        } catch (Exception e) {
            log.warn("balance query failed: {}", e.getMessage());
        }
        return out;
    }

    private void queryDeepSeekBalance(List<Map<String, Object>> out) throws IOException {
        String resp = restClient.get()
                .uri("/user/balance")
                .header("Authorization", "Bearer " + props.getApiKey())
                .retrieve()
                .body(String.class);
        JsonNode root = objectMapper.readTree(resp);
        JsonNode infos = root.path("balance_infos");
        if (infos.isMissingNode() || infos.isNull()) {
            infos = root.isArray() ? root : null;
        }
        if (infos == null) {
            return;
        }
        for (JsonNode it : infos) {
            Map<String, Object> b = new HashMap<>();
            b.put("provider", "deepseek");
            b.put("model", "全部");
            b.put("currency", it.path("currency").asText("CNY"));
            b.put("totalBalance", it.path("total_balance").asText("0"));
            b.put("grantedBalance", it.path("granted_balance").asText("0"));
            b.put("toppedUpBalance", it.path("topped_up_balance").asText("0"));
            out.add(b);
        }
    }

    public String getModelChat() {
        return props.getModelChat();
    }

    public String getModelReason() {
        return props.getModelReason();
    }

    private record ChatReply(String content, Integer promptTokens, Integer completionTokens) {
    }
}