package com.example.ai_interview.ai;

import com.example.ai_interview.config.DeepSeekProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import org.mockito.ArgumentCaptor;

/**
 * M5 A11 验收：LLM_MOCK 模式下不发起真实网络调用，返回与真实 schema 一致的合法 JSON，
 * 并照常写入 ai_call_log（支撑成本看板与断网答辩演示）。
 */
class LlmMockTest {

    private DeepSeekProperties props;
    private AiCallLogMapper callLogMapper;
    private LlmClient client;
    private final JsonMapper mapper = JsonMapper.builder().build();

    @BeforeEach
    void setUp() {
        props = new DeepSeekProperties();
        props.setMock(true);
        props.setApiKey(""); // Mock 模式不校验 Key
        callLogMapper = mock(AiCallLogMapper.class);
        client = new LlmClient(props, mapper, callLogMapper);
    }

    @Test
    void extractReturnsValidJsonAndLogsScene() throws Exception {
        String reply = client.chat("请抽取工作经历", null, null, null, "extract");
        JsonNode root = mapper.readTree(reply);
        assertTrue(root.has("events"), "extract mock 应返回 events 数组");
        assertTrue(root.get("events").isArray());

        ArgumentCaptor<AiCallLog> captor = ArgumentCaptor.forClass(AiCallLog.class);
        verify(callLogMapper).insert(captor.capture());
        AiCallLog log = captor.getValue();
        assertEquals("extract", log.getScene());
        assertEquals(1, log.getSuccess());
        assertNotNull(log.getPromptTokens());
        assertNotNull(log.getCompletionTokens());
    }

    @Test
    void allScenesReturnParseableJson() throws Exception {
        String[] scenes = {"rewrite", "match", "ask", "followup", "score", "moderation", "summary"};
        for (String scene : scenes) {
            String reply = client.chat("请输出 " + scene + " 结果", null, 0.3, 800, scene);
            JsonNode node = mapper.readTree(reply);
            assertTrue(node != null && !node.isNull(), scene + " mock 应返回可解析 JSON");
        }
    }
}