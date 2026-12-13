-- ============================================================
-- AI 简历面试助手 · 数据库 Schema
-- 依据：《开发交接说明书》第4章 核心12张表
-- MySQL 8, utf8mb4
-- 重复执行安全：全部使用 IF NOT EXISTS / CREATE DATABASE IF NOT EXISTS
-- ============================================================

CREATE DATABASE IF NOT EXISTS ai_interview
  DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE ai_interview;

-- 用户
CREATE TABLE IF NOT EXISTS `user` (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  email VARCHAR(128) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  nickname VARCHAR(64),
  role VARCHAR(16) DEFAULT 'user' COMMENT 'user|admin，管理员为预置账号',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 站点访问日志（管理员面板访问量统计）
CREATE TABLE IF NOT EXISTS site_visit (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  uri VARCHAR(255) COMMENT '访问路径',
  user_id BIGINT COMMENT '登录用户 id（可选）',
  ip VARCHAR(64) COMMENT '客户端 IP',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_created (created_at)
) ENGINE=InnoDB;

-- 简历
CREATE TABLE IF NOT EXISTS resume (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  file_name VARCHAR(255),
  file_path VARCHAR(512),
  file_type VARCHAR(16) COMMENT 'pdf|docx',
  raw_text MEDIUMTEXT COMMENT '解析后文本，可被用户校正',
  corrected TINYINT DEFAULT 0,
  parse_warning VARCHAR(512) COMMENT '如"疑似双栏布局，请核对顺序"',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user (user_id)
) ENGINE=InnoDB;

-- 简历经历事件
CREATE TABLE IF NOT EXISTS resume_event (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  resume_id BIGINT NOT NULL,
  seq INT NOT NULL COMMENT '事件序号，从1开始',
  section VARCHAR(32) COMMENT '教育|实习|项目|校园|技能',
  title VARCHAR(255),
  star_situation TEXT,
  star_task TEXT,
  star_action TEXT,
  star_result TEXT,
  evidence_ref TEXT NOT NULL COMMENT '原文逐字摘录，用于断言校验',
  missing_fields VARCHAR(128) COMMENT '如 result,evidence',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_resume (resume_id)
) ENGINE=InnoDB;

-- 简历优化建议
CREATE TABLE IF NOT EXISTS resume_suggestion (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  resume_id BIGINT NOT NULL,
  event_ids VARCHAR(128) COMMENT 'JSON数组，引用的resume_event.id',
  type VARCHAR(24) COMMENT 'rewrite|missing',
  original_text TEXT,
  suggested_text TEXT,
  reason VARCHAR(512),
  status VARCHAR(16) DEFAULT 'pending' COMMENT 'pending|accepted|rejected|edited',
  edited_text TEXT,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_resume (resume_id)
) ENGINE=InnoDB;

-- 岗位JD
CREATE TABLE IF NOT EXISTS job_jd (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  title VARCHAR(128),
  company VARCHAR(128),
  content MEDIUMTEXT NOT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 能力差距
CREATE TABLE IF NOT EXISTS capability_gap (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  resume_id BIGINT NOT NULL,
  jd_id BIGINT NOT NULL,
  capability VARCHAR(128) NOT NULL,
  weight DECIMAL(3,2) DEFAULT 1.00 COMMENT '0-1，缺口优先级',
  status VARCHAR(16) NOT NULL COMMENT 'covered|gap',
  evidence_event_id BIGINT COMMENT 'covered时有值',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_pair (resume_id, jd_id)
) ENGINE=InnoDB;

-- 面试场次
CREATE TABLE IF NOT EXISTS interview_session (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  resume_id BIGINT,
  jd_id BIGINT,
  mode VARCHAR(8) DEFAULT 'voice' COMMENT 'voice|text',
  status VARCHAR(16) DEFAULT 'ongoing' COMMENT 'ongoing|finished',
  hotwords_json TEXT COMMENT '本场注入ASR的热词表',
  total_score DECIMAL(4,2),
  started_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  finished_at DATETIME,
  KEY idx_user (user_id)
) ENGINE=InnoDB;

-- 面试题目
CREATE TABLE IF NOT EXISTS interview_question (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id BIGINT NOT NULL,
  seq INT NOT NULL,
  dimension VARCHAR(24) COMMENT '主要考核维度',
  target_gap VARCHAR(128) COMMENT '针对的能力缺口',
  content TEXT NOT NULL,
  parent_id BIGINT COMMENT '追问时指向父题',
  depth TINYINT DEFAULT 0 COMMENT '0=主问题，1/2=追问层级',
  audio_url VARCHAR(512) COMMENT 'TTS合成后的音频地址',
  asked_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_session (session_id)
) ENGINE=InnoDB;

-- 面试回答
CREATE TABLE IF NOT EXISTS interview_answer (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  question_id BIGINT NOT NULL,
  audio_url VARCHAR(512),
  asr_text TEXT,
  asr_confidence DECIMAL(4,3),
  duration_ms INT,
  speech_rate INT COMMENT '字/分钟',
  filler_count INT COMMENT '填充词个数',
  response_latency_ms INT COMMENT '提问结束到开口的间隔',
  interrupted TINYINT DEFAULT 0,
  score_json JSON COMMENT '五维分数与理由',
  score_std DECIMAL(3,2),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_question (question_id)
) ENGINE=InnoDB;

-- 提示词模板（版本管理）
CREATE TABLE IF NOT EXISTS prompt_template (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(64) NOT NULL COMMENT '如 extract|rewrite|score',
  version VARCHAR(16) NOT NULL,
  content MEDIUMTEXT NOT NULL,
  is_active TINYINT DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_code_ver (code, version)
) ENGINE=InnoDB;

-- AI 调用日志（成本核算）
CREATE TABLE IF NOT EXISTS ai_call_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  scene VARCHAR(32) COMMENT 'extract|rewrite|match|ask|score|followup|asr|tts',
  model VARCHAR(64),
  prompt_version VARCHAR(16),
  prompt_tokens INT,
  completion_tokens INT,
  audio_seconds DECIMAL(8,2) COMMENT 'ASR/TTS专用',
  chars INT COMMENT 'TTS合成字符数',
  latency_ms INT,
  success TINYINT DEFAULT 1,
  error_msg VARCHAR(512),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_scene (scene, created_at)
) ENGINE=InnoDB;

-- 幻觉日志（证据链校验丢弃的句子）
CREATE TABLE IF NOT EXISTS hallucination_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  resume_id BIGINT,
  sentence TEXT,
  assertions VARCHAR(512) COMMENT '被判定为无据的断言',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- ============================================================
-- M5 公司讨论区模块（《开发交接说明书》13.8 节，7 张表）
-- ============================================================

-- 公司（独立表：JD、讨论区、面试报告共用，不要存公司名字符串）
CREATE TABLE IF NOT EXISTS company (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(128) NOT NULL,
  normalized_name VARCHAR(128) COMMENT '去括号、去"有限公司"等后缀，用于去重',
  industry VARCHAR(64),
  province VARCHAR(32),
  city VARCHAR(32),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_name_city (normalized_name, city)
) ENGINE=InnoDB;

-- 讨论区帖子
CREATE TABLE IF NOT EXISTS forum_post (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  company_id BIGINT,
  job_title VARCHAR(128),
  tag VARCHAR(16) NOT NULL COMMENT 'avoid|interview|ask',
  title VARCHAR(120) NOT NULL,
  content TEXT NOT NULL,
  province VARCHAR(32),
  city VARCHAR(32),
  claim_type VARCHAR(16) COMMENT 'firsthand|heard|rumor',
  status VARCHAR(16) DEFAULT 'published' COMMENT 'pending|published|rejected|deleted',
  audit_reason VARCHAR(256),
  like_count INT DEFAULT 0,
  comment_count INT DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_city (city, created_at),
  KEY idx_company (company_id, created_at),
  KEY idx_tag (tag, created_at)
) ENGINE=InnoDB;

-- 单层评论
CREATE TABLE IF NOT EXISTS forum_comment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  content VARCHAR(1000) NOT NULL,
  status VARCHAR(16) DEFAULT 'published',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_post (post_id, created_at)
) ENGINE=InnoDB;

