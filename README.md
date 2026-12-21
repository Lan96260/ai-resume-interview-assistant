# 兼程 AI · 简历面试助手（AI_Interview）

面向在校生与求职者的一站式 AI 求职平台，覆盖简历解析与优化、岗位 JD 匹配、语音模拟面试与评分、岗位市场、企业直招与求职论坛全流程。

## 技术栈

- 后端：SpringBoot + MyBatis-Plus + MySQL
- 前端：Vue3 + Element Plus + Pinia + Vite

## 目录结构

```
src/main/java/com/example/ai_interview/  # 后端源码（auth/resume/jd/interview/market/forum/ai/admin 等）
src/main/resources/                      # application.yml、static 页面、prompts 提示词模板
src/test/java/                           # JUnit 5 单元测试
db/                                      # schema.sql、market_schema.sql 与 seed_*.sql 演示数据
frontend/                                # Vue3 + Element Plus + Pinia + Vite 前端工程
voice-service/                           # FastAPI 语音侧车（ASR/TTS + Mock）
uploads/                                 # 简历、头像、音频、聊天附件
verify/                                  # 接口请求/响应验收样本
*.md                                     # 需求、系统设计、数据库设计、接口设计、部署文档
```

## 文档清单

| 文档 | 说明 | 版本 |
| --- | --- | --- |
| [需求规格说明书.md](需求规格说明书.md) | 功能/非功能需求、验收标准、各迭代落地改进项 | v1.2 |
| [系统设计文档.md](系统设计文档.md) | 架构、技术选型、模块划分、核心流程与关键决策 | v1.2 |
| [接口设计文档.md](接口设计文档.md) | 接口规范、错误码、接口清单与详情（含 v1.2 新增接口） | v1.2 |
| [数据库设计文档.md](数据库设计文档.md) | 36 张表数据字典、索引与约束、数据口径说明 | v1.2 |
| [部署文档.md](部署文档.md) | 环境要求、数据库初始化、配置、构建与验收清单 | v1.2 |
| [PRODUCT.md](PRODUCT.md) / [HELP.md](HELP.md) | 产品说明与用户帮助手册 | v1.2 |
| [frontend/README.md](frontend/README.md) | Vue 前端工程开发、构建与主题约定 | — |

## 本地运行步骤

1. 初始化数据库（依次执行 db/schema.sql、db/market_schema.sql，可选加载 db/seed_*.sql 演示数据）
2. 配置环境变量：复制 `.env.example` 为项目根目录 `.env`（已 gitignore）并填写真实值；必填 JWT_SECRET，接入真实 AI 需 DEEPSEEK_API_KEY（以上两项均可直接用环境变量覆盖），断网演示设 LLM_MOCK=true
3. 启动后端（./gradlew.bat bootRun，默认端口 8081，自动托管 Vue 单页应用 index.html，路由为 hash 模式 #/login、#/forum、#/rooms/:token）
4. 前端开发（可选：cd frontend && npm install && npm run dev，访问 http://localhost:5173；npm run build 会输出到 src/main/resources/static）

## 配置说明

数据库：MySQL 8.0，库名 ai_interview，默认账号 root、端口 3306（本地演示默认口令 123456），可通过 MYSQL_HOST / MYSQL_PORT / MYSQL_DB / MYSQL_USER / MYSQL_PASSWORD 覆盖。

Redis：7.x，默认 localhost:6379，用于讨论区限流与登录态辅助；未启动时相关功能自动降级。

认证：JWT_SECRET 为必填环境变量（不少于 32 位随机串，未设置时启动失败），JWT_EXPIRE_HOURS 默认 72 小时；预置管理员 admin@aimate.com / Admin@2025，可用 ADMIN_* 环境变量覆盖。

AI 与语音：DEEPSEEK_API_KEY 仅从环境变量读取，LLM_MOCK=true 时返回固定 JSON 供断网演示；DASHSCOPE_API_KEY 缺失时语音侧车 ASR/TTS 自动 Mock；语音侧车默认 http://127.0.0.1:8001，VOICE_AUTO_START 默认 true。

服务与上传：后端端口 8081，同时托管前端单页应用（index.html）与 /swagger-ui.html；UPLOAD_DIR 默认 ./uploads，单文件上限 10MB。