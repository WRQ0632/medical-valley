-- 补齐企业入驻申请资料字段。先选择并核实目标 schema 后执行；不写死 USE，可重复执行。
-- 历史提交时间未知时，以记录创建时间回填，不推造申请资料内容。

SET @apply_industry_ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE mv_apply_record ADD COLUMN industry VARCHAR(64) NULL AFTER contact_phone',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_apply_record'
      AND COLUMN_NAME = 'industry'
);
PREPARE apply_industry_stmt FROM @apply_industry_ddl;
EXECUTE apply_industry_stmt;
DEALLOCATE PREPARE apply_industry_stmt;

SET @apply_scale_ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE mv_apply_record ADD COLUMN scale VARCHAR(32) NULL AFTER industry',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_apply_record'
      AND COLUMN_NAME = 'scale'
);
PREPARE apply_scale_stmt FROM @apply_scale_ddl;
EXECUTE apply_scale_stmt;
DEALLOCATE PREPARE apply_scale_stmt;

SET @apply_address_ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE mv_apply_record ADD COLUMN address VARCHAR(255) NULL AFTER scale',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_apply_record'
      AND COLUMN_NAME = 'address'
);
PREPARE apply_address_stmt FROM @apply_address_ddl;
EXECUTE apply_address_stmt;
DEALLOCATE PREPARE apply_address_stmt;

SET @apply_description_ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE mv_apply_record ADD COLUMN description VARCHAR(500) NULL AFTER address',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_apply_record'
      AND COLUMN_NAME = 'description'
);
PREPARE apply_description_stmt FROM @apply_description_ddl;
EXECUTE apply_description_stmt;
DEALLOCATE PREPARE apply_description_stmt;

SET @apply_submit_time_ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE mv_apply_record ADD COLUMN submit_time DATETIME NULL AFTER apply_date',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_apply_record'
      AND COLUMN_NAME = 'submit_time'
);
PREPARE apply_submit_time_stmt FROM @apply_submit_time_ddl;
EXECUTE apply_submit_time_stmt;
DEALLOCATE PREPARE apply_submit_time_stmt;

UPDATE mv_apply_record
SET submit_time = created_at,
    updated_at = updated_at
WHERE submit_time IS NULL;
