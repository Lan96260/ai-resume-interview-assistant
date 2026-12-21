# -*- coding: utf-8 -*-
"""
ASR 封装（文档 1.2 / 5.5 节）
- 真实链路：dashscope 2.x `dashscope.audio.asr.Recognition`（paraformer-realtime-v2，流式转写）
- 热词注入：`AsrPhraseManager.create_phrases` 创建热词表，通过 phrase_id 传给 Recognition
- Mock 模式：仅在未配置 DASHSCOPE_API_KEY 或显式设置 ASR_MOCK=true 时返回演示文本；
  已配置真实 Key 时，识别失败直接抛错、识别为空返回空文本，绝不伪造转写内容。
"""

import os
import time

DASHSCOPE_API_KEY = os.environ.get("DASHSCOPE_API_KEY", "").strip()
ASR_MODEL_REALTIME = os.environ.get("ASR_MODEL_REALTIME", "paraformer-realtime-v2")
ASR_MOCK = os.environ.get("ASR_MOCK", "").strip().lower() in ("1", "true", "yes")

_phrase_id_cache = {"id": None, "key": None}


def _is_live() -> bool:
    return bool(DASHSCOPE_API_KEY) and not ASR_MOCK


class _NoopCallback:
    """Recognition __init__ 需要 callback，同步 call 模式下结果从返回值解析。"""

    def on_open(self):
        pass

    def on_complete(self):
        pass

    def on_event(self, message):
        pass

    def on_error(self, message):
        pass

    def on_close(self):
        pass


def _create_phrase_id(hotwords):
    """创建 ASR 热词表，返回 phrase_id；失败返回 None（不阻塞识别）。"""
    if not hotwords:
        return None
    phrase_key = ",".join(hotwords)
    if _phrase_id_cache["key"] == phrase_key:
        return _phrase_id_cache["id"]
    try:
        from dashscope.audio.asr import AsrPhraseManager

        phrases = {w: 100 for w in hotwords}  # 权重 100：整词优先
        resp = AsrPhraseManager.create_phrases(model=ASR_MODEL_REALTIME, phrases=phrases)
        phrase_id = _extract_phrase_id(resp)
        _phrase_id_cache.update({"id": phrase_id, "key": phrase_key})
        return phrase_id
    except Exception as exc:  # 热词表创建失败降级为无热词
        print(f"[asr] phrase create failed, fallback without phrase: {exc}")
        return None


def _extract_phrase_id(resp):
    try:
        if resp is None or getattr(resp, "status_code", -1) != 200:
            return None
        output = getattr(resp, "output", None) or {}
        data = output.get("data", output) if isinstance(output, dict) else {}
        return (data or {}).get("phrase_id") or (data or {}).get("id")
    except Exception:
        return None


def _mock_text(hotwords):
    """Mock 转写文本：演示链路用，拼接热词技术栈体现注入效果。"""
    stack = ", ".join(hotwords[:6]) if hotwords else "Java、Spring Boot 和 MySQL"
    return (
        f"我在上家公司主要负责订单模块的开发，核心用的是{stack}。"
        "当时遇到一个慢查询问题，通过加联合索引，把接口耗时从八百毫秒降到了二百多毫秒，"
        "主要的优化点就是索引设计和 SQL 重写。"
    )


def recognize(audio_bytes: bytes, format_: str = "wav", hotwords: str = "") -> dict:
    """识别一段录音，返回 {text, confidence, durationMs}。"""
    hotwords_list = [w.strip() for w in (hotwords or "").split(",") if w.strip()]
    duration_ms = int(len(audio_bytes) * 1000 / 32000) if audio_bytes else 0

    if not _is_live():
        time.sleep(0.08)  # 模拟识别耗时，便于前端观察状态流转
        return {"text": _mock_text(hotwords_list), "confidence": 0.95, "durationMs": duration_ms}

    # 真实链路：任何失败都必须显式上抛（绝不返回伪造文本），由后端/前端提示用户重答
    try:
        import tempfile
        from dashscope.audio.asr import Recognition

        _, tmp = tempfile.mkstemp(suffix="." + (format_ or "wav"))
        with open(tmp, "wb") as f:
            f.write(audio_bytes)
        try:
            phrase_id = _create_phrase_id(hotwords_list)
            rec = Recognition(model=ASR_MODEL_REALTIME, format=format_ or "wav",
                              sample_rate=16000, callback=_NoopCallback())
            result = rec.call(tmp, phrase_id=phrase_id, disfluency_removal_enabled=True)
            if result is None or getattr(result, "status_code", -1) != 200:
                raise RuntimeError(getattr(result, "message", "asr failed"))
            text = _extract_text(result.get_sentence())
            # 静音/未说话时真实 ASR 会返回 200 且无文本：原样返回空文本，后端会提示"未识别到有效语音内容"
            return {"text": text, "confidence": 0.93 if text else 0.0, "durationMs": duration_ms}
        finally:
            try:
                os.unlink(tmp)
            except OSError:
                pass
    except Exception as exc:
        print(f"[asr] recognize failed: {exc}")
        raise RuntimeError(f"ASR 识别失败: {exc}") from exc


def _extract_text(sentence):
    """从 sentence 结果中提取文本。可能是 dict 或 list[dict]。"""
    if sentence is None:
        return ""
    parts = []
    items = sentence if isinstance(sentence, list) else [sentence]
    for item in items:
        if isinstance(item, dict) and item.get("text"):
            parts.append(item["text"])
    return "".join(parts).strip()