-- OJ 判题系统 oj 库初始化脚本（PostgreSQL 版）
-- 由实体类反推生成，字段与 MyBatis-Plus 映射保持一致
-- 说明：主键由 MyBatis-Plus IdType.ASSIGN_ID 雪花算法在应用侧生成，故不设自增序列。

-- C 端用户表
CREATE TABLE IF NOT EXISTS tb_user (
  user_id      BIGINT       NOT NULL,
  nick_name    VARCHAR(64)  DEFAULT NULL,
  gender       SMALLINT     DEFAULT 0,
  phone        VARCHAR(20)  DEFAULT NULL,
  password     VARCHAR(100) DEFAULT NULL,
  email        VARCHAR(64)  DEFAULT NULL,
  wechat       VARCHAR(64)  DEFAULT NULL,
  school       VARCHAR(64)  DEFAULT NULL,
  introduction VARCHAR(512) DEFAULT NULL,
  head_image   VARCHAR(512) DEFAULT NULL,
  status       SMALLINT     DEFAULT 1,
  create_by    BIGINT       DEFAULT NULL,
  create_time  TIMESTAMP    DEFAULT NULL,
  update_by    BIGINT       DEFAULT NULL,
  update_time  TIMESTAMP    DEFAULT NULL,
  PRIMARY KEY (user_id)
);

-- 题目表
CREATE TABLE IF NOT EXISTS tb_question (
  question_id     BIGINT         NOT NULL,
  title           VARCHAR(128)   NOT NULL,
  difficulty      SMALLINT       NOT NULL,
  time_limit      INT            DEFAULT NULL,
  space_limit     INT            DEFAULT NULL,
  content         TEXT           NOT NULL,
  question_case   TEXT           NOT NULL,
  default_code    VARCHAR(1024)  NOT NULL,
  main_method     VARCHAR(256)   NOT NULL,
  expected_result VARCHAR(1024)  DEFAULT NULL,
  create_by       BIGINT         DEFAULT NULL,
  create_time     TIMESTAMP      DEFAULT NULL,
  update_by       BIGINT         DEFAULT NULL,
  update_time     TIMESTAMP      DEFAULT NULL,
  PRIMARY KEY (question_id)
);

-- 考试表
CREATE TABLE IF NOT EXISTS tb_exam (
  exam_id     BIGINT       NOT NULL,
  title       VARCHAR(128) NOT NULL,
  start_time  TIMESTAMP    DEFAULT NULL,
  end_time    TIMESTAMP    DEFAULT NULL,
  status      SMALLINT     DEFAULT NULL,
  create_by   BIGINT       DEFAULT NULL,
  create_time TIMESTAMP    DEFAULT NULL,
  update_by   BIGINT       DEFAULT NULL,
  update_time TIMESTAMP    DEFAULT NULL,
  PRIMARY KEY (exam_id)
);

-- 考试-题目关联表
CREATE TABLE IF NOT EXISTS tb_exam_question (
  exam_question_id BIGINT NOT NULL,
  question_id      BIGINT NOT NULL,
  exam_id          BIGINT NOT NULL,
  question_order   INT    DEFAULT NULL,
  create_by        BIGINT DEFAULT NULL,
  create_time      TIMESTAMP DEFAULT NULL,
  update_by        BIGINT DEFAULT NULL,
  update_time      TIMESTAMP DEFAULT NULL,
  PRIMARY KEY (exam_question_id)
);

-- 用户-考试关联表
CREATE TABLE IF NOT EXISTS tb_user_exam (
  user_exam_id BIGINT NOT NULL,
  user_id      BIGINT NOT NULL,
  exam_id      BIGINT NOT NULL,
  score        INT    DEFAULT NULL,
  exam_rank    INT    DEFAULT NULL,
  create_by    BIGINT DEFAULT NULL,
  create_time  TIMESTAMP DEFAULT NULL,
  update_by    BIGINT DEFAULT NULL,
  update_time  TIMESTAMP DEFAULT NULL,
  PRIMARY KEY (user_exam_id)
);

-- 管理端用户表
CREATE TABLE IF NOT EXISTS tb_sys_user (
  user_id      BIGINT      NOT NULL,
  user_account VARCHAR(32) DEFAULT NULL,
  password     VARCHAR(100) DEFAULT NULL,
  nick_name    VARCHAR(32) DEFAULT NULL,
  create_by    BIGINT      NOT NULL,
  create_time  TIMESTAMP   NOT NULL,
  update_by    BIGINT      DEFAULT NULL,
  update_time  TIMESTAMP   DEFAULT NULL,
  PRIMARY KEY (user_id),
  CONSTRAINT uk_user_account UNIQUE (user_account)
);

-- 示例测试表
CREATE TABLE IF NOT EXISTS tb_test (
  test_id BIGINT NOT NULL,
  title   TEXT NOT NULL,
  content TEXT NOT NULL,
  PRIMARY KEY (test_id)
);

-- 代码提交与判题结果表
CREATE TABLE IF NOT EXISTS tb_user_submit (
  submit_id    BIGINT        NOT NULL,
  user_id      BIGINT        NOT NULL,
  question_id  BIGINT        NOT NULL,
  exam_id      BIGINT        DEFAULT NULL,
  user_code    TEXT          NOT NULL,
  language     SMALLINT      NOT NULL,
  exe_message  VARCHAR(1024) DEFAULT NULL,
  score        INT           NOT NULL DEFAULT 0,
  create_by    BIGINT        NOT NULL,
  create_time  TIMESTAMP     NOT NULL,
  update_by    BIGINT        DEFAULT NULL,
  update_time  TIMESTAMP     DEFAULT NULL,
  status       SMALLINT      NOT NULL,
  PRIMARY KEY (submit_id)
);

-- 判题 MQ 消费日志表
CREATE TABLE IF NOT EXISTS tb_judge_mq_consume_log (
  message_id     VARCHAR(64) NOT NULL,
  submit_id      BIGINT      DEFAULT NULL,
  consume_status INT         DEFAULT NULL,
  last_error     VARCHAR(500) DEFAULT NULL,
  create_time    TIMESTAMP   DEFAULT NULL,
  update_time    TIMESTAMP   DEFAULT NULL,
  PRIMARY KEY (message_id)
);
