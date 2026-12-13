-- ============================================================
-- 为 seeker01@aimate.com (user_id=9010) 预置演示数据
-- 内容 1：10 条论坛帖子（已发布 6 / 待审核 2 / 被驳回 2）
-- 内容 2：5 场个人中心「面试记录」（模拟面试场次，3 场已结束 / 2 场进行中）
-- 说明：面试记录 = interview_session 表 = 本平台 AI 模拟面试场次；
--       企业发出的约面邀请在岗位市场「我的投递」中体现，不属于此处记录。
-- 用法：mysql -u root -p < db/seed_seeker01_posts_sessions.sql（幂等：先删后插）
-- 注意：需先执行 db/seed_market_jobs.sql 预置该账号、db/seed_resumes.sql 预置简历
-- ============================================================
USE ai_interview;

SET NAMES utf8mb4;

-- ---------- 0. 清理旧种子（幂等） ----------
DELETE FROM forum_post WHERE user_id = 9010 AND id BETWEEN 90101 AND 90199;
DELETE FROM interview_answer WHERE question_id BETWEEN 9010101 AND 9010299;
DELETE FROM interview_question WHERE session_id BETWEEN 90101 AND 90105;
DELETE FROM interview_session WHERE user_id = 9010 AND id BETWEEN 90101 AND 90105;
DELETE FROM market_system_message WHERE user_id = 9010 AND id BETWEEN 901001 AND 901099;

-- ---------- 1. 论坛帖子（10 条，user_id=9010） ----------
INSERT INTO forum_post
  (id, user_id, company_id, job_title, tag, title, content, province, city, claim_type, status, audit_reason, like_count, comment_count, created_at)
