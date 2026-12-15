-- ============================================================
-- AI 简历面试助手 · 求职市场模块 Schema（第三方角色：求职者/企业/管理员）
-- MySQL 8, utf8mb4
-- 前置：先执行 db/schema.sql（用户表等基础表）
-- 重复执行安全：新增列使用 information_schema 检查幂等，新表全部使用 IF NOT EXISTS
-- 说明：user 表扩展 company 角色相关字段，不新增独立账号体系（三角色同表，role=user|company|admin）
-- ============================================================

USE ai_interview;

-- ---------- user 表扩展（幂等新增列） ----------
DROP PROCEDURE IF EXISTS market_add_column;
DELIMITER $$
CREATE PROCEDURE market_add_column(IN col VARCHAR(64), IN ddl VARCHAR(512))
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = col
  ) THEN
    SET @s = CONCAT('ALTER TABLE `user` ADD COLUMN ', ddl);
    PREPARE st FROM @s;
    EXECUTE st;
    DEALLOCATE PREPARE st;
  END IF;
END$$
DELIMITER ;

CALL market_add_column('company_name', 'company_name VARCHAR(128) NULL COMMENT ''企业名称（company 角色）''');
CALL market_add_column('industry', 'industry VARCHAR(64) NULL COMMENT ''企业所属行业''');
CALL market_add_column('company_desc', 'company_desc VARCHAR(512) NULL COMMENT ''企业简介''');
CALL market_add_column('avatar_color', 'avatar_color VARCHAR(20) NULL DEFAULT ''primary'' COMMENT ''头像底色''');
CALL market_add_column('school', 'school VARCHAR(64) NULL COMMENT ''学校（求职者）''');
CALL market_add_column('major', 'major VARCHAR(64) NULL COMMENT ''专业（求职者）''');
CALL market_add_column('phone', 'phone VARCHAR(32) NULL COMMENT ''联系电话''');
CALL market_add_column('avatar_url', 'avatar_url VARCHAR(255) NULL COMMENT ''头像图片URL（/files/avatar/...）''');
CALL market_add_column('status', 'status VARCHAR(16) NULL DEFAULT ''active'' COMMENT ''账号状态 active|banned''');
CALL market_add_column('industry_list', 'industry_list VARCHAR(255) NULL COMMENT ''企业所属行业（JSON数组，最多3项）''');
CALL market_add_column('business_license_url', 'business_license_url VARCHAR(255) NULL COMMENT ''营业执照/证明附件URL（/files/license/...）''');
CALL market_add_column('audit_status', 'audit_status VARCHAR(16) NULL DEFAULT ''pending'' COMMENT ''企业资料审核状态 pending|approved|rejected；approved 才可发布岗位''');
CALL market_add_column('audit_reason', 'audit_reason VARCHAR(255) NULL COMMENT ''企业资料审核驳回原因''');
CALL market_add_column('contact_name', 'contact_name VARCHAR(64) NULL COMMENT ''企业联系人''');
CALL market_add_column('contact_phone', 'contact_phone VARCHAR(32) NULL COMMENT ''企业联系电话''');
CALL market_add_column('audit_handled_at', 'audit_handled_at DATETIME NULL COMMENT ''企业资料审核处理时间''');

DROP PROCEDURE IF EXISTS market_add_column;

-- ---------- 企业收藏候选人 ----------
CREATE TABLE IF NOT EXISTS market_candidate_favorite (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  company_id BIGINT NOT NULL COMMENT '企业用户 id',
  student_id BIGINT NOT NULL COMMENT '被收藏的求职者用户 id',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_company_student (company_id, student_id),
  KEY idx_company (company_id)
) ENGINE=InnoDB;

-- ---------- 求职者拉黑企业（拉黑后不再接收该企业岗位与消息） ----------
CREATE TABLE IF NOT EXISTS market_user_blacklist (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  student_id BIGINT NOT NULL COMMENT '求职者用户 id',
  company_id BIGINT NOT NULL COMMENT '被拉黑的企业用户 id',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_student_company (student_id, company_id),
  KEY idx_student (student_id),
  KEY idx_company (company_id)
) ENGINE=InnoDB;

