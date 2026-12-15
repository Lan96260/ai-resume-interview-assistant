# 兼程 AI · 简历面试助手（AI_Interview）

> 一站式求职平台：AI 简历优化 · 岗位 JD 匹配 · 语音模拟面试 · AI 评分反馈 · 求职论坛 · 岗位市场 · 企业直招。
> 本项目是课程设计/毕业设计产物，含完整可运行的演示链路与 Mock 降级能力（断网亦可演示）。

---

## 一、项目简介

「兼程 AI」面向在校生与求职者，提供**从简历到 offer 的全流程 AI 陪伴**：

- **简历端**：PDF/Word 上传 → 5 秒内解析文本 → LLM 事件抽取（STAR 结构化）→ 逐事件 AI 改写建议（证据链校验防幻觉）。
- **匹配端**：录入岗位 JD → 简历 × JD 能力差距分析（综合分 / 已覆盖 / 待补短板）→ 联动公司讨论区热帖。
- **面试端**：基于简历缺口动态出题（追问最多 2 层）→ 语音（ASR 转写）/ 文字作答 → OQA 五维评分（3 次取中位数）→ 总报告 + 改进建议。
- **市场端**：岗位市场（求职者浏览/投递/收藏）与企业直招（岗位发布/候选人与人才市场/私信联络），管理员全平台审核与看板。
- **社区端**：公司讨论区（避雷/面经/提问）、收藏、评论、举报 + AI 双通道内容安全（敏感词 + 大模型审核）。

对外零配置：**用户在前端无需配置任何 API Key**，大模型密钥仅由后端环境变量持有。

---

## 二、技术栈

| 层 | 技术 | 说明 |
| --- | --- | --- |
| 后端 | Java 17 · Spring Boot 4.2.0 | WebMVC + Validation + Data Redis；未启用 Security 全量，仅用 `spring-security-crypto` 做 BCrypt |
| 持久层 | MyBatis-Plus 3.5.18 + MySQL 8.0 | 36 张表（21 基础 + 15 市场，utf8mb4），JSqlParser 分页 |
| 缓存/限流 | Redis 7 | 讨论区限流、登录态辅助；不可用时自动降级放行 |
| 认证 | JWT（jjwt 0.12.6） | `Authorization: Bearer <token>`，72h 有效期（可配） |
| 大模型 | DeepSeek（chat/reasoner） | 统一网关 `LlmClient`：全局并发 20、单用户 2、3 次指数退避重试、全链路 `ai_call_log` 埋点 = AI 成本看板 |
| 语音 | FastAPI 侧车（阿里云百炼 ASR/TTS） | 端口 8001；应用启动自动拉起；无 Key 自动 Mock 降级 |
| 前端 | 原生单文件 HTML + Vue3（局部组件） | 三页面：`login.html`（登录/注册）、`forum.html`（主应用 SPA）、`room.html`（语音面试间） |
| 文档 | OpenAPI `springdoc` 3.2.1 | `/swagger-ui.html`、`/v3/api-docs` |

---

## 三、功能模块

| 编号 | 模块 | 角色 | 说明 |
| --- | --- | --- | --- |
| M1 | 账号与权限 | 全部 | 注册/登录、JWT、三角色（求职者/企业/管理员）+ 游客、预置管理员 |
| M2 | 简历管理 | 求职者 | 上传解析（≤10MB）、文本校正、STAR 事件抽取、删除 |
| M3 | AI 简历优化 | 求职者 | 逐事件改写建议（原文→建议+理由）、证据链校验、词级 Diff 高亮、接受/拒绝/编辑 |
| M4 | JD 匹配分析 | 求职者 | JD 管理、能力缺口、综合匹配分、联动讨论区 |
| M5 | 模拟面试 | 求职者 | 缺口驱动出题、语音/文字作答、追问（最多 2 层）、多 JD 汇总后开面 |
| M6 | AI 评分反馈 | 求职者 | OQA 五维评分（3 次中位数）、总报告、回看历史 |
| M7 | 岗位市场 | 求职者/企业 | 岗位浏览/搜索/筛选/收藏/投递/撤回、分类统计、企业主页 |
| M8 | 求职论坛 | 全部 | 发帖（避雷/面经/提问）、搜索（含摘要）、评论、收藏、举报 |
| M9 | 企业招聘端 | 企业 | 岗位管理（审核流）、候选人管理、人才市场、企业工作台 |
| M10 | 私信沟通 | 全部 | 会话/消息/已读/未读、官方（管理员）会话、欢迎广播 |
| M11 | 管理员后台 | 管理员 | 用户、岗位审核、论坛审核、举报处理、数据/性能/AI 成本看板 |
| M12 | AI 客服 | 全部 | SSE 流式客服（游客可用，首次自动问候，无 Key 走 LLM Mock） |
| M13 | 内容安全 | 全站 | 本地敏感词 + AI moderation 双通道、Redis 限流降级 |
| M14 | 加分项 | —— | AI 生成商品/岗位描述、智能推荐、收藏/关注、AI 面试评价（详见《需求规格说明书》2.3） |

