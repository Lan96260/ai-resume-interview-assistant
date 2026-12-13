# -*- coding: utf-8 -*-
import json, urllib.request, sys

TOKEN = "eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiI1IiwiaWF0IjoxNzk2OTUxMzAxLCJleHAiOjE3OTcyMTA1MDF9.8Ruy1BdCozGFvvGVQ2MEnVAU3rj52gI6PFtGlyeMfxmDXrXx8M5nZGUTS8VPuJscwZJuIWZ8jaIiN-f_29Rwyg"
BASE = "http://localhost:8082"

def req(path, body=None, token=None, raw=False):
    headers = {"Authorization": "Bearer " + token} if token else {}
    data = None
    if body is not None:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json"
    r = urllib.request.urlopen(urllib.request.Request(BASE + path, data=data, headers=headers))
    return r

# 1) 测试分句 TTS 代理：中文单句
r = req("/api/voice/tts", {"text": "请介绍一下你在分布式架构方面的经验。", "speed": 1}, TOKEN)
b = r.read()
print("tts status:", r.status, "content-type:", r.headers.get("Content-Type"), "ext:", r.headers.get("X-Audio-Ext"), "bytes:", len(b))
print("tts head:", b[:8].hex())

# 2) 测试英文热词句子
r2 = req("/api/voice/tts", {"text": "Java Spring Boot 使用经验。", "speed": 1}, TOKEN)
b2 = r2.read()
print("tts2 bytes:", len(b2), "head:", b2[:8].hex())

# 3) 静态资源页面可访问
try:
    r3 = urllib.request.urlopen(BASE + "/room.html")
    html = r3.read().decode("utf-8")
    print("room.html status:", r3.status, "len:", len(html), "has splitSentences:", "splitSentences" in html,
          "has bargeIn:", "bargeIn" in html, "has AudioQueue:", "AudioQueue" in html)
except Exception as e:
    print("room.html error:", e)

# 4) 延迟统计
try:
    r4 = req("/api/voice/stats", None, TOKEN)
    print("stats:", r4.read().decode("utf-8"))
except Exception as e:
    print("stats error:", e)