-- 关注城市
CREATE TABLE IF NOT EXISTS user_city_follow (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  province VARCHAR(32),
  city VARCHAR(32) NOT NULL COMMENT '统一存带"市"的全称',
  sort_no INT DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_city (user_id, city),
  KEY idx_city (city)
) ENGINE=InnoDB;

-- 帖子收藏（uk_user_post 防重复双击，不先查后插）
CREATE TABLE IF NOT EXISTS forum_favorite (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  post_id BIGINT NOT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_post (user_id, post_id),
  KEY idx_user_time (user_id, created_at)
) ENGINE=InnoDB;

-- 举报
CREATE TABLE IF NOT EXISTS forum_report (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  target_type VARCHAR(16) COMMENT 'post|comment',
  target_id BIGINT NOT NULL,
  reason VARCHAR(32) COMMENT 'false_info|attack|privacy|ad|other',
  detail VARCHAR(500),
  reporter_id BIGINT,
  status VARCHAR(16) DEFAULT 'open' COMMENT 'open|handled|dismissed',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 公司问题聚合摘要（AI summary_v1 产出）
CREATE TABLE IF NOT EXISTS company_issue_summary (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  company_id BIGINT NOT NULL,
  issue VARCHAR(64),
  mention_count INT,
  sample_post_ids VARCHAR(256),
  post_count_at_generate INT,
  generated_at DATETIME,
  KEY idx_company (company_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS match_history (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  resume_id BIGINT NOT NULL,
  job_id BIGINT NOT NULL,
  job_title VARCHAR(128),
  company_name VARCHAR(128),
  score INT COMMENT '综合匹配分 0-100',
  result_json MEDIUMTEXT COMMENT '匹配结果快照 JSON',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user (user_id),
  KEY idx_pair (resume_id, job_id)
) ENGINE=InnoDB;