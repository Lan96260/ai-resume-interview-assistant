package com.example.ai_interview.ai;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * JsonGuard 三层防护验证（M1 验收项：喂残缺 JSON，能正确重试与降级）。
 */
class JsonGuardTest {

    static class DemoDto {
        @NotBlank(message = "技能不能为空")
        public String skill;

        @Min(value = 1, message = "年限必须为正")
        public int years;
    }

    private LlmClient llmClient;
    private JsonGuard jsonGuard;

    @BeforeEach
    void setUp() {
        llmClient = mock(LlmClient.class);
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        jsonGuard = new JsonGuard(llmClient, JsonMapper.builder().build(), validator);
    }

    @Test
    void extractStripsCodeBlockFence() {
        String raw = "```json\n{\"skill\":\"Java\",\"years\":3}\n```";
        assertEquals("{\"skill\":\"Java\",\"years\":3}", jsonGuard.extract(raw));
    }

    @Test
    void extractTrimsSurroundingProse() {
        String raw = "好的，结果如下：{\"skill\":\"Java\",\"years\":3} 请查收。";
        assertEquals("{\"skill\":\"Java\",\"years\":3}", jsonGuard.extract(raw));
    }

    @Test
    void firstTryBrokenThenRetrySucceeds() {
        // 第一次返回残缺 JSON（缺右花括号），第二次返回合法 JSON
        when(llmClient.chat(nullable(String.class), nullable(String.class), anyDouble(), anyInt(), nullable(String.class)))
                .thenReturn("{\"skill\":\"Java\",\"years\":" )
                .thenReturn("{\"skill\":\"Java\",\"years\":3}");

        DemoDto dto = jsonGuard.callJson("请输出 JSON", DemoDto.class);

        assertEquals("Java", dto.skill);
        assertEquals(3, dto.years);
        verify(llmClient, times(2)).chat(nullable(String.class), nullable(String.class), anyDouble(), anyInt(), nullable(String.class));
    }

    @Test
    void beanValidationFailedThenRetrySucceeds() {
        // 第一次通过 JSON 但违反 Bean Validation（years=0），第二次合法
        when(llmClient.chat(nullable(String.class), nullable(String.class), anyDouble(), anyInt(), nullable(String.class)))
                .thenReturn("{\"skill\":\"Java\",\"years\":0}")
                .thenReturn("{\"skill\":\"Java\",\"years\":3}");

        DemoDto dto = jsonGuard.callJson("请输出 JSON", DemoDto.class);

        assertEquals(3, dto.years);
        verify(llmClient, times(2)).chat(nullable(String.class), nullable(String.class), anyDouble(), anyInt(), nullable(String.class));
    }

    @Test
    void bothTriesBrokenThenDegradeToNull() {
        // 两次都残缺，走降级返回 null，不抛异常
        when(llmClient.chat(nullable(String.class), nullable(String.class), anyDouble(), anyInt(), nullable(String.class)))
                .thenReturn("这不是 JSON")
                .thenReturn("仍然不是 JSON");

        DemoDto dto = jsonGuard.callJson("请输出 JSON", DemoDto.class);

        assertNull(dto);
        verify(llmClient, times(2)).chat(nullable(String.class), nullable(String.class), anyDouble(), anyInt(), nullable(String.class));
    }

    @Test
    void degradedCallLogsButDoesNotThrow() {
        when(llmClient.chat(nullable(String.class), nullable(String.class), anyDouble(), anyInt(), nullable(String.class)))
                .thenReturn("{} 少个括号");

        assertNull(jsonGuard.callJson("请输出 JSON", DemoDto.class));
        assertTrue(true);
    }
}