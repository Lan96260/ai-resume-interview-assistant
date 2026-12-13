-- ============================================================
-- AI 简历面试助手 · 演示数据种子（100 条论坛帖子 + 评论）
-- 用法：mysql -u root -p < db/seed_demo.sql（重复执行幂等：先清空再插入）
-- ============================================================
USE ai_interview;

SET NAMES utf8mb4;

-- ---------- 公司（30 家，覆盖主要求职城市） ----------
TRUNCATE TABLE company;
INSERT INTO company (name, normalized_name, industry, province, city) VALUES
('杭州阿里巴巴网络科技有限公司', '杭州阿里巴巴网络科技有限公司', '互联网', '浙江省', '杭州市'),
('网易（杭州）网络有限公司', '网易（杭州）网络有限公司', '互联网', '浙江省', '杭州市'),
('海康威视数字技术股份有限公司', '海康威视数字技术股份有限公司', '安防', '浙江省', '杭州市'),
('蚂蚁科技集团股份有限公司', '蚂蚁科技集团股份有限公司', '互联网金融', '浙江省', '杭州市'),
('恒生电子股份有限公司', '恒生电子股份有限公司', '金融科技', '浙江省', '杭州市'),
('华为技术有限公司', '华为技术有限公司', '通信', '广东省', '深圳市'),
('腾讯科技（深圳）有限公司', '腾讯科技（深圳）有限公司', '互联网', '广东省', '深圳市'),
('深圳市大疆创新科技有限公司', '深圳市大疆创新科技有限公司', '智能硬件', '广东省', '深圳市'),
('比亚迪股份有限公司', '比亚迪股份有限公司', '新能源车', '广东省', '深圳市'),
('顺丰科技有限公司', '顺丰科技有限公司', '物流科技', '广东省', '深圳市'),
('平安科技（深圳）有限公司', '平安科技（深圳）有限公司', '金融科技', '广东省', '深圳市'),
('北京字节跳动科技有限公司', '北京字节跳动科技有限公司', '互联网', '北京市', '北京市'),
('百度在线网络技术（北京）有限公司', '百度在线网络技术（北京）有限公司', '互联网', '北京市', '北京市'),
('北京京东叁佰陆拾度电子商务有限公司', '北京京东叁佰陆拾度电子商务有限公司', '电商', '北京市', '北京市'),
('北京三快在线科技有限公司', '北京三快在线科技有限公司', '本地生活', '北京市', '北京市'),
('小米科技有限责任公司', '小米科技有限责任公司', '智能硬件', '北京市', '北京市'),
('北京快手科技有限公司', '北京快手科技有限公司', '短视频', '北京市', '北京市'),
('北京嘀嘀无限科技发展有限公司', '北京嘀嘀无限科技发展有限公司', '出行', '北京市', '北京市'),
('上海寻梦信息技术有限公司', '上海寻梦信息技术有限公司', '电商', '上海市', '上海市'),
('上海宽娱数码科技有限公司', '上海宽娱数码科技有限公司', '互联网', '上海市', '上海市'),
('携程旅游网络技术（上海）有限公司', '携程旅游网络技术（上海）有限公司', '在线旅游', '上海市', '上海市'),
('上海蔚来汽车有限公司', '上海蔚来汽车有限公司', '新能源车', '上海市', '上海市'),
('上海米哈游网络科技股份有限公司', '上海米哈游网络科技股份有限公司', '游戏', '上海市', '上海市'),
('行吟信息科技（上海）有限公司', '行吟信息科技（上海）有限公司', '社区', '上海市', '上海市'),
('中芯国际集成电路制造有限公司', '中芯国际集成电路制造有限公司', '半导体', '上海市', '上海市'),
('成都天府软件园有限公司', '成都天府软件园有限公司', '软件服务', '四川省', '成都市'),
('斗鱼网络科技有限公司', '斗鱼网络科技有限公司', '互联网', '湖北省', '武汉市'),
('珠海格力电器股份有限公司', '珠海格力电器股份有限公司', '家电', '广东省', '珠海市'),
('唯品会（中国）有限公司', '唯品会（中国）有限公司', '电商', '广东省', '广州市'),
('中兴通讯股份有限公司', '中兴通讯股份有限公司', '通信', '广东省', '深圳市');

