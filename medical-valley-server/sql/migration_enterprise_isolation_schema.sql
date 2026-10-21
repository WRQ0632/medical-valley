-- 企业归属字段结构迁移：仅为既有表补充缺失的 enterprise_id 列和索引。
-- 执行前必须选择并核实目标 schema；本脚本通过 DATABASE() 定位当前 schema，不执行 USE。
-- 不按名称回填任何数据。历史记录归属必须依据可核验材料单独处理。
-- 依赖 mv_enterprise_user / mv_apply_record / mv_repair_order / mv_feedback 基础表已存在。
-- 索引按 enterprise_id 是否为首列检查，避免重复添加等价索引。

-- mv_enterprise_user.enterprise_id 列
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_enterprise_user ADD COLUMN enterprise_id BIGINT NULL',
        'SELECT 1'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_enterprise_user'
      AND COLUMN_NAME = 'enterprise_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- mv_enterprise_user.enterprise_id 索引
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_enterprise_user ADD KEY idx_mv_enterprise_user_enterprise_id (enterprise_id)',
        'SELECT 1'
    )
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_enterprise_user'
      AND COLUMN_NAME = 'enterprise_id'
      AND SEQ_IN_INDEX = 1
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- mv_apply_record.enterprise_id 列
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_apply_record ADD COLUMN enterprise_id BIGINT NULL',
        'SELECT 1'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_apply_record'
      AND COLUMN_NAME = 'enterprise_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- mv_apply_record.enterprise_id 索引
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_apply_record ADD KEY idx_mv_apply_record_enterprise_id (enterprise_id)',
        'SELECT 1'
    )
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_apply_record'
      AND COLUMN_NAME = 'enterprise_id'
      AND SEQ_IN_INDEX = 1
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- mv_repair_order.enterprise_id 列
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_repair_order ADD COLUMN enterprise_id BIGINT NULL',
        'SELECT 1'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_repair_order'
      AND COLUMN_NAME = 'enterprise_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- mv_repair_order.enterprise_id 索引
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_repair_order ADD KEY idx_mv_repair_order_enterprise_id (enterprise_id)',
        'SELECT 1'
    )
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_repair_order'
      AND COLUMN_NAME = 'enterprise_id'
      AND SEQ_IN_INDEX = 1
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- mv_feedback.enterprise_id 列
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_feedback ADD COLUMN enterprise_id BIGINT NULL',
        'SELECT 1'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_feedback'
      AND COLUMN_NAME = 'enterprise_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- mv_feedback.enterprise_id 索引
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_feedback ADD KEY idx_mv_feedback_enterprise_id (enterprise_id)',
        'SELECT 1'
    )
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_feedback'
      AND COLUMN_NAME = 'enterprise_id'
      AND SEQ_IN_INDEX = 1
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
