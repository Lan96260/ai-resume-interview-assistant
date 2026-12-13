# -*- coding: utf-8 -*-
"""M4 语音链路端到端验收脚本。"""
import json
import time
import urllib.request
import urllib.parse
import uuid

BASE = "http://127.0.0.1:8082"

def request(method, path, token=None, body=None, multipart=None, raw_headers=None, timeout=60):
    headers = {}
    if token:
        headers["Authorization"] = "Bearer " + token
    if body is not None:
        headers["Content-Type"] = "application/json; charset=utf-8"
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    elif multipart is not None:
        boundary = uuid.uuid4().hex
        parts = []
        for k, v in multipart.items():
            if isinstance(v, bytes):
                parts.append(
                    ("--%s\r\nContent-Disposition: form-data; name=\"%s\"; filename=\"f.%s\"\r\n"
                     "Content-Type: application/octet-stream\r\n\r\n" % (boundary, k, "bin")).encode("utf-8") + v + b"\r\n")
            else:
                parts.append(
                    ("--%s\r\nContent-Disposition: form-data; name=\"%s\"\r\n\r\n%s\r\n" % (boundary, k, v)).encode("utf-8"))
        parts.append(("--%s--\r\n" % boundary).encode("utf-8"))
        data = b"".join(parts)
        headers["Content-Type"] = "multipart/form-data; boundary=" + boundary
    full = path if path.startswith("http://") or path.startswith("https://") else BASE + path
    req = urllib.request.Request(full, data=data if body is not None or multipart is not None else None,
                                 headers=headers, method=method)
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            body_resp = resp.read()
            stat = resp.getcode()
            headers_resp = dict(resp.headers)
    except urllib.error.HTTPError as e:
        body_resp = e.read()
        stat = e.code
        headers_resp = dict(e.headers)
    cost_ms = (time.perf_counter() - t0) * 1000
    text = body_resp.decode("utf-8", errors="replace")
    try:
        js = json.loads(text)
    except Exception:
        js = text
    return stat, js, cost_ms, headers_resp

