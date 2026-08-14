-- 企业入驻用户表
CREATE TABLE mv_enterprise_user (
    id BIGINT PRIMARY KEY,
    account VARCHAR(64) NOT NULL,
    login_password VARCHAR(128) NOT NULL,
    enterprise_name VARCHAR(128) NOT NULL,
    enterprise_id BIGINT NULL,
    contact_name VARCHAR(32) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'pending',
    apply_id BIGINT NULL,
    last_login DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_enterprise_user_account (account),
    KEY idx_mv_enterprise_user_enterprise_id (enterprise_id),
    KEY idx_mv_enterprise_user_status (status),
    KEY idx_mv_enterprise_user_apply_id (apply_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
