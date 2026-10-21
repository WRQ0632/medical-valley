-- 在目标数据库执行；不删除或覆盖存量业务数据，可重复执行。
CREATE TABLE IF NOT EXISTS mv_knowledge_document (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(128) NOT NULL,
    category VARCHAR(64) NOT NULL,
    version VARCHAR(32) NOT NULL,
    visibility VARCHAR(16) NOT NULL DEFAULT 'public',
    status VARCHAR(16) NOT NULL DEFAULT 'draft',
    filename VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    original_file MEDIUMBLOB NOT NULL,
    chunk_count INT NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    active_title VARCHAR(128) GENERATED ALWAYS AS (IF(status = 'published', title, NULL)) STORED,
    UNIQUE KEY uk_knowledge_active_version (active_title, visibility),
    KEY idx_knowledge_status_visibility (status, visibility)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS mv_knowledge_chunk (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    document_id BIGINT NOT NULL,
    ordinal INT NOT NULL,
    location VARCHAR(128) NOT NULL,
    content TEXT NOT NULL,
    UNIQUE KEY uk_knowledge_chunk_ordinal (document_id, ordinal),
    CONSTRAINT fk_knowledge_chunk_document FOREIGN KEY (document_id)
        REFERENCES mv_knowledge_document(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