---

## 四、快速开始

### 4.1 前置环境

| 依赖 | 版本 | 用途 |
| --- | --- | --- |
| JDK | 17（toolchain 指定） | 运行后端 |
| MySQL | 8.0+ | 业务库 `ai_interview` |
| Redis | 7.x | 限流与降级（未装可暂用 `--skip`，但建议安装） |
| Python | 3.9+（可选） | 语音侧车（无 Key 时自动 Mock，仍可演示） |
| Gradle | 9.9.3（wrapper 自动下载） | 构建 |

### 4.2 初始化数据库

按顺序执行以下 SQL（均幂等，可重复执行）：

```bash
mysql -u root -p < db/schema.sql
mysql -u root -p < db/market_schema.sql
```

可选演示数据（建议全量加载以体验完整功能）：

```bash
mysql -u root -p < db/seed_demo.sql                 # 100 条论坛帖子 + 评论 + 30 家公司
mysql -u root -p < db/seed_market_jobs.sql          # 5 家企业 + 2 求职者 + 100 条岗位（必先于 resume/seeker 种子）
mysql -u root -p < db/seed_resumes.sql              # seeker01 的 3 份简历
mysql -u root -p < db/seed_seeker01_posts_sessions.sql  # seeker01 的 10 帖 + 5 场面试记录
```

> `seed_market_jobs.sql` 为前置：它创建 `seeker01@aimate.com`（user_id=9010）等演示账号，其余种子依赖该账号。

### 4.3 配置环境变量

最简部署只需设置两个必填变量，其余走默认值：

```powershell
# Windows PowerShell 示例
$env:JWT_SECRET="你的一段长度不少于32位的随机字符串"
$env:DEEPSEEK_API_KEY="sk-...."          # 联想接入 AI；不填时 LLM_MOCK=true 自动 Mock
```

常用可选变量：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `MYSQL_HOST / PORT / DB / USER / PASSWORD` | localhost / 3306 / ai_interview / root / 123456 | 数据库连接 |
| `REDIS_HOST / PORT` | localhost / 6379 | Redis |
| `JWT_EXPIRE_HOURS` | 72 | token 有效小时 |
| `ADMIN_EMAIL / PASSWORD / NICKNAME` | admin@aimate.com / Admin@2025 / 系统管理员 | 预置管理员（首启自动创建） |
| `DEEPSEEK_API_KEY / BASE_URL / MODEL_CHAT / MODEL_REASON` | — / https://api.deepseek.com / deepseek-chat / deepseek-reasoner | 大模型网关 |
| `LLM_MOCK` | false | true 时全部 AI 返回固定 JSON（断网演示） |
| `DASHSCOPE_API_KEY` | — | 语音侧车 ASR/TTS（百炼）；不填则 Mock |
| `VOICE_SERVICE_URL / VOICE_AUTO_START / TTS_VOICE` | http://127.0.0.1:8001 / true / longxiaochun_v2 | 语音侧车 |
| `UPLOAD_DIR` | ./uploads | 简历/头像/音频/附件静态目录 |

> **安全提示**：`JWT_SECRET` 未设置时应用启动即报错（fail-fast）；生产须用 ≥32 位随机串。所有密钥仅从环境变量读取，禁止写入 `application.yml`。

### 4.4 启动

方式一：命令行启动后端

```powershell
./gradlew.bat bootRun
```

