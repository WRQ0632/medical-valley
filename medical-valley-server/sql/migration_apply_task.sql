-- 仅在已核实的目标库执行；无固定 USE，不修改存量申请。先执行 migration_apply_material.sql。
CREATE TABLE IF NOT EXISTS mv_apply_task (
    id VARCHAR(36) PRIMARY KEY,
    owner_user_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    revision INT NOT NULL DEFAULT 0,
    payload TEXT NOT NULL,
    apply_id BIGINT NULL,
    apply_no VARCHAR(64) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY idx_task_owner (owner_user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS mv_apply_task_material (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(64) NOT NULL,
    size_bytes BIGINT NOT NULL,
    content MEDIUMBLOB NOT NULL,
    category VARCHAR(32) NOT NULL,
    recognition_status VARCHAR(32) NOT NULL,
    suggested_enterprise_name VARCHAR(255) NULL,
    KEY idx_task_material (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
