-- ============================================================
-- AI 简历面试助手 · 求职市场演示种子
-- 内容：5 家企业账号 + 2 个求职者账号 + 100 条 published 岗位
-- 岗位覆盖全部 10 个行业分类，每家 20 条、标题各不相同
-- 工作类型分布：50 条全职（元/月） + 50 条兼职/实习/项目制
-- 每条岗位头部标识 = 标题首字 + 7 色轮换，头像互不雷同
-- 用法：mysql -u root -p < db/seed_market_jobs.sql（幂等：先清理种子数据再插入）
-- 说明：本项目不设"邀请码"机制，企业/求职者均可自助注册并用下方预置账号登录。
-- ============================================================
USE ai_interview;

SET NAMES utf8mb4;

-- ---------- 0. 清理前一版本种子（幂等） ----------
DELETE FROM market_job WHERE company_id BETWEEN 9001 AND 9005;
DELETE FROM user WHERE email IN (
  'hr01@aimate.com','hr02@aimate.com','hr03@aimate.com','hr04@aimate.com','hr05@aimate.com',
  'seeker01@aimate.com','seeker02@aimate.com'
);

-- ---------- 1. 预置企业账号（role=company）与求职者账号（role=user） ----------
-- 统一密码：Demo@2025（BCrypt，Spring Security 已验证可匹配）
INSERT INTO user
  (id, email, password_hash, nickname, role, company_name, industry, company_desc, avatar_color, status, audit_status)
VALUES
  (9001, 'hr01@aimate.com', '$2b$10$DlashD5qp.LcQHpp34ekyuTBecrx8Podl.7h1/jcgNpfN3IEuef3.',
   '云杉科技HR', 'company', '云杉科技', '互联网服务', '专注 AI 与数据服务方向的研发型企业，为研发工程师提供广阔成长空间。', 'accent', 'active', 'approved'),
  (9002, 'hr02@aimate.com', '$2b$10$DlashD5qp.LcQHpp34ekyuTBecrx8Podl.7h1/jcgNpfN3IEuef3.',
   '启明教育HR', 'company', '启明教育', '教育培训', '线上线下结合的教育服务机构，师资体系完善，欢迎在校生与全职教师加入。', 'accent2', 'active', 'approved'),
  (9003, 'hr03@aimate.com', '$2b$10$DlashD5qp.LcQHpp34ekyuTBecrx8Podl.7h1/jcgNpfN3IEuef3.',
   '麦禾咖啡HR', 'company', '麦禾咖啡', '连锁餐饮', '城市精品餐饮与连锁新零售品牌，门店遍布核心商圈，全职兼职岗位俱备。', 'orange', 'active', 'approved'),
  (9004, 'hr04@aimate.com', '$2b$10$DlashD5qp.LcQHpp34ekyuTBecrx8Podl.7h1/jcgNpfN3IEuef3.',
   '循墨文化HR', 'company', '循墨文化', '文化传媒', '专注品牌视觉、新媒体与整合营销的创意团队，项目制与全职合作灵活。', 'pink', 'active', 'approved'),
  (9005, 'hr05@aimate.com', '$2b$10$DlashD5qp.LcQHpp34ekyuTBecrx8Podl.7h1/jcgNpfN3IEuef3.',
   '拾光翻译HR', 'company', '拾光翻译', '翻译服务', '多语种笔译本地化与语言服务机构，长期征集优秀译员与职能同事。', 'cyan', 'active', 'approved');

INSERT INTO user
  (id, email, password_hash, nickname, role, school, major, avatar_color, status)
VALUES
  (9010, 'seeker01@aimate.com', '$2b$10$DlashD5qp.LcQHpp34ekyuTBecrx8Podl.7h1/jcgNpfN3IEuef3.',
   '体验官小林', 'user', '中南大学', '计算机科学与技术', 'accent', 'active'),
  (9011, 'seeker02@aimate.com', '$2b$10$DlashD5qp.LcQHpp34ekyuTBecrx8Podl.7h1/jcgNpfN3IEuef3.',
   '求职小周', 'user', '武汉大学', '英语翻译', 'cyan', 'active');

-- ---------- 2. 100 条 published 岗位（10 大行业分类 × 10 条，标题各不相同） ----------
-- 全职（full_time，元/月）：技术研发、餐饮零售、物流配送、市场营销、行政助理
-- 兼职/实习/项目制：数据标注、家教辅导、活动执行、设计创意、翻译校对
INSERT INTO market_job
  (company_id, company_name, logo_text, logo_color, title, work_type, category,
   salary_min, salary_max, pay_unit, salary_text, city, district, location_text,
   tags, description, requirements, hiring_count, status, publish_count,
   apply_count, favorite_count, view_count, published_at)
