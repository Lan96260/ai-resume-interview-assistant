package com.example.ai_interview.voice;

import com.example.ai_interview.jd.CapabilityGap;
import com.example.ai_interview.resume.ResumeEvent;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * ASR 热词表生成（文档 5.4.1 节）。
 * 来源：简历技能/项目事件中的技术栈 + JD 能力缺口，去重后以逗号分隔注入 ASR，提升专业术语识别率。
 * <p>优先级：英文/数字技术词（JAVA、MySQL8、K8s、gRPC）优先；其次中文技术术语（分布式、微服务等，取自词典）；
 * 最后 JD 缺口能力。实体/角色/结构短语（负责人、公司、使用、当时…）一律过滤。</p>
 */
@Service
public class HotwordService {

    private static final int MAX_HOTWORDS = 30;

    /** 英文/数字技术词：JAVA、MySQL8、K8s、gRPC 等。 */
    private static final java.util.regex.Pattern TECH_WORD =
            java.util.regex.Pattern.compile("[A-Za-z][A-Za-z0-9+#._\\-]{1,19}");

    /** 中文技术术语白名单：仅这些词进入热词，避免实体/标题碎片污染。 */
    private static final Set<String> CN_TECH_DICT = Set.of(
            "分布式", "微服务", "消息队列", "多线程", "高并发", "秒杀", "数据库",
            "缓存", "索引", "事务", "幂等", "一致性", "检索", "中间件", "容器",
            "编排", "实时计算", "数据治理", "支付", "对账", "库存", "订单",
            "网关", "熔断", "限流", "降级", "流控", "监控", "告警", "链路追踪");

    /** 英文停用词与通用动词。 */
    private static final Set<String> STOP_WORDS = Set.of(
            "and", "or", "the", "with", "from", "for", "under", "http", "https", "com");

    /** 生成逗号分隔的热词表；同时保存到 session.hotwordsJson。 */
    public String buildHotwords(List<ResumeEvent> events, List<CapabilityGap> gaps) {
        Set<String> words = new LinkedHashSet<>();
        // 1) 英文/数字技术词优先：从事件标题、STAR 描述、缺口能力全量提取
        List<String> rawPool = new ArrayList<>();
        if (events != null) {
            for (ResumeEvent e : events) {
                rawPool.add(e.getTitle());
                rawPool.add(e.getStarSituation());
                rawPool.add(e.getStarTask());
                rawPool.add(e.getStarAction());
            }
        }
        if (gaps != null) {
            for (CapabilityGap g : gaps) {
                rawPool.add(g.getCapability());
            }
        }
        for (String raw : rawPool) {
            collectEnglishWords(words, raw);
        }
        // 2) 中文技术术语（词典匹配，避免实体词）
        for (String raw : rawPool) {
            collectCnTerms(words, raw);
        }
        // 3) 缺口能力名整体纳入（LLM 输出多为技术名词短语）
        if (gaps != null) {
            for (CapabilityGap g : gaps) {
                addIfUsable(words, g.getCapability());
            }
        }
        List<String> list = words.stream().limit(MAX_HOTWORDS).toList();
        return String.join(",", list);
    }

    private void collectEnglishWords(Set<String> words, String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        Matcher m = TECH_WORD.matcher(raw);
        while (m.find()) {
            addIfUsable(words, m.group());
        }
    }

    private void collectCnTerms(Set<String> words, String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        for (String term : CN_TECH_DICT) {
            if (raw.contains(term)) {
                words.add(term);
            }
        }
    }

    private void addIfUsable(Set<String> words, String t) {
        if (t == null) {
            return;
        }
        String item = t.trim();
        if (item.isEmpty()) {
            return;
        }
        // 段落/带标点短语不整段纳入（含空格/斜杠/分隔符）；其中英文单词已由前两步单独提取
        if (item.chars().filter(c -> c == ' ' || c == '/' || c == ',' || c == '，' || c == '、' || c == '\n').count() > 0) {
            return;
        }
        // 全数字、英文停用词、单字母过滤
        String lower = item.toLowerCase();
        if (STOP_WORDS.contains(lower)) {
            return;
        }
        if (item.codePoints().allMatch(Character::isDigit)) {
            return;
        }
        if (item.length() == 1 && Character.isLetter(item.charAt(0))) {
            return;
        }
        // 过滤实体/角色词（结尾含公司/负责人/项目/模块等）
        if (item.endsWith("公司") || item.endsWith("负责人") || item.endsWith("项目")
                || item.endsWith("模块") || item.endsWith("体系") || item.endsWith("团队")
                || item.endsWith("部门") || item.endsWith("工程师") || item.endsWith("经验")
                || item.contains("。" ) || item.contains("，") || item.contains("、")) {
            return;
        }
        words.add(item);
    }
}