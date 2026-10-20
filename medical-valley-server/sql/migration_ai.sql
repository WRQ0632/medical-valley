-- 迁移脚本：AI Agent 第 1 步新增表
-- mv_model_config：模型配置（允许多行，enabled=1 唯一生效，由 ModelConfigService 保证同时只启用一条）
-- mv_ai_chat_record：AI 对话记录（user / assistant 各一条落库，供审计与多轮记忆回放）
-- 适用于已初始化的存量数据库；全新执行 mysql_bootstrap.sql 的库无需执行本脚本

-- 由连接显式选择并核实目标 schema；不切换数据库，可重复执行。

CREATE TABLE IF NOT EXISTS mv_model_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    base_url VARCHAR(255) NOT NULL,
    api_key VARCHAR(255) NOT NULL DEFAULT '',
    chat_model VARCHAR(64) NOT NULL,
    embedding_model VARCHAR(64) NULL,
    enabled TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_mv_model_config_enabled (enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS mv_ai_chat_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL,
    user_type VARCHAR(16) NOT NULL,
    user_name VARCHAR(64) NOT NULL DEFAULT '',
    role VARCHAR(16) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_mv_ai_chat_record_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
