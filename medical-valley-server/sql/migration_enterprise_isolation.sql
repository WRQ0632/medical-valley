-- 历史迁移脚本：企业端数据按 enterprise_id 隔离。
-- 本脚本包含按企业名称回填 enterprise_id 的旧行为；名称匹配不等于可信归属。
-- 仅补结构时使用 migration_enterprise_isolation_schema.sql，不要为补列/索引而运行本脚本。
-- 背景：历史版本企业端曾按 enterprise_name 字符串匹配过滤，企业改名可能导致数据断联。
--      本脚本为 mv_enterprise_user / mv_apply_record / mv_repair_order / mv_feedback
--      增加 enterprise_id 列（BIGINT NULL + 索引），并按企业名称匹配存量数据回填。
--      匹配不上 mv_enterprise.name 的历史数据保留 NULL。当前服务端企业端查询使用
--      已核验账号对应的 enterprise_id 与本人 owner_user_id，不再按企业名称回退授权。
-- 适用于已初始化的存量数据库；全新执行 mysql_bootstrap.sql 的库无需执行本脚本
-- 历史脚本固定 medical_valley；执行前必须核实目标 schema 与数据回填影响。

USE medical_valley;

-- ==================== 加列（幂等） ====================

-- 为 mv_enterprise_user 表添加 enterprise_id 列。
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_enterprise_user ADD COLUMN enterprise_id BIGINT NULL AFTER enterprise_name, ADD KEY idx_mv_enterprise_user_enterprise_id (enterprise_id)',
        'SELECT 1'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'medical_valley'
      AND TABLE_NAME = 'mv_enterprise_user'
      AND COLUMN_NAME = 'enterprise_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 为 mv_apply_record 表添加 enterprise_id 列。
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_apply_record ADD COLUMN enterprise_id BIGINT NULL AFTER enterprise_name, ADD KEY idx_mv_apply_record_enterprise_id (enterprise_id)',
        'SELECT 1'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'medical_valley'
      AND TABLE_NAME = 'mv_apply_record'
      AND COLUMN_NAME = 'enterprise_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 为 mv_repair_order 表添加 enterprise_id 列。
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_repair_order ADD COLUMN enterprise_id BIGINT NULL AFTER enterprise_name, ADD KEY idx_mv_repair_order_enterprise_id (enterprise_id)',
        'SELECT 1'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'medical_valley'
      AND TABLE_NAME = 'mv_repair_order'
      AND COLUMN_NAME = 'enterprise_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 为 mv_feedback 表添加 enterprise_id 列。
SET @sql := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_feedback ADD COLUMN enterprise_id BIGINT NULL AFTER user_name, ADD KEY idx_mv_feedback_enterprise_id (enterprise_id)',
        'SELECT 1'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'medical_valley'
      AND TABLE_NAME = 'mv_feedback'
      AND COLUMN_NAME = 'enterprise_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==================== 存量数据回填（按企业名称匹配，匹配不上保留 NULL） ====================

UPDATE mv_enterprise_user u
JOIN mv_enterprise e ON e.name = u.enterprise_name
SET u.enterprise_id = e.id
WHERE u.enterprise_id IS NULL;

UPDATE mv_apply_record a
JOIN mv_enterprise e ON e.name = a.enterprise_name
SET a.enterprise_id = e.id
WHERE a.enterprise_id IS NULL;

UPDATE mv_repair_order r
JOIN mv_enterprise e ON e.name = r.enterprise_name
SET r.enterprise_id = e.id
WHERE r.enterprise_id IS NULL;

-- 反馈表以 user_name 记录企业名称（企业端反馈人以企业名提交）
UPDATE mv_feedback f
JOIN mv_enterprise e ON e.name = f.user_name
SET f.enterprise_id = e.id
WHERE f.enterprise_id IS NULL;