VALUES
  -- 已发布（6 条）
  (90101, 9010, NULL, '后端开发实习生', 'interview',
   '云杉科技后端实习一面：项目深挖为主，算法题占比不高',
   '面完之后记录一下。面试官主要围绕简历上的二手交易平台项目展开，问了订单表怎么设计的、Redis 缓存怎么保证一致性，还让手写了一个简单的 LRU。整体节奏不算快，面试官会给提示，体验不错。等二面通知中。',
   '浙江省', '杭州市', 'firsthand', 'published', NULL, 12, 3, DATE_SUB(NOW(), INTERVAL 20 DAY)),
  (90102, 9010, NULL, '前端开发实习生', 'interview',
   '启明教育前端一面复盘：面到一半追问 Vue 源码，差点翻车',
   '投了启明教育的前端实习，一面电话面从组件通信聊到响应式原理，最后追问 computed 的实现细节，答得不够深。提醒大家：他们家的面试风格偏框架底层，建议提前看源码课。分享给大家避雷。',
   '湖南省', '长沙市', 'firsthand', 'published', NULL, 8, 5, DATE_SUB(NOW(), INTERVAL 12 DAY)),
  (90103, 9010, NULL, NULL, 'avoid',
   '避雷：某培训机构以招聘为名实际是销售岗，面试前先查清楚',
   '在招聘软件上投的所谓运营岗，过去才发现是面向大学生的课程销售，底薪很低全靠提成，试岗三天没工资。提醒各位同学：面试地点在写字楼 LOFT 的分辨一下，明显不对劲直接走人。',
   '广东省', '深圳市', 'heard', 'published', NULL, 25, 9, DATE_SUB(NOW(), INTERVAL 8 DAY)),
  (90104, 9010, NULL, 'Java 后端开发工程师', 'ask',
   '问下大家：校招 Java 后端背八股和刷算法怎么分配时间？',
   '现在是大三下学期，正在准备 2026 届秋招，Java 后端方向。数据结构与算法刷到两百多题，但 JVM、并发这些八股刚过完第一遍。想问问过来人，剩下的时间主要拼算法还是拼八股？评论区求指点。',
   '湖南省', '长沙市', 'heard', 'published', NULL, 4, 2, DATE_SUB(NOW(), INTERVAL 5 DAY)),
  (90105, 9010, NULL, '数据分析师', 'avoid',
   '避雷：这家公司面试通过后薪资与招聘页标注差异很大',
   'HR 面试很顺利也口头给了 offer，但正式邮件里薪资结构里 base 占比不到一半，绩效占大头，和招聘页写的完全对不上。谈薪时空口说薪资透明，结果又是套路。提醒大家收到 offer 一定先看薪资构成再回复。',
   '北京市', '北京市', 'firsthand', 'published', NULL, 19, 4, DATE_SUB(NOW(), INTERVAL 2 DAY)),
  (90106, 9010, NULL, '产品经理助理', 'ask',
   '产品经理岗求建议：运营实习转产品实习可行吗？',
   '目前在做一段运营实习，日常工作偏用户反馈整理和数据分析。想往产品方向转，产品助理岗的简历投了几家都石沉大海，感觉没有产品经历很难过筛。有没有类似经历的同学分享一下怎么破局？',
   '上海市', '上海市', 'heard', 'published', NULL, 6, 1, DATE_SUB(NOW(), INTERVAL 1 DAY)),

  -- 待审核（2 条）
  (90107, 9010, NULL, '算法工程师', 'interview',
   '记录：大模型岗位实习面试被问到 LoRA 细节，太硬核了',
   '刚面完一家算法实习，后半段对 LoRA 的秩、可训练参数占比问得很细，还让比较了全量微调和 LoRA 的效果差异。这题我没答全，回家恶补了一下。等结果，有后续再更新。',
   '北京市', '北京市', 'firsthand', 'pending', NULL, 0, 0, DATE_SUB(NOW(), INTERVAL 10 HOUR)),
  (90108, 9010, NULL, NULL, 'ask',
   '问：三份实习经历面试官一般会重点问哪一段？',
   '简历上写了三段实习，最近一段做后端开发，前两段是测试和运维打杂。不太确定面试时对方会挑哪段深挖，准备起来没有重点。有没有 hr 或者资深面试官帮忙指点下常见套路？',
   '广东省', '广州市', 'heard', 'pending', NULL, 0, 0, DATE_SUB(NOW(), INTERVAL 3 HOUR)),

  -- 被驳回（2 条）
  (90109, 9010, NULL, NULL, 'avoid',
   '吐槽：公司面试直接让写父子树形结构还要求当场上线，很不合理',
   '上周面一家小公司，面试流程很随意，直接扔一个要求当场上线带鉴权的父子树形结构小项目，明显是在白嫖面试者劳动力，讨论后我拒绝了继续面试。这种面试方式大家遇到过吗？',
   '湖北省', '武汉市', 'firsthand', 'rejected',
   '内容包含对特定企业的直接攻击性描述且无法核实，请改为客观陈述或补充可查证的依据后再发布', 0, 0, DATE_SUB(NOW(), INTERVAL 7 DAY)),
  (90110, 9010, NULL, NULL, 'ask',
   '求助：实习协议里违约金条款附件在微信发的，签字时没看到',
   '签实习协议时对方在微信补发了一份违约金附件，我签字前没注意看，现在想提前离职对方拿附件要求赔付。请问这种情况协议效力存疑吗？有没有靠谱的处理建议，谢谢大家。',
   '江苏省', '苏州市', 'heard', 'rejected',
   '涉及法律诉讼内容的讨论更建议咨询专业律师，为避免误导请勿发布此类话题', 1, 0, DATE_SUB(NOW(), INTERVAL 4 DAY));

-- ---------- 2. 面试记录（5 场模拟面试，表 interview_session = AI 模拟面试场次） ----------
INSERT INTO interview_session (id, user_id, resume_id, jd_id, mode, status, total_score, started_at, finished_at)
VALUES
  (90101, 9010, NULL, NULL, 'text',  'finished',  86.50, DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_SUB(NOW(), INTERVAL 30 DAY) + INTERVAL 28 MINUTE),
  (90102, 9010, NULL, NULL, 'voice', 'finished',  91.00, DATE_SUB(NOW(), INTERVAL 14 DAY), DATE_SUB(NOW(), INTERVAL 14 DAY) + INTERVAL 26 MINUTE),
  (90103, 9010, NULL, NULL, 'text',  'finished',  78.25, DATE_SUB(NOW(), INTERVAL 7 DAY),  DATE_SUB(NOW(), INTERVAL 7 DAY)  + INTERVAL 30 MINUTE),
  (90104, 9010, NULL, NULL, 'voice', 'ongoing',   NULL,  DATE_SUB(NOW(), INTERVAL 1 DAY),  NULL),
  (90105, 9010, NULL, NULL, 'text',  'ongoing',   NULL,  DATE_SUB(NOW(), INTERVAL 20 MINUTE), NULL);

