# -*- coding: utf-8 -*-
"""
语音侧车入口（文档 5.5 节）
独立进程，端口 8001（可用 VOICE_SERVICE_PORT 覆盖）。
端点：
  GET  /health   心跳 + 模型可用性
  POST /asr      录音 -> 转写文本（multipart: file, hotwords, format）
  POST /tts      文本 -> 音频字节（JSON: text, voice, speed）
未配置 DASHSCOPE_API_KEY 时自动降级为 Mock，保证端到端演示链路可运行。
"""

import asyncio
import os

from fastapi import FastAPI, File, Form, HTTPException, UploadFile
from fastapi.responses import Response

from env_loader import load_env

# 先加载项目根目录 .env，再导入读取 DASHSCOPE_API_KEY 的 asr/tts 模块
load_env()

import asr
import tts

app = FastAPI(title="voice-service", version="1.0.0")

ASR_MODEL_REALTIME = os.environ.get("ASR_MODEL_REALTIME", "paraformer-realtime-v2")
TTS_MODEL = os.environ.get("TTS_MODEL", "cosyvoice-v2")


@app.get("/health")
def health():
    return {
        "status": "up",
        "asr_live": asr._is_live(),
        "asr_mock": bool(asr.ASR_MOCK),
        "tts_live": tts._is_live(),
        "asr_model": ASR_MODEL_REALTIME,
        "tts_model": TTS_MODEL,
    }


@app.post("/asr")
async def asr_endpoint(file: UploadFile = File(...),
                       hotwords: str = Form(""),
                       format: str = Form("wav")):
    data = await file.read()
    if not data:
        raise HTTPException(status_code=400, detail="empty audio file")
    fmt = (format or "wav").lower().lstrip(".")
    # ASR 是阻塞调用，放线程池执行，避免冻结事件循环串行化并发请求
    try:
        return await asyncio.to_thread(asr.recognize, data, format_=fmt, hotwords=hotwords)
    except RuntimeError as exc:
        # 真实识别失败：明确返回错误，不伪造转写文本
        raise HTTPException(status_code=502, detail=str(exc)) from exc


@app.post("/tts")
def tts_endpoint(payload: dict):
    """同步 def → FastAPI 自动放入线程池执行，多个分句并发合成，不再串行阻塞。"""
    text = (payload or {}).get("text", "")
    voice = (payload or {}).get("voice") or None
    speed = float((payload or {}).get("speed", 1.0))
    audio = tts.synthesize(text, voice=voice, speed=speed)
    return Response(content=audio, media_type="audio/wav")