package com.example.ai_interview.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 提示词模板加载器。
 * 从 classpath:prompts/{code}_{version}.md 加载，并做 {{var}} 占位符渲染。
 * 说明：完整版本管理（与 DB 中 prompt_template 表比对）在后续迭代接入，当前先保证模板可复用。
 */
@Component
public class PromptLoader {

    private static final Logger log = LoggerFactory.getLogger(PromptLoader.class);

    private final ConcurrentHashMap<String, String> cache = new ConcurrentHashMap<>();

    /**
     * 渲染模板。
     *
     * @param code    模板名，如 extract_v1
     * @param vars    占位符变量，key 不含 {{ }}，如 resume_text
     */
    public String render(String code, Map<String, String> vars) {
        String template = cache.computeIfAbsent(code, this::load);
        String result = template;
        for (Map.Entry<String, String> e : vars.entrySet()) {
            result = result.replace("{{" + e.getKey() + "}}", e.getValue() == null ? "" : e.getValue());
        }
        return result;
    }

    private String load(String code) {
        String path = "prompts/" + code + ".md";
        try {
            ClassPathResource resource = new ClassPathResource(path);
            return new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("prompt template not found: " + path, e);
            throw new IllegalStateException("提示词模板缺失: " + path);
        }
    }
}