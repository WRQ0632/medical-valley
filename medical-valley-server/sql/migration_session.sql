-- 迁移脚本：新增登录会话表 mv_session
-- 背景：会话由内存（ConcurrentHashMap）改为 MySQL 持久化，服务重启后登录态不失效
-- 适用于已初始化的存量数据库；全新执行 mysql_bootstrap.sql 的库无需执行本脚本

-- 由连接显式选择并核实目标 schema；不切换数据库，可重复执行。

CREATE TABLE IF NOT EXISTS mv_session (
    token VARCHAR(64) PRIMARY KEY,
    user_type VARCHAR(16) NOT NULL,
    user_id BIGINT NULL,
    payload TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at DATETIME NOT NULL,
    KEY idx_mv_session_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