-- ---------- 企业拉黑求职者（拉黑后该求职者不再出现在该企业的人才市场） ----------
CREATE TABLE IF NOT EXISTS market_company_blacklist (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  company_id BIGINT NOT NULL COMMENT '企业用户 id（拉黑者）',
  student_id BIGINT NOT NULL COMMENT '被拉黑的求职者用户 id',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_company_student (company_id, student_id),
  KEY idx_company (company_id),
  KEY idx_student (student_id)
) ENGINE=InnoDB;

-- ---------- 岗位举报（求职者端举报岗位，管理员审核） ----------
CREATE TABLE IF NOT EXISTS market_job_report (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  job_id BIGINT NOT NULL,
  reporter_id BIGINT COMMENT '举报人（求职者）',
  reporter_name VARCHAR(64),
  job_title VARCHAR(128),
  company_id BIGINT,
  company_name VARCHAR(128),
  reason VARCHAR(32) COMMENT 'false_info|scam|attack|privacy|other',
  detail VARCHAR(500) COMMENT '举报说明',
  status VARCHAR(16) DEFAULT 'pending' COMMENT 'pending|done',
  result VARCHAR(16) COMMENT 'confirmed|dismissed 处理结果',
  handle_note VARCHAR(255) COMMENT '管理员处理说明',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  handled_at DATETIME,
  handled_by BIGINT,
  KEY idx_status (status, created_at),
  KEY idx_job (job_id)
) ENGINE=InnoDB;

-- ---------- 系统消息（新用户默认一条 / 存量用户一次性广播） ----------
CREATE TABLE IF NOT EXISTS market_system_message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  content VARCHAR(512) NOT NULL,
  type VARCHAR(16) DEFAULT 'welcome' COMMENT 'welcome|broadcast|notice|job_remind',
  link_type VARCHAR(16) COMMENT 'job|post|none',
  link_id BIGINT COMMENT '关联岗位/帖子 id',
  is_read TINYINT DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user (user_id, is_read, created_at)
) ENGINE=InnoDB;

-- ---------- 管理员-用户官方会话（用户视角带"官方"标识区别于普通会话） ----------
CREATE TABLE IF NOT EXISTS market_official_conversation (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '对端用户 id（求职者或企业）',
  user_role VARCHAR(16) NOT NULL COMMENT 'user|company',
  last_message VARCHAR(512),
  last_sender VARCHAR(16) COMMENT 'admin|user',
  unread_user INT DEFAULT 0,
  unread_admin INT DEFAULT 0,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_role (user_id, user_role),
  KEY idx_user (user_id, updated_at)
) ENGINE=InnoDB;

-- ---------- 管理员-用户官方会话消息 ----------
CREATE TABLE IF NOT EXISTS market_official_message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  conversation_id BIGINT NOT NULL,
  sender_role VARCHAR(16) NOT NULL COMMENT 'admin|user',
  type VARCHAR(16) DEFAULT 'text' COMMENT 'text',
  content MEDIUMTEXT,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_conversation (conversation_id, created_at)
) ENGINE=InnoDB;

