package com.example.ai_interview.ai;

import com.example.ai_interview.common.BizException;
import com.example.ai_interview.config.VoiceProperties;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 前端按句合成代理（文档 5.5 节）：接收单句文本，转发语音侧车 /tts，返回音频字节。
 * <p>用途：前端把 AI 回复按标点切成 ≤20 字句子后逐句调用本端点，逐句入队播放。</p>
 */
@RestController
@RequestMapping("/api/voice")
public class VoiceTtsController {

    private final VoiceClient voiceClient;
    private final VoiceProperties voiceProperties;

    public VoiceTtsController(VoiceClient voiceClient, VoiceProperties voiceProperties) {
        this.voiceClient = voiceClient;
        this.voiceProperties = voiceProperties;
    }

    /** POST /api/voice/tts {text, voice?, speed?} → 音频二进制（wav 或 mp3）。 */
    @PostMapping(value = "/tts", produces = {"audio/wav", "audio/mpeg", "application/octet-stream"})
    public ResponseEntity<byte[]> tts(@RequestBody Map<String, Object> body) {
        Object text = body == null ? null : body.get("text");
        if (text == null || String.valueOf(text).isBlank()) {
            throw BizException.param("text 不能为空");
        }
        String voice = body.get("voice") == null ? null : String.valueOf(body.get("voice"));
        Double speed = body.get("speed") == null ? null : Double.valueOf(String.valueOf(body.get("speed")));
        byte[] audio = voiceClient.synthesize(String.valueOf(text).trim(),
                voice == null || voice.isBlank() ? voiceProperties.getDefaultVoice() : voice, speed);
        String ext = VoiceClient.guessExtension(audio);
        MediaType mediaType = "wav".equals(ext)
                ? MediaType.parseMediaType("audio/wav")
                : MediaType.parseMediaType("audio/mpeg");
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header("X-Audio-Ext", ext)
                .body(audio);
    }
}