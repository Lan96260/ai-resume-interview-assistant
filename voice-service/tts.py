# -*- coding: utf-8 -*-
"""
TTS 封装（文档 1.2 / 5.5 节）
- 真实链路：dashscope 2.x `dashscope.audio.tts_v2.SpeechSynthesizer`（cosyvoice-v3.5-flash）
- Mock 降级：未配置 DASHSCOPE_API_KEY 或调用失败时返回可播放的提示音 WAV
"""

import io
import math
import os
import struct
import time
import wave

DASHSCOPE_API_KEY = os.environ.get("DASHSCOPE_API_KEY", "").strip()
TTS_MODEL = os.environ.get("TTS_MODEL", "cosyvoice-v2")
TTS_VOICE = os.environ.get("TTS_VOICE", "longxiaochun_v2")
# 网络到 dashscope 的握手机较慢（实测可达 10s+），
# 而 dashscope SDK 内部对 websocket 建连超时硬编码为 5s。
# 因此对"建连失败"做有限重试，直到真正稳定产出音频为止。
TTS_MAX_ATTEMPTS = int(os.environ.get("TTS_MAX_ATTEMPTS", "4"))
TTS_RETRY_GAP = float(os.environ.get("TTS_RETRY_GAP", "0.8"))

try:
    from dashscope.audio.tts_v2 import SpeechSynthesizer
    SPEECH_SYNTHESIZER_AVAILABLE = True
except Exception:
    SPEECH_SYNTHESIZER_AVAILABLE = False


def _is_live() -> bool:
    return bool(DASHSCOPE_API_KEY) and SPEECH_SYNTHESIZER_AVAILABLE


def synthesize(text: str, voice: str = None, speed: float = 1.0) -> bytes:
    """合成一段文本为音频字节（真实返回 mp3；Mock 返回 wav 提示音）。"""
    text = (text or "").strip()
    if not text:
        text = "（无内容）"
    voice = voice or TTS_VOICE

    if not _is_live():
        time.sleep(0.06)  # 模拟合成耗时
        return _mock_wav(text)

    last_exc = None
    for attempt in range(1, TTS_MAX_ATTEMPTS + 1):
        try:
            syn = SpeechSynthesizer(model=TTS_MODEL, voice=voice, speech_rate=float(speed))
            audio = syn.call(text)  # 非流式：返回完整音频 bytes
            if audio is None or len(audio) == 0:
                raise RuntimeError("tts empty audio")
            return bytes(audio)
        except Exception as exc:
            last_exc = exc
            if attempt < TTS_MAX_ATTEMPTS:
                gap = TTS_RETRY_GAP if _looks_like_connect(exc) else TTS_RETRY_GAP * 2
                print(f"[tts] attempt {attempt}/{TTS_MAX_ATTEMPTS} failed, retry in {gap}s: {exc}")
                time.sleep(gap)
    print(f"[tts] synthesize failed after {TTS_MAX_ATTEMPTS} attempts, fallback to mock: {last_exc}")
    return _mock_wav(text)


def _looks_like_connect(exc: Exception) -> bool:
    """SDK 的入口函数会把远端错误包装成 RequestFailure；连接层错误则是自带字符串。"""
    text = str(exc)
    return "websocket connection" in text or "connection" in text or "TimeoutError" in type(exc).__name__


def _mock_wav(text: str) -> bytes:
    """生成 2 秒 44100Hz 16bit 单声道提示音 WAV，保证前端能播放。"""
    duration = 2.0
    rate = 44100
    n = int(rate * duration)
    buf = io.BytesIO()
    w = wave.open(buf, "wb")
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(rate)
    frames = bytearray()
    # 名称节奏：以文字长度决定次数，模拟"说话时长"
    beeps = max(2, min(6, len(text) // 6))
    for i in range(n):
        t = i / rate
        seg = int(t * beeps / duration) % beeps
        freq = 440 + seg * 55
        val = int(8000 * math.sin(2 * math.pi * freq * t) * (0.4 + 0.6 * math.sin(2 * math.pi * 3 * t)))
        frames += struct.pack("<h", val)
    w.writeframes(bytes(frames))
    w.close()
    return buf.getvalue()