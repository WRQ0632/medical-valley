-- 先连接正确目标库。审计只追加，不按名称自动核验历史账号。
SET @verification_ddl = (SELECT IF(COUNT(*)=0,'ALTER TABLE mv_enterprise_user ADD COLUMN verification_revision BIGINT NOT NULL DEFAULT 0','SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='mv_enterprise_user' AND COLUMN_NAME='verification_revision');
PREPARE verification_stmt FROM @verification_ddl;
EXECUTE verification_stmt;
DEALLOCATE PREPARE verification_stmt;

CREATE TABLE IF NOT EXISTS mv_enterprise_verification_audit (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 user_id BIGINT NOT NULL,
 account VARCHAR(64) NOT NULL,
 actor_id BIGINT NOT NULL,
 actor_name VARCHAR(32) NOT NULL,
 source VARCHAR(16) NOT NULL,
 apply_id BIGINT NULL,
 action VARCHAR(16) NOT NULL,
 before_enterprise_id BIGINT NULL,
 after_enterprise_id BIGINT NULL,
 before_verified BOOLEAN NOT NULL,
 after_verified BOOLEAN NOT NULL,
 evidence VARCHAR(1000) NOT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 KEY idx_verification_audit_user (user_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
