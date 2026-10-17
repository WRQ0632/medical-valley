-- 企业助手可恢复会话列表与 Agent 卡片事件。
-- 先由 mysql 客户端选定目标 schema 后执行本文件；不固定 USE，不读取或回填旧会话。
-- 依赖 mv_ai_chat_record 已存在；需要时先执行 migration_ai.sql。
-- 旧 mv_ai_chat_record 行缺少可验证的外部会话 ID/账号 owner，保留原样。

SET @mv_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'mv_ai_chat_record' AND column_name = 'owner_user_id') > 0,
    'SELECT 1',
    'ALTER TABLE mv_ai_chat_record ADD COLUMN owner_user_id BIGINT NULL'
);
PREPARE mv_migration_stmt FROM @mv_sql;
EXECUTE mv_migration_stmt;
DEALLOCATE PREPARE mv_migration_stmt;

SET @mv_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'mv_ai_chat_record' AND column_name = 'external_session_id') > 0,
    'SELECT 1',
    'ALTER TABLE mv_ai_chat_record ADD COLUMN external_session_id CHAR(36) NULL'
);
PREPARE mv_migration_stmt FROM @mv_sql;
EXECUTE mv_migration_stmt;
DEALLOCATE PREPARE mv_migration_stmt;

SET @mv_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'mv_ai_chat_record' AND column_name = 'event_type') > 0,
    'SELECT 1',
    'ALTER TABLE mv_ai_chat_record ADD COLUMN event_type VARCHAR(32) NULL'
);
PREPARE mv_migration_stmt FROM @mv_sql;
EXECUTE mv_migration_stmt;
DEALLOCATE PREPARE mv_migration_stmt;

SET @mv_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'mv_ai_chat_record' AND column_name = 'event_id') > 0,
    'SELECT 1',
    'ALTER TABLE mv_ai_chat_record ADD COLUMN event_id CHAR(36) NULL'
);
PREPARE mv_migration_stmt FROM @mv_sql;
EXECUTE mv_migration_stmt;
DEALLOCATE PREPARE mv_migration_stmt;

SET @mv_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'mv_ai_chat_record' AND column_name = 'event_payload') > 0,
    'SELECT 1',
    'ALTER TABLE mv_ai_chat_record ADD COLUMN event_payload MEDIUMTEXT NULL'
);
PREPARE mv_migration_stmt FROM @mv_sql;
EXECUTE mv_migration_stmt;
DEALLOCATE PREPARE mv_migration_stmt;

SET @mv_sql = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'mv_ai_chat_record'
       AND index_name = 'idx_mv_ai_chat_record_owner_external') > 0,
    'SELECT 1',
    'ALTER TABLE mv_ai_chat_record ADD KEY idx_mv_ai_chat_record_owner_external (owner_user_id, external_session_id, id)'
);
PREPARE mv_migration_stmt FROM @mv_sql;
EXECUTE mv_migration_stmt;
DEALLOCATE PREPARE mv_migration_stmt;

CREATE TABLE IF NOT EXISTS mv_ai_conversation (
    session_id CHAR(36) NOT NULL PRIMARY KEY,
    owner_user_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    preview VARCHAR(240) NOT NULL DEFAULT '',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_mv_ai_conversation_owner_updated (owner_user_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
