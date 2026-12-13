package com.example.ai_interview.resume;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * EvidenceValidator 服务端校验算法测试（文档 3.1 节，面试/简历双线程共用核心）。
 * 验证规则：三类断言（数字、专有名词、引号）+ 数字归一化 + 任一断言无来源则整句无据。
 */
class EvidenceValidatorTest {

    private final EvidenceValidator validator = new EvidenceValidator();

    @Test
    void assertions_extractNumbersPercentAndTechTerms() {
        String sentence = "使用 Spring Boot 与 MySQL 优化接口，响应时间从 800ms 降至 220ms，性能提升百分之三十。";
        List<String> assertions = validator.extractAssertions(sentence);
        System.out.println("assertions = " + assertions);
        assertTrue(assertions.contains("800"), "应抽取阿拉伯数字 800");
        assertTrue(assertions.contains("220"), "应抽取阿拉伯数字 220");
        assertTrue(assertions.contains("Spring Boot"), "应抽取技术词 Spring Boot");
        assertTrue(assertions.contains("MySQL"), "应抽取技术词 MySQL");
    }

    @Test
    void pass_whenAllAssertionsFoundInEvidence() {
        String evidence = "在XX公司实习期间，负责订单系统接口优化，引入Redis缓存热点数据，接口平均响应时间从800ms降到220ms";
        String suggested = "针对订单查询热点数据引入 Redis 缓存，将接口平均响应时间从 800ms 降至 220ms";
        List<String> unsupported = validator.findUnsupported(suggested, List.of(evidence));
        assertTrue(unsupported.isEmpty(), "所有断言都能在 evidenceRef 找到来源，不应被丢弃: " + unsupported);
    }

    @Test
    void drop_whenNumberNotInEvidence() {
        String evidence = "负责订单系统接口优化，引入Redis缓存热点数据";
        String fabricated = "接口平均响应时间从 800ms 降至 220ms，性能提升 40%";
        List<String> unsupported = validator.findUnsupported(fabricated, List.of(evidence));
        assertTrue(unsupported.contains("800"), "原文无 800，应判定为无据");
        assertTrue(unsupported.contains("220"), "原文无 220，应判定为无据");
        assertTrue(unsupported.contains("40%"), "原文无 40%，应判定为无据");
    }

    @Test
    void drop_whenChineseNumberNotInEvidence() {
        String evidence = "负责数据库优化";
        String fabricated = "服务了五十个客户，日活三千人";
        List<String> unsupported = validator.findUnsupported(fabricated, List.of(evidence));
        assertEquals(false, unsupported.isEmpty(), "中文数字无来源应被丢弃: " + unsupported);
    }

    @Test
    void normalizePercentVariants() {
        List<String> variants = validator.normalizedVariants("30%");
        assertTrue(variants.contains("百分之三十"), "30% 归一化应包含 百分之三十: " + variants);
        assertTrue(variants.contains("30％"), "30% 归一化应包含全角 30％: " + variants);

        // 原文写作"百分之三十"，断言写作"30%"也能命中
        assertTrue(validator.findUnsupported("订单量提升 30%", List.of("订单量提升百分之三十")).isEmpty());
    }

    @Test
    void normalizeChineseNumberToArabic() {
        assertEquals("三十", validator.arabicToChinese("30"));
        assertEquals("二百二十", validator.arabicToChinese("220"));
        assertEquals("八百", validator.arabicToChinese("800"));
        assertEquals("三千", validator.arabicToChinese("3000"));
        assertEquals("五千", validator.arabicToChinese("5000"));
    }

    @Test
    void normalizeTechTermWithoutSpace() {
        // 原文写 SpringBoot，建议写 Spring Boot，应视为等价
        assertTrue(validator.findUnsupported("使用 Spring Boot 构建服务", List.of("使用SpringBoot构建服务")).isEmpty());
    }

    @Test
    void quoteAssertionMustHaveSource() {
        // 引号内容无来源 → 丢弃
        List<String> unsupported = validator.findUnsupported("实现了公司内部表彰的「最佳新人奖」",
                List.of("负责日常开发"));
        assertTrue(!unsupported.isEmpty(), "引号内容在原文无来源应被丢弃: " + unsupported);
    }
}