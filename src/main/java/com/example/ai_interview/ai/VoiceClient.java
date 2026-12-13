package com.example.ai_interview.ai;

import com.example.ai_interview.common.BizException;
import com.example.ai_interview.config.VoiceProperties;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 语音侧车统一网关（文档 5.5.3 节）。
 * <p>职责：调用 Python 侧车 /asr /tts、超时控制、ai_call_log 延迟埋点（scene=asr/tts）。</p>
 */
@Component
public class VoiceClient {

    private static final Logger log = LoggerFactory.getLogger(VoiceClient.class);

    /** 与侧车别名保持一致（侧车缺省为当前环境变量） */
    private static final String MODEL_ASR = "paraformer-realtime-v2";
    private static final String MODEL_TTS = "cosyvoice-v2";

    private final VoiceProperties props;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final AiCallLogMapper callLogMapper;

    public VoiceClient(VoiceProperties props, ObjectMapper objectMapper, AiCallLogMapper callLogMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
        this.callLogMapper = callLogMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(props.getConnectTimeoutMs());
        factory.setReadTimeout(props.getReadTimeoutMs());
        this.restClient = RestClient.builder()
                .baseUrl(props.getBaseUrl())
                .requestFactory(factory)
                .build();
    }

    /** ASR 结果。 */
    public record AsrResult(String text, double confidence, int durationMs) {
    }

    /**
     * 语音转写：上传录音 → 侧车 /asr → {text, confidence, durationMs}，并写入 ai_call_log。
     *
     * @param audio    录音字节
     * @param format   音频格式（wav/mp3/webm）
     * @param hotwords 逗号分隔热词表（可为空）
     */
    public AsrResult recognize(byte[] audio, String format, String hotwords) {
        long start = System.nanoTime();
        AiCallLog callLog = new AiCallLog();
        callLog.setScene("asr");
        callLog.setModel(MODEL_ASR);
        callLog.setAudioSeconds(BigDecimal.valueOf(audio.length / 32000.0));
        callLog.setSuccess(0);
        try {
            NamedByteArrayResource file = new NamedByteArrayResource(audio, "audio." + (format == null ? "wav" : format));
            MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
            form.add("file", file);
            form.add("format", format == null || format.isBlank() ? "wav" : format);
            form.add("hotwords", hotwords == null ? "" : hotwords);

            String body = restClient.post()
                    .uri("/asr")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .body(String.class);
            JsonNode root = objectMapper.readTree(body);
            if (!root.path("text").isValueNode()) {
                throw new IllegalStateException("asr 响应缺少 text: " + body);
            }
            AsrResult result = new AsrResult(
                    root.path("text").asText(),
                    root.path("confidence").asDouble(0.9),
                    root.path("durationMs").asInt(0));
            callLog.setSuccess(1);
            return result;
        } catch (Exception e) {
            callLog.setErrorMsg(truncate(e.getMessage(), 500));
            throw BizException.model("语音识别失败: " + e.getMessage());
        } finally {
            callLog.setLatencyMs(elapsedMs(start));
            callLog.setCreatedAt(LocalDateTime.now());
            safeInsert(callLog);
        }
    }

    /**
     * 文本合成：TTS 合成题目音频 → 音频字节，并写入 ai_call_log。
     *
     * @param text  合成文本
     * @param voice 音色；null 用默认
     * @param speed 语速倍率；<=0 用默认
     * @return 音频字节（wav 或 mp3，由侧车决定）
     */
    public byte[] synthesize(String text, String voice, Double speed) {
        long start = System.nanoTime();
        AiCallLog callLog = new AiCallLog();
        callLog.setScene("tts");
        callLog.setModel(MODEL_TTS);
        callLog.setChars(text == null ? 0 : text.length());
        callLog.setSuccess(0);
        try {
            if (text == null || text.isBlank()) {
                throw new IllegalStateException("tts 文本为空");
            }
            byte[] audio = restClient.post()
                    .uri("/tts")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("text", text,
                            "voice", voice == null ? props.getDefaultVoice() : voice,
                            "speed", speed == null || speed <= 0 ? 1.0 : speed))
                    .retrieve()
                    .body(byte[].class);
            if (audio == null || audio.length == 0) {
                throw new IllegalStateException("tts 返回空音频");
            }
            callLog.setSuccess(1);
            return audio;
        } catch (Exception e) {
            callLog.setErrorMsg(truncate(e.getMessage(), 500));
            throw BizException.model("语音合成失败: " + e.getMessage());
        } finally {
            callLog.setLatencyMs(elapsedMs(start));
            callLog.setCreatedAt(LocalDateTime.now());
            safeInsert(callLog);
        }
    }

    /** 判断音频字节是否为 WAV（RIFF 头）；否则按 MP3 处理。 */
    public static String guessExtension(byte[] audio) {
        if (audio != null && audio.length > 4
                && (audio[0] & 0xFF) == 0x52 && (audio[1] & 0xFF) == 0x49
                && (audio[2] & 0xFF) == 0x46 && (audio[3] & 0xFF) == 0x46) {
            return "wav";
        }
        return "mp3";
    }

    private Integer elapsedMs(long startNanos) {
        return (int) ((System.nanoTime() - startNanos) / 1_000_000);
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

    /** ByteArrayResource 子类：multipart 上传需要文件名。 */
    private static class NamedByteArrayResource extends ByteArrayResource {
        private final String filename;

        NamedByteArrayResource(byte[] data, String filename) {
            super(data, "audio");
            this.filename = filename;
        }

        @Override
        public String getFilename() {
            return filename;
        }
    }
}