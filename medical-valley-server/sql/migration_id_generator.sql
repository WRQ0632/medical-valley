-- 迁移脚本：新增 ID 发号器表 mv_id_generator
-- 背景：应用层取号由 SELECT MAX(id)+1 改为发号器（行锁 + LAST_INSERT_ID），消除并发主键冲突风险
-- 适用于已初始化的存量数据库；全新执行 mysql_bootstrap.sql 的库无需执行本脚本

-- 由连接显式选择并核实目标 schema；不切换数据库，可重复执行。

CREATE TABLE IF NOT EXISTS mv_id_generator (
    name VARCHAR(64) PRIMARY KEY,
    value BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 初始值与存量数据的最大ID对齐；若发号器落后（如迁移后又有旧代码写入），取较大者自愈
INSERT INTO mv_id_generator (name, value)
SELECT 'notice', COALESCE(MAX(id), 0) FROM mv_notice
UNION ALL SELECT 'admin', COALESCE(MAX(id), 0) FROM mv_admin_user
UNION ALL SELECT 'apply', COALESCE(MAX(id), 0) FROM mv_apply_record
UNION ALL SELECT 'repair', COALESCE(MAX(id), 0) FROM mv_repair_order
UNION ALL SELECT 'space', COALESCE(MAX(id), 0) FROM mv_space
UNION ALL SELECT 'enterprise', COALESCE(MAX(id), 0) FROM mv_enterprise
UNION ALL SELECT 'contract', COALESCE(MAX(id), 0) FROM mv_contract
UNION ALL SELECT 'parking', COALESCE(MAX(id), 0) FROM mv_parking_space
UNION ALL SELECT 'feedback', COALESCE(MAX(CAST(RIGHT(id, 4) AS UNSIGNED)), 0) FROM mv_feedback
UNION ALL SELECT 'enterprise_user', COALESCE(MAX(id), 0) FROM mv_enterprise_user
ON DUPLICATE KEY UPDATE value = GREATEST(value, VALUES(value));