SELECT
  d.cid, d.cname, LEFT(d.title, 1) AS logo_text, d.color,
  d.title, d.wtype, d.cat, d.smin, d.smax, d.unit,
  CONCAT(d.smin, '-', d.smax, ' 元', d.unit),
  d.city, d.dist, CONCAT(d.city, d.dist),
  d.tags,
  CONCAT('【', d.cat, '】', d.jdesc, '，', d.extra),
  d.req,
  MOD(d.s, 3) + 1,
  'published', 1,
  MOD(d.s * 7, 20), MOD(d.s * 5, 15), MOD(d.s * 11, 60),
  DATE_SUB(NOW(), INTERVAL MOD(d.s, 30) DAY)
FROM (
  SELECT
    seq.s,
    cfg.cid, cfg.cname, cfg.m,
    ELT(MOD(seq.s, 7) + 1, 'accent', 'accent2', 'green', 'orange', 'purple', 'cyan', 'pink') AS color,
    -- 标题：100 个各不相同（每个分类 10 个）
    CASE cfg.m
      WHEN 1 THEN ELT(FLOOR(seq.s/10)+1,
        'Java 后端开发工程师','前端开发工程师（Vue/React）','算法工程师（推荐系统方向）','测试开发工程师','数据分析工程师（SQL/BI）',
        '运维开发工程师（Linux）','Android 开发工程师','iOS 开发工程师','网络安全渗透测试工程师','大模型算法工程师（AIGC）')
      WHEN 2 THEN ELT(FLOOR(seq.s/10)+1,
        '图像数据标注员（兼职）','语音转写标注员','中文文本标注质检员','自动驾驶点云标注员','电商商品信息标注员（居家）',
        '3D 模型数据标注员','地图 POI 标注员','OCR 识别结果校对','大模型对话数据标注','金融票据字段抽取标注')
      WHEN 3 THEN ELT(FLOOR(seq.s/10)+1,
        '初中数学一对一辅导','高中数学答疑家教','小学英语启蒙陪练','高中物理晚辅老师','编程启蒙小班讲师',
        '语文阅读与写作陪读','英语口语一对一陪练','化学实验梳理辅导','艺术生文化课家教','大学生高数答疑助教')
      WHEN 4 THEN ELT(FLOOR(seq.s/10)+1,
        '校园招聘会现场执行','音乐会检票引导志愿者','展会布展与撤展协助','发布会场地助理','路演活动物料管理员',
        '马拉松赛事补给志愿者','开业庆典礼仪接待','促销活动现场督导','座谈研讨会会务人员','线上直播活动场控（兼职）')
      WHEN 5 THEN ELT(FLOOR(seq.s/10)+1,
        '咖啡师（全职）','奶茶店店员（全职）','西餐后厨帮工','中式快餐厨师','便利店店员（全职）',
        '烘焙师（甜点方向）','火锅店传菜员','精酿酒吧吧台助理','门店收银兼理货员','超市理货员（全职）')
      WHEN 6 THEN ELT(FLOOR(seq.s/10)+1,
        '同城配送员','快递分拣员（全职）','前置仓拣货员','仓库打包员','驿站取件员',
        '冷库理货员','退件质检员','医药零担跟单员','干线司机','社区团购分拣员')
      WHEN 7 THEN ELT(FLOOR(seq.s/10)+1,
        '平面设计实习生（海报/C4D）','UI/UX 视觉设计实习生','短视频剪辑师（实习）','插画师助理（文创方向）','电商详情页美工',
        '品牌 Logo 延展设计（项目制）','摄影修图助理','AE 动效设计师（实习）','文创产品外观设计助理','会议演示 PPT 美化助理')
      WHEN 8 THEN ELT(FLOOR(seq.s/10)+1,
        '新媒体运营专员','小红书内容运营','达人商务专员','社群运营专员','渠道推广专员',
        '电商直播运营','信息流优化师','品牌策划专员','KOL 资源拓展专员','活动策划执行专员')
      WHEN 9 THEN ELT(FLOOR(seq.s/10)+1,
        '英文笔译兼职（技术文档）','日语翻译（动漫字幕方向）','韩语市场文案翻译','法语产品说明书翻译','中英互译校对助理',
        '德语商务邮件翻译（项目制）','西班牙语宣传册翻译','俄语游戏本地化翻译','字幕时间轴打轴助理','阿拉伯语合同翻译实习')
      ELSE ELT(FLOOR(seq.s/10)+1,
        '前台接待专员','HR 招聘专员','档案管理专员','财务助理','行政文员',
        '采购助理','考勤专员','客户回访专员','工商注册专员','报销审核专员')
    END AS title,
    cfg.wtype, cfg.cat, cfg.smin, cfg.smax, cfg.unit,
    ELT(MOD(seq.s, 8) + 1, '北京', '上海', '深圳', '广州', '杭州', '成都', '武汉', '西安') AS city,
    ELT(MOD(seq.s, 4) + 1, '市中心商圈', '高新区', '大学城片区', '地铁沿线写字楼') AS dist,
    cfg.tags,
    cfg.jdesc,
    ELT(FLOOR(seq.s/10)+1, '团队氛围好', '可开实习证明', '排班灵活', '导师带教', '提供餐补',
        '全勤有奖金', '周末双休', '节日福利', '转正通道', '培训期带薪') AS extra,
    cfg.req
  FROM (
    WITH RECURSIVE s AS (SELECT 0 AS s UNION ALL SELECT s+1 FROM s WHERE s<99)
    SELECT s FROM s
  ) seq
  JOIN (
    SELECT 1 m, '云杉科技' cname, 9001 cid, '技术研发' cat, 'full_time' wtype,
          12000 smin, 25000 smax, '/月' unit,
          '["五险一金","年终奖","弹性工作","股权激励"]' tags,
          '负责真实业务模块的设计与开发，参与需求评审、技术方案与代码 review' jdesc,
          '["计算机相关专业","编码基础扎实","能独立负责模块交付","责任心强"]' req
    UNION ALL SELECT 2, '云杉科技', 9001, '数据标注', 'part_time',
          15, 30, '/时',
          '["可居家","计件结算","带薪培训"]',
          '按规范完成数据的质检与标注，保证数据质量合格率达标',
          '["认真细致","能坐得住","有标注经验优先"]'
    UNION ALL SELECT 3, '启明教育', 9002, '家教辅导', 'part_time',
          60, 150, '/时',
          '["课时自由","就近安排","可开实习证明"]',
          '负责学生课业的讲解与答疑，跟进学习进度并反馈',
          '["学科基础扎实","普通话标准","有耐心","有家教经验优先"]'
    UNION ALL SELECT 4, '启明教育', 9002, '活动执行', 'part_time',
          120, 200, '/天',
          '["按场次结算","包工作餐","志愿者时长证明"]',
          '配合活动运营完成现场布置、签到、引导与收尾工作',
          '["细致负责","能吃苦","可接受周末排班"]'
    UNION ALL SELECT 5, '麦禾咖啡', 9003, '餐饮零售', 'full_time',
          4500, 7000, '/月',
          '["五险一金","包工作餐","员工折扣","节假日三薪"]',
          '负责门店日常运营、出品与服务，维护门店出餐标准与整洁卫生',
          '["年满18周岁","服务意识好","能长期稳定到岗"]'
    UNION ALL SELECT 6, '麦禾咖啡', 9003, '物流配送', 'full_time',
          6000, 9000, '/月',
          '["五险一金","餐补","加班补贴","绩效奖金"]',
          '按订单完成分拣配货或配送任务，保障时效与货品安全',
          '["身体健康","熟悉本地路线","能接受倒班"]'
    UNION ALL SELECT 7, '循墨文化', 9004, '设计创意', 'internship',
          150, 300, '/天',
          '["作品集积累","项目奖金","弹性办公"]',
          '完成视觉延展与创意产出，参与提案并落地执行',
          '["熟练PS/AI等软件","有作品集","审美在线"]'
    UNION ALL SELECT 8, '循墨文化', 9004, '市场营销', 'full_time',
          8000, 15000, '/月',
          '["五险一金","项目奖金","团建活动","带薪年假"]',
          '负责品牌营销活动的策划与执行，跟进数据复盘与增长投放',
          '["会基础办公软件","文案力好","有营销或投放经验优先"]'
    UNION ALL SELECT 9, '拾光翻译', 9005, '翻译校对', 'project',
          80, 200, '/单',
          '["长期合作","按量结算","远程办公"]',
          '按规范完成项目稿件的翻译或校对，保证用语准确地道',
          '["外语水平扎实","认真细致","通过试译"]'
    UNION ALL SELECT 10, '拾光翻译', 9005, '行政助理', 'full_time',
          6000, 9000, '/月',
          '["五险一金","周末双休","带薪年假","晋升通道"]',
          '协助行政事务与文档管理，对接日常办公流程与跨部门协作',
          '["熟练办公软件","细心有条理","沟通主动","全日制大专以上"]'
  ) cfg ON cfg.m = MOD(seq.s, 10) + 1
) d
ORDER BY d.s;