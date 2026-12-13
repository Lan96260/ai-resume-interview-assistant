package com.example.ai_interview.resume;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 证据链校验器（文档 3.1 节"服务端校验算法"，必须按此实现，不能只靠提示词）。
 * <p>职责：从改写句子中抽取三类事实断言（数字/专有名词/引号内容），
 * 在证据来源文本中逐一核对；任一断言无来源 → 整句判定为无据。</p>
 */
@Component
public class EvidenceValidator {

    private static final Logger log = LoggerFactory.getLogger(EvidenceValidator.class);

    // 1. 数字类：阿拉伯数字（含小数、百分比）
    private static final Pattern ARABIC_NUMBER =
            Pattern.compile("\\d+(?:\\.\\d+)?%?");
    // 2. 中文数字：二字及以上数字串（三十/三千/两千五），或单数字符带单位（三个、五十人、5000人次）
    private static final Pattern CHINESE_NUMBER =
            Pattern.compile("[零一二两三四五六七八九十百千万]{2,}|[零一二两三四五六七八九十][个年月至日人次万元]");
    // 3. 专有名词 / 技术词：连续英文/数字/符号，支持最多两段词
    private static final Pattern TECH_TERM =
            Pattern.compile("[A-Za-z][A-Za-z0-9+#.-]*(?:\\s+[A-Za-z][A-Za-z0-9+#.-]*)*");
    // 4. 引号内容："..." 与 「...」
    private static final Pattern QUOTED =
            Pattern.compile("\"([^\"]+)\"|「([^」]+)」|『([^』]+)』");

    // 中文数字 → 阿拉伯数字（小数除外，仅支持整数，最大不超过"千"级常用简历数值）
    private static final String[] CN_DIGITS = {"零", "一", "二", "三", "四", "五", "六", "七", "八", "九"};

    /**
     * 从改写后的句子中抽取事实断言。
     */
    public List<String> extractAssertions(String sentence) {
        Set<String> assertions = new LinkedHashSet<>();
        if (sentence == null || sentence.isBlank()) {
            return List.of();
        }

        Matcher m = ARABIC_NUMBER.matcher(sentence);
        while (m.find()) {
            assertions.add(m.group());
        }

        Matcher cm = CHINESE_NUMBER.matcher(sentence);
        while (cm.find()) {
            String s = cm.group();
            if (s != null && !s.isBlank() && s.length() >= 1) {
                assertions.add(s);
            }
        }

        Matcher t = TECH_TERM.matcher(sentence);
        while (t.find()) {
            String term = t.group();
            if (term != null && term.length() >= 3 && !term.matches("(?i)^(the|and|with|for|from|into|that|this|were|was|have)$")) {
                assertions.add(term);
            }
        }

        Matcher q = QUOTED.matcher(sentence);
        while (q.find()) {
            String quote = q.group(1) != null ? q.group(1) : (q.group(2) != null ? q.group(2) : q.group(3));
            if (quote != null && !quote.isBlank()) {
                assertions.add(quote);
            }
        }
        return new ArrayList<>(assertions);
    }

    /**
     * 校验：句子的所有断言是否都能在来源文本中找到依据。
     *
     * @param evidenceRefs 该句引用的所有事件 evidence_ref
     * @return 无来源的断言列表；为空表示全部有据（通过）
     */
    public List<String> findUnsupported(String sentence, List<String> evidenceRefs) {
        String source = String.join("\n", evidenceRefs);
        List<String> assertions = extractAssertions(sentence);
        List<String> unsupported = new ArrayList<>();
        for (String assertion : assertions) {
            if (!isSupported(assertion, source)) {
                unsupported.add(assertion);
            }
        }
        if (!unsupported.isEmpty()) {
            log.info("evidence check failed. assertions={} unsupported={}", assertions, unsupported);
        }
        return unsupported;
    }

    private boolean isSupported(String assertion, String source) {
        if (assertion == null || assertion.isBlank()) {
            return true;
        }
        for (String variant : normalizedVariants(assertion)) {
            if (variant != null && !variant.isBlank() && containsIgnoreCase(source, variant)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 断言归一化：30% ↔ 百分之三十 ↔ 30％；大小写、全半角宽容；技术词去除空格以兼容 SpringBoot。
     */
    List<String> normalizedVariants(String assertion) {
        List<String> variants = new ArrayList<>();
        variants.add(assertion);

        // 数字归一化
        String numberOnly = assertion.replaceAll("[%％]", "");
        if (numberOnly.matches("\\d+(\\.\\d+)?")) {
            variants.add(assertion.replace('%', '％'));
            // 30% -> 百分之三十
            String cn = arabicToChinese(numberOnly);
            if (cn != null) {
                variants.add(cn);
                variants.add("百分之" + cn);
            }
        }
        // 全角数字 → 半角
        String fullWidth = convertFullWidthToHalfWidth(assertion);
        if (!fullWidth.equals(assertion)) {
            variants.add(fullWidth);
        }
        // 技术词去除空格：Spring Boot → SpringBoot
        if (assertion.contains(" ")) {
            variants.add(assertion.replace(" ", ""));
        }
        return variants;
    }

    /**
     * 阿拉伯数字转中文（支持 1-9999）。
     */
    String arabicToChinese(String number) {
        try {
            long n = Math.round(Double.parseDouble(number));
            if (n <= 0 || n > 9999) {
                return null;
            }
            return intToCn((int) n);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String intToCn(int n) {
        if (n < 10) {
            return CN_DIGITS[n];
        }
        StringBuilder sb = new StringBuilder();
        int thousand = n / 1000;
        int hundred = (n % 1000) / 100;
        int ten = (n % 100) / 10;
        int one = n % 10;
        if (thousand > 0) {
            sb.append(CN_DIGITS[thousand]).append('千');
        }
        if (hundred > 0) {
            sb.append(CN_DIGITS[hundred]).append('百');
        } else if (thousand > 0 && (ten > 0 || one > 0)) {
            sb.append('零');
        }
        if (ten > 0) {
            if (ten == 1 && thousand == 0 && hundred == 0) {
                sb.append('十');
            } else {
                sb.append(CN_DIGITS[ten]).append('十');
            }
        } else if (hundred > 0 && one > 0) {
            sb.append('零');
        }
        if (one > 0) {
            sb.append(CN_DIGITS[one]);
        }
        return sb.toString();
    }

    private boolean containsIgnoreCase(String text, String keyword) {
        if (text == null || keyword == null) {
            return false;
        }
        return text.toLowerCase().contains(keyword.toLowerCase());
    }

    private String convertFullWidthToHalfWidth(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c >= '０' && c <= '９') {
                sb.append((char) (c - '０' + '0'));
            } else if (c == '％') {
                sb.append('%');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}