-- ---------- 系统广播一次性下发记录（防重复） ----------
CREATE TABLE IF NOT EXISTS app_broadcast_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  biz_key VARCHAR(64) NOT NULL UNIQUE COMMENT '如 welcome_broadcast_v1',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- ---------- 岗位表 ----------
CREATE TABLE IF NOT EXISTS market_job (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  company_id BIGINT NOT NULL COMMENT '企业用户 id（user 表）',
  company_name VARCHAR(128) NOT NULL,
  logo_text VARCHAR(16) COMMENT '企业头像文字',
  logo_color VARCHAR(20) COMMENT '企业头像底色',
  title VARCHAR(128) NOT NULL COMMENT '岗位名称',
  work_type VARCHAR(16) COMMENT 'part_time|internship|project',
  category VARCHAR(32) COMMENT '职位分类',
  salary_min DECIMAL(8,2) COMMENT '薪资下限',
  salary_max DECIMAL(8,2) COMMENT '薪资上限',
  pay_unit VARCHAR(8) COMMENT '/时 /天 /月 /单',
  salary_text VARCHAR(48) COMMENT '薪资展示文案',
  city VARCHAR(32) COMMENT '城市',
  district VARCHAR(32) COMMENT '区域',
  location_text VARCHAR(128) COMMENT '工作地点描述',
  tags VARCHAR(512) COMMENT 'JSON 数组：福利标签',
  description TEXT COMMENT '岗位描述',
  requirements TEXT COMMENT 'JSON 数组：任职要求',
  hiring_count INT DEFAULT 1 COMMENT '招聘人数',
  status VARCHAR(16) DEFAULT 'draft' COMMENT 'draft|pending|published|offline|rejected',
  audit_reason VARCHAR(512) COMMENT '驳回原因',
  publish_count INT DEFAULT 0 COMMENT '已发布次数',
  apply_count INT DEFAULT 0 COMMENT '收到投递数',
  favorite_count INT DEFAULT 0 COMMENT '被收藏数',
  view_count INT DEFAULT 0 COMMENT '浏览量',
  published_at DATETIME COMMENT '最近发布/通过审核时间',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_company (company_id, status),
  KEY idx_status_time (status, created_at),
  KEY idx_city (city, status),
  KEY idx_category (category, status)
) ENGINE=InnoDB;

-- ---------- 岗位收藏 ----------
CREATE TABLE IF NOT EXISTS market_job_favorite (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '收藏者',
  job_id BIGINT NOT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_job (user_id, job_id),
  KEY idx_job (job_id)
) ENGINE=InnoDB;

-- ---------- 关注企业 ----------
CREATE TABLE IF NOT EXISTS market_company_follow (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '关注者',
  company_id BIGINT NOT NULL COMMENT '被关注的企业用户 id',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_company (user_id, company_id),
  KEY idx_company (company_id)
) ENGINE=InnoDB;

-- ---------- 投递申请 ----------
CREATE TABLE IF NOT EXISTS market_apply (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '求职者用户 id',
  job_id BIGINT NOT NULL,
  resume_id BIGINT NULL COMMENT '投递时选择的简历 id（resume 表）',
  resume_file_name VARCHAR(255) COMMENT '投递时简历文件名快照（求职者删除简历后仍可查看）',
  resume_raw_text TEXT COMMENT '投递时简历文本快照（求职者删除简历后仍可查看）',
  apply_count INT NOT NULL DEFAULT 1 COMMENT '投递次数（撤回/被拒后再次投递 +1）',
  job_title VARCHAR(128) COMMENT '冗余岗位名（岗位下架后仍可展示）',
  company_id BIGINT COMMENT '冗余企业 id',
  company_name VARCHAR(128) COMMENT '冗余企业名',
  logo_text VARCHAR(16),
  logo_color VARCHAR(20),
  salary_text VARCHAR(48),
  work_type VARCHAR(16),
  city VARCHAR(32),
  category VARCHAR(32),
  status VARCHAR(24) DEFAULT 'submitted' COMMENT 'submitted|viewed|interview_invited|hired|rejected|withdrawn',
  apply_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  last_update_at DATETIME,
  note VARCHAR(512) COMMENT '企业备注（如拒绝原因/面试时间）',
  UNIQUE KEY uk_user_job (user_id, job_id),
  KEY idx_user (user_id, apply_at),
  KEY idx_company (company_id, status),
  KEY idx_resume (resume_id)
) ENGINE=InnoDB;

