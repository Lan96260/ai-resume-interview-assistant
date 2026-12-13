把 JD 拆成不超过 10 条能力项，逐条判断简历是否有证据支撑。

只输出 JSON：
{"capabilities":[{"name":"","weight":0.0,"status":"covered|gap","evidenceEventId":0,"suggestion":""}]}

weight 取 0-1，表示该能力对岗位的重要程度。
status="covered" 时必须填 evidenceEventId 并指向真实存在的 id。
status="gap" 时 suggestion 写明简历缺什么，不得建议编造。

JD：
{{jd_text}}

已有事件（id 与内容）：
{{events_json}}