package com.example.ai_interview.ai;

import com.example.ai_interview.common.BizException;
import tools.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * JsonGuard 三层防护（文档 10.1 节）：
 * 1. 剥离代码块包裹，截取首 { 到末 }；
 * 2. Jackson 反序列化 + Bean Validation 校验；
 * 3. 失败后用带错误信息的提示词重试一次，仍失败则走降级（返回 null），避免下游 NPE。
 */
@Component
public class JsonGuard {

    private static final Logger log = LoggerFactory.getLogger(JsonGuard.class);

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    public JsonGuard(LlmClient llmClient, ObjectMapper objectMapper, Validator validator) {
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    /**
     * 标准调用：使用 deepseek-chat，temperature=0.3，maxTokens=800。
     */
    public <T> T callJson(String prompt, Class<T> type) {
        return callJson(prompt, type, 0.3, 800, null, null);
    }

    /**
     * 标准调用（带场景埋点）：scene 写入 ai_call_log 供成本核算（M5 25 项）。
     */
    public <T> T callJson(String prompt, Class<T> type, @Nullable String scene) {
        return callJson(prompt, type, 0.3, 800, null, scene);
    }

    /**
     * 灵活调用入口。
     *
     * @param model null 时使用 deepseek-chat
     */
    public <T> T callJson(String prompt, Class<T> type,
                          @Nullable Double temperature, @Nullable Integer maxTokens,
                          @Nullable String model) {
        return callJson(prompt, type, temperature, maxTokens, model, null);
    }

    /**
     * 灵活调用入口（带场景埋点）。
     */
    public <T> T callJson(String prompt, Class<T> type,
                          @Nullable Double temperature, @Nullable Integer maxTokens,
                          @Nullable String model, @Nullable String scene) {
        String raw = llmClient.chat(prompt, model, temperature, maxTokens, scene);
        try {
            String json = extract(raw);
            return parseAndValidate(json, type);
        } catch (Exception first) {
            log.warn("json parse failed first time: {}", first.getMessage());
            String retryPrompt = prompt + "\n\n上次输出解析失败：" + first.getMessage()
                    + "\n请只输出合法 JSON，不要任何解释文字，不要使用代码块包裹。";
            String raw2 = llmClient.chat(retryPrompt, model, temperature, maxTokens, scene);
            try {
                return parseAndValidate(extract(raw2), type);
            } catch (Exception second) {
                log.error("json parse failed after retry; return null fallback", second);
                return null;
            }
        }
    }

    /**
     * 剥离 ```json 包裹，截取首 { 到末 }。找不到合法 JSON 边界时抛参数异常。
     */
    public String extract(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("model returned null");
        }
        String text = raw.trim();
        if (text.startsWith("```")) {
            text = text.replaceAll("(?s)^```[a-zA-Z]*\\s*", "").replaceAll("(?s)\\s*```$", "");
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("no json object found in output: " + truncate(raw, 200));
        }
        return text.substring(start, end + 1);
    }

    private <T> T parseAndValidate(String json, Class<T> type) throws Exception {
        T obj = objectMapper.readValue(json, type);
        Set<ConstraintViolation<T>> violations = validator.validate(obj);
        if (!violations.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (ConstraintViolation<T> v : violations) {
                sb.append(v.getPropertyPath()).append(" ").append(v.getMessage()).append("; ");
            }
            throw new IllegalArgumentException("bean validation failed: " + sb);
        }
        return obj;
    }

    private String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) + "..." : String.valueOf(s);
    }
}