-- 已结束场次附加题目与回答，保证「查看详情」可正常展示
INSERT INTO interview_question (id, session_id, seq, dimension, target_gap, content, parent_id, depth, asked_at)
VALUES
  (9010101, 90101, 1, '项目经历', '项目深挖', '请介绍一下你的校园二手交易平台项目，并说明你在其中的职责。', NULL, 0, DATE_SUB(NOW(), INTERVAL 30 DAY)),
  (9010102, 90101, 2, '技术能力', '缓存设计', '项目中你使用 Redis 实现了什么功能？热点数据缓存一致性是如何解决的？', NULL, 0, DATE_SUB(NOW(), INTERVAL 30 DAY) + INTERVAL 8 MINUTE),
  (9010103, 90101, 3, '技术能力', '算法基础', '为缓存设计一个简单的 LRU 淘汰策略，描述你的思路即可。', NULL, 0, DATE_SUB(NOW(), INTERVAL 30 DAY) + INTERVAL 16 MINUTE),
  (9010201, 90102, 1, '项目经历', '项目深挖', '请介绍你的实习经历，量化说明你带来的业务收益。', NULL, 0, DATE_SUB(NOW(), INTERVAL 14 DAY)),
  (9010202, 90102, 2, '技术能力', 'SQL 优化', '你提到将订单列表查询从 900ms 优化到 350ms，具体是怎么做的？', NULL, 0, DATE_SUB(NOW(), INTERVAL 14 DAY) + INTERVAL 7 MINUTE),
  (9010203, 90102, 3, '职业素养', '压力应对', '如果在项目上线前一天发现严重 bug，你会怎么处理？', NULL, 0, DATE_SUB(NOW(), INTERVAL 14 DAY) + INTERVAL 15 MINUTE),
  (9010301, 90103, 1, '项目经历', '项目深挖', '请介绍一个你主导的团队项目，以及你承担的角色。', NULL, 0, DATE_SUB(NOW(), INTERVAL 7 DAY)),
  (9010302, 90103, 2, '技术能力', '原理掌握', '讲讲你对计算机网络中 TCP 三次握手和四次挥手过程的理解。', NULL, 0, DATE_SUB(NOW(), INTERVAL 7 DAY) + INTERVAL 6 MINUTE),
  (9010303, 90103, 3, '技术能力', '八股深浅', 'JVM 垃圾回收中，分代回收与三色标记分别解决了什么问题？', NULL, 0, DATE_SUB(NOW(), INTERVAL 7 DAY) + INTERVAL 14 MINUTE);