-- 存量库幂等补充 resume_id 列
DROP PROCEDURE IF EXISTS market_apply_add_column;
DELIMITER $$
CREATE PROCEDURE market_apply_add_column(IN col VARCHAR(64), IN ddl VARCHAR(512))
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'market_apply' AND COLUMN_NAME = col
  ) THEN
    SET @s = CONCAT('ALTER TABLE `market_apply` ADD COLUMN ', ddl);
    PREPARE st FROM @s;
    EXECUTE st;
    DEALLOCATE PREPARE st;
  END IF;
END$$
DELIMITER ;

CALL market_apply_add_column('resume_id', 'resume_id BIGINT NULL COMMENT ''投递时选择的简历 id（resume 表）''');
-- 存量库幂等补充投递次数与简历快照列
CALL market_apply_add_column('resume_file_name', 'resume_file_name VARCHAR(255) NULL COMMENT ''投递时简历文件名快照''');
CALL market_apply_add_column('resume_raw_text', 'resume_raw_text TEXT NULL COMMENT ''投递时简历文本快照''');
CALL market_apply_add_column('apply_count', 'apply_count INT NOT NULL DEFAULT 1 COMMENT ''投递次数（撤回/被拒后再次投递 +1）''');
DROP PROCEDURE IF EXISTS market_apply_add_column;

-- 存量库幂等补充 resume_id 索引
DROP PROCEDURE IF EXISTS market_apply_add_index;
DELIMITER $$
CREATE PROCEDURE market_apply_add_index()
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'market_apply' AND INDEX_NAME = 'idx_resume'
  ) THEN
    ALTER TABLE `market_apply` ADD INDEX idx_resume (resume_id);
  END IF;
END$$
DELIMITER ;

CALL market_apply_add_index();
DROP PROCEDURE IF EXISTS market_apply_add_index;

-- ---------- 会话 ----------
CREATE TABLE IF NOT EXISTS market_conversation (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  student_id BIGINT NOT NULL COMMENT '求职者用户 id',
  company_id BIGINT NOT NULL COMMENT '企业用户 id',
  job_id BIGINT COMMENT '关联岗位（未投递对话可为空）',
  last_message VARCHAR(512),
  last_sender VARCHAR(16) COMMENT 'student|company',
  unread_student INT DEFAULT 0,
  unread_company INT DEFAULT 0,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_student_company (student_id, company_id),
  KEY idx_company (company_id, updated_at),
  KEY idx_student (student_id, updated_at)
) ENGINE=InnoDB;

-- ---------- 消息 ----------
CREATE TABLE IF NOT EXISTS market_chat_message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  conversation_id BIGINT NOT NULL,
  sender_role VARCHAR(16) NOT NULL COMMENT 'student|company',
  type VARCHAR(16) DEFAULT 'text' COMMENT 'text|image|file|card',
  content MEDIUMTEXT COMMENT '文本内容',
  url VARCHAR(512) COMMENT '图片/文件地址',
  file_name VARCHAR(255),
  file_size BIGINT,
  job_id BIGINT COMMENT '岗位卡片消息引用的岗位',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_conversation (conversation_id, created_at),
  KEY idx_type (type)
) ENGINE=InnoDB;

-- ---------- 岗位审核队列 ----------
CREATE TABLE IF NOT EXISTS market_job_audit (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  job_id BIGINT NOT NULL,
  title VARCHAR(128),
  company_id BIGINT,
  company_name VARCHAR(128),
  category VARCHAR(32),
  submit_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  risk VARCHAR(16) DEFAULT 'medium' COMMENT 'low|medium|high 基于内容启发式判定',
  risk_reason VARCHAR(1024) COMMENT 'AI 风险判定理由（admin 审核队列可见）',
  status VARCHAR(16) DEFAULT 'pending' COMMENT 'pending|done',
  result VARCHAR(16) COMMENT 'approved|rejected',
  description VARCHAR(512) COMMENT '管理员驳回理由/审核说明',
  checked_at DATETIME,
  checked_by BIGINT,
  KEY idx_status (status, submit_at),
  KEY idx_job (job_id)
) ENGINE=InnoDB;