def main():
    token = json.load(open(r"D:\lanProfile\ideaproject\AI_Interview\token.json", encoding="utf-8"))["data"]["token"]

    # 1. 简历校正文本（修复 PDF 中文字体解析乱码）
    raw_text = ("张三\nJava 高级开发工程师\n\n【工作经历】\n"
                "2021.06-2024.08  某电商公司  订单模块负责人\n"
                "负责订单模块设计与开发，核心使用 Java、Spring Boot、MySQL。\n"
                "主导秒杀订单防重与库存扣减改造，引入 Redis 分布式锁，把接口耗时从 800ms 降到 250ms。\n"
                "搭建订单检索体系，通过联合索引与 SQL 重写优化慢查询，查询耗时降低 70%。\n\n"
                "【项目经历】\n2023.03-2023.11  订单中台重构项目\n"
                "基于 Spring Cloud Alibaba 微服务架构，拆分订单、库存、支付服务。\n"
                "处理数据一致性问题，使用本地消息表 + RocketMQ 保证最终一致性。\n"
                "使用 Elasticsearch 实现订单多维度检索，QPS 提升 3 倍。\n\n"
                "【技能】\nJava Spring Boot MySQL Redis RabbitMQ Spring Cloud JVM 多线程 分布式 Elasticsearch")
    st, r1, ms1, _ = request("PUT", "/api/resumes/3/text", token, body={"rawText": raw_text}, timeout=30)
    print("1. 简历校正:", st, r1.get("code"), "ms=%.0f" % ms1)
    assert r1.get("code") == 0

    # 2. 新建 JD（编码已正常）
    jd = {
        "title": "Java 高级开发工程师",
        "company": "云启科技",
        "content": ("岗位职责：\n"
                    "1. 负责核心订单系统架构设计与性能优化，保障大促高并发场景稳定性；\n"
                    "2. 主导微服务拆分、分布式事务、消息队列落地；\n"
                    "3. 建设海量订单多维度检索能力，持续优化检索性能。\n"
                    "任职要求：\n"
                    "1. 5 年以上 Java 开发经验，精通 Spring Boot、Spring Cloud 生态；\n"
                    "2. 深入理解 MySQL 索引原理与 Redis 缓存，有大流量高并发实战经验；\n"
                    "3. 熟悉 RocketMQ / RabbitMQ 与分布式锁，有秒杀、交易类系统经验优先；\n"
                    "4. 熟悉 Elasticsearch 优先。\n"
                    "期望具备但可培养：熟悉 Kubernetes 容器编排、Go 语言、Flink 实时计算；\n"
                    "有库存管理经验、在线支付渠道对接经验、订单对账与数据治理经验为加分项。"),
    }
    if True:
        # 创建 JD 并匹配，若缺口为空则更换 JD 内容关键词重试，保证面试可继续
        jd_id = None
        for attempt in range(2):
            st, r2, ms2, _ = request("POST", "/api/jd", token, body=jd, timeout=30)
            jd_id = r2["data"]["id"]
            print("2. 新建 JD:", st, r2.get("code"), "id=%s" % jd_id, "title=%s" % r2["data"]["title"])
            assert r2.get("code") == 0
            st, r3, ms3, _ = request("POST", "/api/match", token, body={"resumeId": 3, "jdId": jd_id}, timeout=90)
            match = r3.get("data") or {}
            print("3. 能力匹配:", st, r3.get("code"), "ms=%.0f" % ms3, "covered=%s gap=%s" % (
                len(match.get("covered") or []), len(match.get("gaps") or [])))
            assert r3.get("code") == 0
            if (match.get("gaps") or []):
                break
            jd["content"] = "严格要求：熟悉 Kubernetes 容器编排、Go 语言、Flink 实时计算、数据治理，缺一不可。\n" \
                            "核心要求：精通 Java、Spring Boot、Spring Cloud、MySQL、Redis、RocketMQ、幂等设计与分布式事务、Elasticsearch。"
        gaps_list = match.get("gaps") or []
        print("   缺口: %s" % [g.get("name") for g in gaps_list][:5])
        assert gaps_list, "无法产生能力缺口，无法继续面试"

    # 4. 开始语音面试（热词注入 + 首题 TTS）
    st, r4, ms4, _ = request("POST", "/api/interviews", token,
                             body={"resumeId": 3, "jdId": jd_id, "mode": "voice"}, timeout=120)
    sid = r4["data"]["sessionId"]
    first = r4["data"]["firstQuestion"]
    print("4. start(voice):", st, r4.get("code"), "sid=%s" % sid, "ms=%.0f" % ms4)
    print("   首题: %s" % first.get("content", "")[:60])
    print("   题目音频: %s" % first.get("audioUrl"))
    assert r4.get("code") == 0 and first.get("audioUrl")

    # 5. 取题目音频并测首字节延迟（A6：说话前先听到题目）
    qurl = first["audioUrl"]
    if qurl.startswith("/"):
        qurl = BASE + qurl
    st, audio_js, ms_audio, hdr = request("GET", qurl, token=None, timeout=30)
    got_audio = isinstance(audio_js, str) and len(audio_js) > 1000
    print("5. 题目音频 GET:", st, "size=%d" % len(audio_js), "firstbyte_ms=%.0f" % ms_audio)
    assert got_audio

    # 6. 语音作答（模拟录音 → 侧车 ASR 转写，热词注入校验）
    mock_wav = b"\x00" * 32000 + b"RIFF" + b"WAVEfmt "
    st, r6, ms6, hdr6 = request("POST", "/api/interviews/%s/answer?/audio" % sid, token,
                                multipart={"audio": mock_wav}) if False else (None, None, None, None)
    # 正确处理 path query
    st, r6, ms6, hdr6 = request("POST", "/api/interviews/%d/answer" % sid, token,
                                multipart={"audio": mock_wav})
    asr_text = (r6.get("data") or {}).get("asrText", "")
    print("6. voice answer:", st, r6.get("code"), "ms=%.0f" % ms6,
          "confidence=%s" % ((r6.get("data") or {}).get("confidence")))
    print("   ASR 文本: %s" % asr_text[:80])
    assert st == 200 and r6.get("code") == 0 and asr_text
    print("   热词注入检查: Java=%s Spring=%s MySQL=%s" % (
        "Java" in asr_text, "Spring" in asr_text, "MySQL" in asr_text))

    # 7. 延迟埋点统计（P50/P95）
    st, r7, ms7, _ = request("GET", "/api/voice/stats", token, timeout=30)
    print("7. voice/stats:", st, json.dumps(r7.get("data"), ensure_ascii=False))
    assert st == 200

    print("\nM4 E2E 验收通过")

if __name__ == "__main__":
    main()