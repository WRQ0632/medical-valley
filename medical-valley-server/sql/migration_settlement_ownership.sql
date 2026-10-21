-- 企业身份核验与提交账号归属。先选择目标数据库；幂等、无自动名称回填。
-- 历史关联默认未核验，管理员核实后才可启用；不要将名称匹配视为身份凭证。

SET @ownership_ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE mv_enterprise_user ADD COLUMN enterprise_verified BOOLEAN NOT NULL DEFAULT FALSE', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mv_enterprise_user' AND COLUMN_NAME = 'enterprise_verified');
PREPARE ownership_stmt FROM @ownership_ddl;
EXECUTE ownership_stmt;
DEALLOCATE PREPARE ownership_stmt;

SET @ownership_ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE mv_apply_record ADD COLUMN owner_user_id BIGINT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mv_apply_record' AND COLUMN_NAME = 'owner_user_id');
PREPARE ownership_stmt FROM @ownership_ddl;
EXECUTE ownership_stmt;
DEALLOCATE PREPARE ownership_stmt;

SET @ownership_ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE mv_repair_order ADD COLUMN owner_user_id BIGINT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mv_repair_order' AND COLUMN_NAME = 'owner_user_id');
PREPARE ownership_stmt FROM @ownership_ddl;
EXECUTE ownership_stmt;
DEALLOCATE PREPARE ownership_stmt;

SET @ownership_ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE mv_feedback ADD COLUMN owner_user_id BIGINT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mv_feedback' AND COLUMN_NAME = 'owner_user_id');
PREPARE ownership_stmt FROM @ownership_ddl;
EXECUTE ownership_stmt;
DEALLOCATE PREPARE ownership_stmt;

-- 列可能已由旧部署手工补齐；单独检查首列等价索引，重复执行不漏补/重复建索引。
SET @ownership_index_ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE mv_apply_record ADD KEY idx_mv_apply_record_owner (owner_user_id)', 'SELECT 1')
    FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'mv_apply_record' AND COLUMN_NAME = 'owner_user_id' AND SEQ_IN_INDEX = 1);
PREPARE ownership_index_stmt FROM @ownership_index_ddl;
EXECUTE ownership_index_stmt;
DEALLOCATE PREPARE ownership_index_stmt;

-- 列可能已由旧部署手工补齐；单独检查首列等价索引，重复执行不漏补/重复建索引。
SET @ownership_index_ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE mv_repair_order ADD KEY idx_mv_repair_order_owner (owner_user_id)', 'SELECT 1')
    FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'mv_repair_order' AND COLUMN_NAME = 'owner_user_id' AND SEQ_IN_INDEX = 1);
PREPARE ownership_index_stmt FROM @ownership_index_ddl;
EXECUTE ownership_index_stmt;
DEALLOCATE PREPARE ownership_index_stmt;

-- 列可能已由旧部署手工补齐；单独检查首列等价索引，重复执行不漏补/重复建索引。
SET @ownership_index_ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE mv_feedback ADD KEY idx_mv_feedback_owner (owner_user_id)', 'SELECT 1')
    FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'mv_feedback' AND COLUMN_NAME = 'owner_user_id' AND SEQ_IN_INDEX = 1);
PREPARE ownership_index_stmt FROM @ownership_index_ddl;
EXECUTE ownership_index_stmt;
DEALLOCATE PREPARE ownership_index_stmt;
