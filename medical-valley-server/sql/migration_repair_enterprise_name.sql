-- 迁移脚本：为 mv_repair_order 增加 enterprise_name 列
-- 背景：企业入驻端「我的报修」按 enterprise_name 过滤数据，原建表脚本缺少该列
-- 适用于已按 mysql_bootstrap.sql 初始化的存量数据库；全新初始化无需执行本脚本

USE medical_valley;

ALTER TABLE mv_repair_order
    ADD COLUMN enterprise_name VARCHAR(128) NULL AFTER progress,
    ADD KEY idx_mv_repair_order_enterprise_name (enterprise_name);
