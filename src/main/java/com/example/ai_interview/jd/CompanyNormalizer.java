package com.example.ai_interview.jd;

/**
 * 公司名归一化：全角转半角、去空白、统一括号与常见后缀，用于重复录入识别。
 */
public final class CompanyNormalizer {

    private CompanyNormalizer() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim();
        // 全角转半角
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '\u3000') {
                sb.append(' ');
            } else if (c >= '\uFF01' && c <= '\uFF5E') {
                sb.append((char) (c - 0xFEE0));
            } else {
                sb.append(c);
            }
        }
        s = sb.toString().replaceAll("[\\s\\p{Z}]", "").toLowerCase();
        // 统一括号
        s = s.replace("（", "(").replace("）", ")");
        // 常见表述后缀归一
        s = s.replace("股份有限公司", "股份")
                .replace("有限责任公司", "有限")
                .replace("有限公司", "有限")
                .replace("集团", "")
                .replace("公司", "");
        s = s.replaceAll("[()（）]", "");
        return s.trim();
    }
}