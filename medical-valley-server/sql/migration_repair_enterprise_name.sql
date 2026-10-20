-- 迁移脚本：为 mv_repair_order 增加 enterprise_name 列
-- 背景：企业入驻端「我的报修」按 enterprise_name 过滤数据，原建表脚本缺少该列
-- 适用于已按 mysql_bootstrap.sql 初始化的存量数据库；全新初始化无需执行本脚本

-- 由连接显式选择并核实目标 schema；列和索引分别补齐，支持部分迁移后重试。
SET @repair_name_ddl = (
    SELECT IF(COUNT(*)=0,
        'ALTER TABLE mv_repair_order ADD COLUMN enterprise_name VARCHAR(128) NULL AFTER progress',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='mv_repair_order' AND COLUMN_NAME='enterprise_name'
);
PREPARE repair_name_stmt FROM @repair_name_ddl;
EXECUTE repair_name_stmt;
DEALLOCATE PREPARE repair_name_stmt;

SET @repair_name_index_ddl = (
    SELECT IF(COUNT(*)=0,
        'ALTER TABLE mv_repair_order ADD KEY idx_mv_repair_order_enterprise_name (enterprise_name)',
        'SELECT 1')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='mv_repair_order'
      AND COLUMN_NAME='enterprise_name' AND SEQ_IN_INDEX=1
);
PREPARE repair_name_index_stmt FROM @repair_name_index_ddl;
EXECUTE repair_name_index_stmt;
DEALLOCATE PREPARE repair_name_index_stmt;