方式二：IDE 直接运行主类 `com.example.ai_interview.AiInterviewApplication`（端口 `8081`）。

语音侧车：`VOICE_AUTO_START=true`（默认）时后端启动会检查 `8001` 端口并自动拉起 `start-voice-service.bat`（找不到 `voice-service/main.py` 或未装 uvicorn 时静默跳过，不会影响主应用）。

### 4.5 访问入口

| 地址 | 说明 |
| --- | --- |
| http://localhost:8081/ | 自动重定向到 `login.html`（登录 / 注册） |
| http://localhost:8081/login.html | 登录 / 注册 |
| http://localhost:8081/room.html | 语音模拟面试间 |
| http://localhost:8081/swagger-ui.html | OpenAPI 接口文档 |
| http://localhost:8081/actuator/health | 健康检查 |

### 4.6 演示账号（预置种子）

| 角色 | 账号 | 密码 |
| --- | --- | --- |
| 管理员 | admin@aimate.com | Admin@2025 |
| 求职者 | seeker01@aimate.com | Demo@2025 |
| 企业 HR | hr01@aimate.com ~ hr05@aimate.com | Demo@2025 |

---

## 五、项目结构

```
AI_Interview/
├── src/main/java/com/example/ai_interview/
│   ├── admin/            # 访问量统计、性能看板、管理接口
│   ├── ai/               # LlmClient 统一网关、客服、语音客户端、成本统计
│   ├── auth/             # 注册登录、JWT、三角色守卫、预置管理员
│   ├── common/           # 统一返回 Result、错误码、全局异常、拦截器
│   ├── config/           # WebConfig、DeepSeek/语音配置、侧车自动拉起
│   ├── forum/            # 公司讨论区、城市目录、公司联想/聚合
│   ├── interview/        # 模拟面试：出题/作答/评分/追问/报告
│   ├── jd/               # JD 管理、能力匹配
│   ├── market/           # 岗位市场、企业端、聊天、消息、市场管理
│   ├── matchhistory/     # 匹配历史
│   ├── resume/           # 简历解析、事件抽取、优化建议、证据校验
│   └── infra/            # 冒烟接口
├── src/main/resources/
│   ├── static/           # forum.html / login.html / room.html / cities.json
│   ├── prompts/          # 9 个 LLM Prompt 模板（v1 版本）
│   └── application.yml
├── db/                   # schema + 市场 schema + 4 个演示种子
├── voice-service/        # FastAPI 语音侧车（ASR/TTS + Mock）
├── start-voice-service.bat
├── build.gradle / gradlew.bat
└── 需求规格说明书.md / 系统设计文档.md / 数据库设计文档.md / 接口设计文档.md
```

---

## 六、文档索引

| 文档 | 内容 |
| --- | --- |
| [需求规格说明书.md](./需求规格说明书.md) | 项目概述、13+1 模块功能明细、非功能需求、核心流程、验收标准 |
| [系统设计文档.md](./系统设计文档.md) | 分层架构、技术选型、模块划分、核心功能设计与关键决策 |
| [数据库设计文档.md](./数据库设计文档.md) | 库概述、ER 图、36 张表数据字典、索引约束、初始化数据 |
| [接口设计文档.md](./接口设计文档.md) | 接口规范、错误码、130+ 接口清单与核心接口详情 |
| [部署文档.md](./部署文档.md) | 环境依赖、初始化、配置、构建、部署与常见问题 |
| [PRODUCT.md](./PRODUCT.md) | 产品定位、目标用户、功能全景与差异化特色 |
| [HELP.md](./HELP.md) | 按角色操作指南与常见问题 FAQ |

---

## 七、验收钩子（冒烟接口）

- `GET /api/smoke/ping` 空启动存活验证
- `GET /api/smoke/redis` Redis 连通验证（降级不影响业务）
- `GET /api/smoke/sse` SseEmitter 可用性验证
- `GET /api/smoke/llm` DeepSeek 实调验证（`LLM_MOCK=false` 且配置 Key 时）

> 学校/课程验收、答辩演示建议常开 `LLM_MOCK=true` + 无 Key 启动，断网也可完整演示全链路。语音场景无 `DASHSCOPE_API_KEY` 时 ASR/TTS 自动返回 Mock 文本/提示音。