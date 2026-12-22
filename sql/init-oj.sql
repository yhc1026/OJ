-- OJ 判题系统 oj 库初始化脚本
-- 由实体类反推生成，字段与 MyBatis-Plus 映射保持一致

-- C 端用户表
CREATE TABLE IF NOT EXISTS tb_user (
  user_id      BIGINT       NOT NULL COMMENT '用户id',
  nick_name    VARCHAR(64)  DEFAULT NULL COMMENT '昵称',
  gender       TINYINT      DEFAULT 0 COMMENT '性别 0-未知 1-男 2-女',
  phone        VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  password     VARCHAR(100) DEFAULT NULL COMMENT '密码',
  email        VARCHAR(64)  DEFAULT NULL COMMENT '邮箱',
  wechat       VARCHAR(64)  DEFAULT NULL COMMENT '微信',
  school       VARCHAR(64)  DEFAULT NULL COMMENT '学校',
  introduction VARCHAR(512) DEFAULT NULL COMMENT '简介',
  head_image   VARCHAR(512) DEFAULT NULL COMMENT '头像',
  status       TINYINT      DEFAULT 1 COMMENT '状态 0-禁用 1-正常',
  create_by    BIGINT       DEFAULT NULL,
  create_time  DATETIME     DEFAULT NULL,
  update_by    BIGINT       DEFAULT NULL,
  update_time  DATETIME     DEFAULT NULL,
  PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='C端用户表';

-- 题目表
CREATE TABLE IF NOT EXISTS tb_question (
  question_id     BIGINT UNSIGNED NOT NULL COMMENT '题目id',
  title           VARCHAR(128)    NOT NULL COMMENT '标题',
  difficulty      TINYINT         NOT NULL COMMENT '难度',
  time_limit      INT             DEFAULT NULL COMMENT '时间限制',
  space_limit     INT             DEFAULT NULL COMMENT '空间限制',
  content         TEXT            NOT NULL COMMENT '题目内容',
  question_case   TEXT            NOT NULL COMMENT '测试用例',
  default_code    VARCHAR(1024)   NOT NULL COMMENT '默认代码块',
  main_method     VARCHAR(256)    NOT NULL COMMENT 'main方法',
  expected_result VARCHAR(1024)   DEFAULT NULL COMMENT '期望输出',
  create_by       BIGINT UNSIGNED DEFAULT NULL,
  create_time     DATETIME        DEFAULT NULL,
  update_by       BIGINT UNSIGNED DEFAULT NULL,
  update_time     DATETIME        DEFAULT NULL,
  PRIMARY KEY (question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目表';

-- 考试表
CREATE TABLE IF NOT EXISTS tb_exam (
  exam_id     BIGINT      NOT NULL COMMENT '考试id',
  title       VARCHAR(128) NOT NULL COMMENT '标题',
  start_time  DATETIME    DEFAULT NULL,
  end_time    DATETIME    DEFAULT NULL,
  status      TINYINT     DEFAULT NULL,
  create_by   BIGINT      DEFAULT NULL,
  create_time DATETIME    DEFAULT NULL,
  update_by   BIGINT      DEFAULT NULL,
  update_time DATETIME    DEFAULT NULL,
  PRIMARY KEY (exam_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试表';

-- 考试-题目关联表
CREATE TABLE IF NOT EXISTS tb_exam_question (
  exam_question_id BIGINT NOT NULL,
  question_id      BIGINT NOT NULL,
  exam_id          BIGINT NOT NULL,
  question_order   INT    DEFAULT NULL,
  create_by        BIGINT DEFAULT NULL,
  create_time      DATETIME DEFAULT NULL,
  update_by        BIGINT DEFAULT NULL,
  update_time      DATETIME DEFAULT NULL,
  PRIMARY KEY (exam_question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试-题目关联表';

-- 用户-考试关联表
CREATE TABLE IF NOT EXISTS tb_user_exam (
  user_exam_id BIGINT NOT NULL,
  user_id      BIGINT NOT NULL,
  exam_id      BIGINT NOT NULL,
  score        INT    DEFAULT NULL COMMENT '得分',
  exam_rank    INT    DEFAULT NULL COMMENT '排名',
  create_by    BIGINT DEFAULT NULL,
  create_time  DATETIME DEFAULT NULL,
  update_by    BIGINT DEFAULT NULL,
  update_time  DATETIME DEFAULT NULL,
  PRIMARY KEY (user_exam_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户-考试关联表';

-- 管理端用户表
CREATE TABLE IF NOT EXISTS tb_sys_user (
  user_id      BIGINT UNSIGNED NOT NULL COMMENT '用户id',
  user_account VARCHAR(32)  DEFAULT NULL COMMENT '用户账号',
  password     VARCHAR(100) DEFAULT NULL COMMENT '用户密码',
  nick_name    VARCHAR(32)  DEFAULT NULL COMMENT '昵称',
  create_by    BIGINT       NOT NULL COMMENT '创建用户',
  create_time  DATETIME     NOT NULL COMMENT '创建时间',
  update_by    BIGINT       DEFAULT NULL COMMENT '更新用户',
  update_time  DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (user_id),
  UNIQUE KEY uk_user_account (user_account)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理端用户表';

-- 示例测试表
CREATE TABLE IF NOT EXISTS tb_test (
  test_id BIGINT UNSIGNED NOT NULL,
  title   TEXT NOT NULL,
  content TEXT NOT NULL,
  PRIMARY KEY (test_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='示例测试表';

-- 代码提交与判题结果表
CREATE TABLE IF NOT EXISTS tb_user_submit (
  submit_id    BIGINT       NOT NULL COMMENT '提交id',
  user_id      BIGINT       NOT NULL,
  question_id  BIGINT       NOT NULL,
  exam_id      BIGINT       DEFAULT NULL COMMENT '考试id，可为空',
  user_code    TEXT         NOT NULL,
  language     TINYINT      NOT NULL COMMENT '0=Java',
  exe_message  VARCHAR(1024) DEFAULT NULL COMMENT '执行/判题信息',
  score        INT          NOT NULL DEFAULT 0,
  create_by    BIGINT       NOT NULL,
  create_time  DATETIME     NOT NULL,
  update_by    BIGINT       DEFAULT NULL,
  update_time  DATETIME     DEFAULT NULL,
  status       TINYINT      NOT NULL COMMENT '0通过 1失败 2中间态',
  PRIMARY KEY (submit_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='代码提交与判题结果表';

-- 判题 MQ 消费日志表
CREATE TABLE IF NOT EXISTS tb_judge_mq_consume_log (
  message_id     VARCHAR(64) NOT NULL,
  submit_id      BIGINT      DEFAULT NULL,
  consume_status INT         DEFAULT NULL COMMENT '0-开始 1-成功 2-失败',
  last_error     VARCHAR(500) DEFAULT NULL,
  create_time    DATETIME    DEFAULT NULL,
  update_time    DATETIME    DEFAULT NULL,
  PRIMARY KEY (message_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='判题MQ消费日志表';
