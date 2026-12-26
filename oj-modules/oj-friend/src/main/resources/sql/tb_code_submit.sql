-- 代码提交与判题结果表（与 FriendCodeSubmit 对齐，PostgreSQL 版）
CREATE TABLE IF NOT EXISTS tb_user_submit (
  submit_id   BIGINT        NOT NULL,
  user_id     BIGINT        NOT NULL,
  question_id BIGINT        NOT NULL,
  exam_id     BIGINT        DEFAULT NULL,
  user_code   TEXT          NOT NULL,
  language    SMALLINT      NOT NULL,
  exe_message VARCHAR(1024) DEFAULT NULL,
  score       INT           NOT NULL DEFAULT 0,
  create_by   BIGINT        NOT NULL,
  create_time TIMESTAMP     NOT NULL,
  update_by   BIGINT        DEFAULT NULL,
  update_time TIMESTAMP     DEFAULT NULL,
  status      SMALLINT      NOT NULL,
  PRIMARY KEY (submit_id)
);
