package com.example.ai_interview.forum;

import com.example.ai_interview.ai.JsonGuard;
import com.example.ai_interview.ai.LlmClient;
import com.example.ai_interview.ai.PromptLoader;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * M5 合规审核（说明书 13.6 / 13.7(1) 节）。
 * <p>双通道：本地敏感词库（零成本即时拦截） + AI 审核（moderation_v1）。
 * 手机号/身份证本地正则先行脱敏，A 字段留原文、B 字段存脱敏版；AI 判定 high 转人工、
 * mask 自动脱敏、pass 正常发布。</p>
 */
@Component
public class ModerationService {

    private static final Logger log = LoggerFactory.getLogger(ModerationService.class);

    /** 本地敏感词（示例：违规广告、封建迷信、政治敏感等大类，按课设口径收敛，可扩展） */
    private static final List<String> SENSITIVE_WORDS = List.of("代开发票", "办证", "刷单兼职", "博彩", "赌博", "色情");

    private static final Pattern PHONE = Pattern.compile("1[3-9]\\d{9}");
    private static final Pattern ID_CARD = Pattern.compile("\\d{17}[\\dXx]");

    private final JsonGuard jsonGuard;
    private final PromptLoader promptLoader;

    public ModerationService(JsonGuard jsonGuard, PromptLoader promptLoader) {
        this.jsonGuard = jsonGuard;
        this.promptLoader = promptLoader;
    }

    /** AI 审核结果（moderation_v1 输出契约）。 */
    public static class ModerationResult {

        @NotNull
        public String risk = "low";
        public List<String> categories = List.of();
        public String reason = "";
        @NotNull
        public String action = "pass";
        public String maskedText;
    }

    /**
     * 审核一条内容，返回：
     * - action=pass：直接发布
     * - action=mask：result.maskedText 为脱敏后的文本，按脱敏版发布
     * - action=hold：置 pending 转人工
     * AI 不可用时自动降级：仅本地规则（有敏感词→hold，含脱敏→mask，其余 pass）。
     */
    public ModerationResult moderate(String tag, String title, String content) {
        ModerationResult result = new ModerationResult();

        // 1) 本地脱敏先行：命中手机号/身份证时，即使 AI 不可用也保证隐私不外泄
        String maskedTitle = mask(title);
        String maskedContent = mask(content);
        boolean hasPii = !maskedTitle.equals(title) || !maskedContent.equals(content);
        if (!hasPii) {
            maskedTitle = null;
            maskedContent = null;
        }

        // 2) 本地敏感词
        for (String w : SENSITIVE_WORDS) {
            if (content.contains(w) || title.contains(w)) {
                result.risk = "high";
                result.categories = List.of("violent_or_prohibited");
                result.reason = "命中本地敏感词: " + w;
                result.action = "hold";
                return result;
            }
        }

        // 3) AI 审核
        try {
            String prompt = promptLoader.render("moderation_v1", Map.of(
                    "tag", nvl(tag), "title", nvl(title), "content", nvl(content)));
            ModerationResult ai = jsonGuard.callJson(prompt, ModerationResult.class, "moderation");
            if (ai != null) {
                result.risk = ai.risk == null ? "low" : ai.risk;
                result.categories = ai.categories;
                result.reason = ai.reason;
                result.action = ai.action == null ? "pass" : ai.action;
            }
        } catch (Exception e) {
            log.warn("moderation ai degraded to local rules: {}", e.getMessage());
        }

        // 统一策略：AI 判定 high → 无论如何转人工
        if ("high".equals(result.risk) && !"hold".equals(result.action)) {
            result.action = "hold";
        }
        // mask 但本地无 PII 时按 pass 处理，避免 AI 误报造成空脱敏
        if ("mask".equals(result.action) && !hasPii && content.length() <= 1000 && !content.contains("*")) {
            result.action = "pass";
        }
        if ("mask".equals(result.action)) {
            result.maskedText = maskedContent;
        }
        return result;
    }

    /** 手机号/身份证一对一打码（A 字段留原文，B 字段存脱敏）。 */
    public String mask(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String s = PHONE.matcher(text).replaceAll(m -> m.group().charAt(0) + "****" + m.group().substring(7));
        return ID_CARD.matcher(s).replaceAll(m -> maskIdCard(m.group()));
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }

    private String maskIdCard(String id) {
        if (id.length() != 18) {
            return id;
        }
        return id.substring(0, 4) + "**********" + id.substring(14);
    }
}