INSERT INTO interview_answer (question_id, audio_url, asr_text, duration_ms, score_json, score_std, created_at)
VALUES
  (9010101, NULL, '我的项目是一个校园二手交易平台，我负责后端，主要包括商品、订单、用户三张核心表的设计，以及 REST API 的编写，一共有 18 个接口。', 65000,
   '{"表达":85,"逻辑":88,"项目理解":86,"技术呈现":84,"整体印象":86}', 8.60, DATE_SUB(NOW(), INTERVAL 30 DAY) + INTERVAL 3 MINUTE),
  (9010102, NULL, '我用 Redis 做了商品热度的缓存，通过缓存穿透和击穿的处理来保证一致性，写操作时先更新数据库再删除缓存。', 52000,
   '{"表达":82,"逻辑":80,"项目理解":84,"技术呈现":80,"整体印象":81}', 8.20, DATE_SUB(NOW(), INTERVAL 30 DAY) + INTERVAL 11 MINUTE),
  (9010103, NULL, '我会用哈希表加双向链表实现 LRU，哈希表保证查找是 O(1)，双向链表保证删除和插入是 O(1)，容量满时淘汰链表尾部的节点。', 43000,
   '{"表达":90,"逻辑":93,"项目理解":88,"技术呈现":94,"整体印象":91}', 9.10, DATE_SUB(NOW(), INTERVAL 30 DAY) + INTERVAL 19 MINUTE),
  (9010201, NULL, '我在云杉科技做后端开发实习，主要负责订单中心模块，完成接口开发与联调，同时对 SQL 进行了优化，让查询耗时从九百毫秒降到三百五十毫秒。', 61000,
   '{"表达":92,"逻辑":90,"项目理解":91,"技术呈现":92,"整体印象":91}', 9.10, DATE_SUB(NOW(), INTERVAL 14 DAY) + INTERVAL 3 MINUTE),
  (9010202, NULL, '主要是对慢查询做了解析，发现索引用得不好，走的是全表扫描。我加了联合索引并且重写了查询语句，让它能够利用覆盖索引，最终把耗时降下来了。', 58000,
   '{"表达":94,"逻辑":93,"项目理解":92,"技术呈现":95,"整体印象":94}', 9.40, DATE_SUB(NOW(), INTERVAL 14 DAY) + INTERVAL 10 MINUTE),
  (9010203, NULL, '我会先评估影响范围，能止血的先止血，比如临时回滚或者加熔断，然后拉上相关同学分工排查，同时第一时间同步给产品和技术负责人。', 47000,
   '{"表达":90,"逻辑":88,"项目理解":86,"技术呈现":87,"整体印象":88}', 8.80, DATE_SUB(NOW(), INTERVAL 14 DAY) + INTERVAL 18 MINUTE),
  (9010301, NULL, '我负责校园二手平台的整个后端，从需求梳理到表结构设计，再到接口开发，同时管理 Git 协作和 CI 构建，保证团队的代码能顺利合并上线。', 57000,
   '{"表达":80,"逻辑":82,"项目理解":78,"技术呈现":78,"整体印象":80}', 8.00, DATE_SUB(NOW(), INTERVAL 7 DAY) + INTERVAL 3 MINUTE),
  (9010302, NULL, 'TCP 三次握手解决的是建立连接时双方的收发能力确认，四次挥手用于断开连接，因为存在半关闭状态，所以多了一次。', 44000,
   '{"表达":78,"逻辑":76,"项目理解":75,"技术呈现":74,"整体印象":76}', 7.60, DATE_SUB(NOW(), INTERVAL 7 DAY) + INTERVAL 9 MINUTE),
  (9010303, NULL, '分代回收是把堆分为新生代和老年代，配合不同的回收算法；三色标记是为了解决并发标记阶段的正确性，用白灰黑三色避免对象被错误回收。', 53000,
   '{"表达":72,"逻辑":74,"项目理解":70,"技术呈现":70,"整体印象":72}', 7.20, DATE_SUB(NOW(), INTERVAL 7 DAY) + INTERVAL 17 MINUTE);

-- ---------- 3. 系统消息（2 条，供「我的消息-系统」点击建立官方会话演示） ----------
INSERT INTO market_system_message (id, user_id, content, type, link_type, link_id, is_read, created_at)
VALUES
  (901001, 9010, '欢迎使用 AI 面试助手！你的求职市场、模拟面试与论坛均已开通，点击本条消息可随时与在线客服会话。', 'welcome', 'none', NULL, 0, DATE_SUB(NOW(), INTERVAL 26 DAY)),
  (901002, 9010, '提醒：你的帖子「云杉科技后端实习一面」已通过审核并发布，可前往「我的发布」查看反馈。', 'notice', 'post', 90101, 1, DATE_SUB(NOW(), INTERVAL 19 DAY));

SELECT '=== seed seeker01 posts & sessions done ===' AS info;
SELECT COUNT(*) AS seeker01_post_cnt FROM forum_post WHERE user_id = 9010 AND id BETWEEN 90101 AND 90199;
SELECT COUNT(*) AS seeker01_session_cnt FROM interview_session WHERE user_id = 9010 AND id BETWEEN 90101 AND 90105;
SELECT COUNT(*) AS seeker01_sysmsg_cnt FROM market_system_message WHERE user_id = 9010 AND id BETWEEN 901001 AND 901099;