-- ---------- 论坛帖子（100 条，发布者覆盖 5 个求职者账号 + 历史账号） ----------
TRUNCATE TABLE forum_post;
INSERT INTO forum_post (user_id, company_id, job_title, tag, title, content, province, city, claim_type, status, like_count, comment_count, created_at)
SELECT
  CASE MOD(seq, 8)
    WHEN 0 THEN 10 WHEN 1 THEN 11 WHEN 2 THEN 12
    WHEN 3 THEN 13 WHEN 4 THEN 14
    WHEN 5 THEN 2 WHEN 6 THEN 4
    ELSE 7
  END,
  MOD(seq, 30) + 1,
  ELT(MOD(seq, 10) + 1,
      'Java 后端开发工程师', '前端开发工程师', '测试开发工程师', '算法工程师',
      '产品经理', '数据分析师', '运维开发工程师', 'Android 开发工程师',
      'iOS 开发工程师', '研发效能工程师'),
  ELT(MOD(seq, 3) + 1, 'avoid', 'interview', 'ask'),
  -- 标题：标签感知
  CONCAT(
    CASE MOD(seq, 3)
      WHEN 0 THEN '避雷/提醒 | '
      WHEN 1 THEN '面经分享 | '
      ELSE '求解答 | '
    END,
    ELT(MOD(seq, 10) + 1,
        '现场面试流程与体验复盘', '一二三轮技术面全记录',
        'HR 面谈薪资避坑指南', '投递后没有回音正常吗',
        '过来人讲讲真实加班强度', '群面案例分析怎么准备',
        'Offer 薪资结构与绩效说明', '这家公司值得去吗',
        '同一岗位二次面试经验', '远程面试要注意什么'),
    '（', city_pool.p, '）')
  ,
  -- 正文：由句子池拼接
  CONCAT(
    '本人刚结束本轮求职，坐标', city_pool.p, '。',
    ELT(MOD(seq, 10) + 1,
        '这家公司面试共四轮，前三轮技术面都很顺畅，HR 面却等了近两周才约，节奏偏慢，大家投递前要有心理预期。',
        '一面围绕项目深挖，追问到了每一处实现细节，建议把简历上写的每个指标和难点都提前想清楚。',
        '笔试题目偏向基础算法与数据结构，难度中等偏上，注意时间分配，两道 DP 我都没写完。',
        '岗位实际工作内容和 JD 描述差异较大，面试时建议把职权范围、汇报对象问清楚再决定。',
        '面试官整体很友好，会主动引导思路，整场体验不错，最终顺利拿到了 offer。',
        '流程进度不透明，投递之后一个多月没有回音，中间没有任何反馈，建议同时准备备选方案。',
        '技术氛围偏执行力导向，加班强度较高，应届生成长快但节奏需要适应，入职前想清楚。',
        'Offer 的薪资结构和 JD 标注不一致，base 偏低、绩效占比高，签约前一定要把薪资构成问明白。',
        '群面环节是业务案例分析题，偏商业化思维，提前看几份行业研报会有明显帮助。',
        'HR 面重点考察稳定性与职业规划，回答时注意和岗位发展方向保持一致，别来回摇摆。'),
    '如果有同学也在面这家，欢迎评论区交流。')
  ,
  city_pool.province, city_pool.p,
  ELT(MOD(seq, 3) + 1, 'firsthand', 'heard', 'heard'),
  'published',
  MOD(seq * 7, 30),
  MOD(seq * 3, 12),
  DATE_SUB(NOW(), INTERVAL MOD(seq, 45) DAY)
FROM (
  -- 递归生成 1..100
  WITH RECURSIVE seq_gen AS (
    SELECT 1 AS seq
    UNION ALL
    SELECT seq + 1 FROM seq_gen WHERE seq < 100
  )
  SELECT seq FROM seq_gen
) s
JOIN (
  -- 城市池（18 个，index = MOD(seq,18)+1）
  SELECT 1 AS ord, '杭州市' AS p, '浙江省' AS province
  UNION ALL SELECT 2, '深圳市', '广东省'
  UNION ALL SELECT 3, '北京市', '北京市'
  UNION ALL SELECT 4, '上海市', '上海市'
  UNION ALL SELECT 5, '成都市', '四川省'
  UNION ALL SELECT 6, '武汉市', '湖北省'
  UNION ALL SELECT 7, '广州市', '广东省'
  UNION ALL SELECT 8, '南京市', '江苏省'
  UNION ALL SELECT 9, '苏州市', '江苏省'
  UNION ALL SELECT 10, '西安市', '陕西省'
  UNION ALL SELECT 11, '天津市', '天津市'
  UNION ALL SELECT 12, '重庆市', '重庆市'
  UNION ALL SELECT 13, '长沙市', '湖南省'
  UNION ALL SELECT 14, '合肥市', '安徽省'
  UNION ALL SELECT 15, '厦门市', '福建省'
  UNION ALL SELECT 16, '青岛市', '山东省'
  UNION ALL SELECT 17, '哈尔滨市', '黑龙江省'
  UNION ALL SELECT 18, '长春市', '吉林省'
) city_pool ON city_pool.ord = MOD(seq, 18) + 1;

-- ---------- 评论区（400 条，构成常见 ~每次 40 页? 控制在合理规模：每帖 1-4 条） ----------
TRUNCATE TABLE forum_comment;
INSERT INTO forum_comment (post_id, user_id, content, status, created_at)
SELECT
  MOD(seq, 100) + 1,
  CASE MOD(seq, 8)
    WHEN 0 THEN 10 WHEN 1 THEN 11 WHEN 2 THEN 12
    WHEN 3 THEN 13 WHEN 4 THEN 14
    WHEN 5 THEN 5 WHEN 6 THEN 8
    ELSE 9
  END,
  ELT(MOD(seq, 6) + 1,
      '感谢分享，正好在准备这家！',
      '同蹲，有后续回来更新一下',
      '我也遇到过这种流程，拖太久了',
      '薪资这块真的要看清楚，别踩坑',
      '楼主写得详细，收藏了',
      '这家确实可以，身边同事口碑不错'),
  'published',
  DATE_SUB(NOW(), INTERVAL MOD(seq, 30) DAY)
FROM (
  WITH RECURSIVE seq_gen AS (
    SELECT 1 AS seq
    UNION ALL
    SELECT seq + 1 FROM seq_gen WHERE seq < 240
  )
  SELECT seq FROM seq_gen
) s;

SELECT '=== seed done ===' AS info;
SELECT COUNT(*) AS post_cnt FROM forum_post;
SELECT COUNT(*) AS company_cnt FROM company;
SELECT COUNT(*) AS comment_cnt FROM forum_comment;