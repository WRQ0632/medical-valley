-- 在已完成此前迁移的实际目标库执行；不删除业务记录，可重复执行。
SET @repair_ddl = (SELECT IF(COUNT(*)=0,'ALTER TABLE mv_repair_order ADD COLUMN revision BIGINT NOT NULL DEFAULT 0','SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='mv_repair_order' AND COLUMN_NAME='revision');
PREPARE repair_stmt FROM @repair_ddl;
EXECUTE repair_stmt;
DEALLOCATE PREPARE repair_stmt;

-- 不使用工单外键：工单删除后仍保留首次提交凭证，重试不得重新建单。
CREATE TABLE IF NOT EXISTS mv_repair_submission (
 user_type VARCHAR(16) NOT NULL,
 user_id BIGINT NOT NULL,
 request_id CHAR(36) NOT NULL,
 request_hash CHAR(64) NOT NULL,
 response_json JSON NOT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 PRIMARY KEY(user_type,user_id,request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
