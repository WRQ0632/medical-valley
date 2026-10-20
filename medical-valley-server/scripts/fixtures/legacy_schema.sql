-- Representative pre-isolation/pre-workflow schema. Synthetic fixture, never a business backup.

-- Frozen DDL: deliberately missing migration-managed fields/tables; not a claimed historical release snapshot.

SET NAMES utf8mb4;

CREATE TABLE mv_enterprise (
    id BIGINT PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    industry VARCHAR(64) NOT NULL,
    scale_label VARCHAR(32) NOT NULL,
    scale_value INT NOT NULL,
    contact_name VARCHAR(32) NOT NULL,
    contact_phone VARCHAR(20) NOT NULL,
    status VARCHAR(16) NOT NULL,
    entry_date DATE NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_enterprise_name (name),
    KEY idx_mv_enterprise_status (status),
    KEY idx_mv_enterprise_industry (industry)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_space (
    id BIGINT PRIMARY KEY,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(128) NOT NULL,
    location VARCHAR(128) NOT NULL,
    building VARCHAR(32) NOT NULL,
    floor_no INT NOT NULL,
    area INT NOT NULL,
    capacity INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    enterprise_id BIGINT NULL,
    enterprise_name VARCHAR(128) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_space_code (code),
    KEY idx_mv_space_building (building),
    KEY idx_mv_space_status (status),
    CONSTRAINT fk_mv_space_enterprise FOREIGN KEY (enterprise_id) REFERENCES mv_enterprise (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_apply_record (
    id BIGINT PRIMARY KEY,
    apply_no VARCHAR(32) NOT NULL,
    enterprise_name VARCHAR(128) NOT NULL,
    contact_name VARCHAR(32) NOT NULL,
    contact_phone VARCHAR(20) NOT NULL,
    apply_date DATE NOT NULL,
    status VARCHAR(16) NOT NULL,
    reason VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_apply_record_no (apply_no),
    KEY idx_mv_apply_record_status (status),
    KEY idx_mv_apply_record_date (apply_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_contract (
    id BIGINT PRIMARY KEY,
    contract_no VARCHAR(32) NOT NULL,
    enterprise_id BIGINT NULL,
    enterprise_name VARCHAR(128) NOT NULL,
    contract_type VARCHAR(16) NOT NULL,
    signing_date DATE NOT NULL,
    expire_date DATE NOT NULL,
    status VARCHAR(16) NOT NULL,
    amount INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_contract_no (contract_no),
    KEY idx_mv_contract_status (status),
    KEY idx_mv_contract_type (contract_type),
    KEY idx_mv_contract_expire_date (expire_date),
    KEY idx_mv_contract_enterprise_status (enterprise_id, status),
    CONSTRAINT fk_mv_contract_enterprise FOREIGN KEY (enterprise_id) REFERENCES mv_enterprise (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_parking_space (
    id BIGINT PRIMARY KEY,
    space_no VARCHAR(32) NOT NULL,
    location VARCHAR(64) NOT NULL,
    area_code VARCHAR(8) NOT NULL,
    plate_no VARCHAR(16) NULL,
    enterprise_id BIGINT NULL,
    enterprise_name VARCHAR(128) NULL,
    owner_name VARCHAR(32) NULL,
    status VARCHAR(16) NOT NULL,
    entry_time DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_parking_space_no (space_no),
    KEY idx_mv_parking_space_area (area_code),
    KEY idx_mv_parking_space_status (status),
    CONSTRAINT fk_mv_parking_enterprise FOREIGN KEY (enterprise_id) REFERENCES mv_enterprise (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_repair_order (
    id BIGINT PRIMARY KEY,
    repair_no VARCHAR(32) NOT NULL,
    repair_type VARCHAR(16) NOT NULL,
    content VARCHAR(255) NOT NULL,
    reporter VARCHAR(32) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    submit_time DATETIME NOT NULL,
    status VARCHAR(16) NOT NULL,
    handler_name VARCHAR(32) NULL,
    progress INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_repair_order_no (repair_no),
    KEY idx_mv_repair_order_status (status),
    KEY idx_mv_repair_order_type (repair_type),
    KEY idx_mv_repair_order_submit_time (submit_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_notice (
    id BIGINT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    notice_type VARCHAR(16) NOT NULL,
    content TEXT NOT NULL,
    status VARCHAR(16) NOT NULL,
    publish_time DATETIME NOT NULL,
    publish_date DATE NOT NULL,
    publisher VARCHAR(64) NOT NULL,
    views INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_mv_notice_type (notice_type),
    KEY idx_mv_notice_status (status),
    KEY idx_mv_notice_publish_date (publish_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_admin_user (
    id BIGINT PRIMARY KEY,
    account VARCHAR(64) NOT NULL,
    login_password VARCHAR(128) NOT NULL DEFAULT 'pbkdf2$120000$4LjdJ52ZsKtGIg6Ir/Ho6w==$TkP8sTT5Fh4YPAkJGmKT0Ks1UwiImAkpU83Hu/7SpWY=',
    name VARCHAR(32) NOT NULL,
    role_code VARCHAR(16) NOT NULL,
    department VARCHAR(64) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    last_login DATETIME NULL,
    status VARCHAR(16) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_admin_user_account (account),
    KEY idx_mv_admin_user_role (role_code),
    KEY idx_mv_admin_user_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_feedback (
    id VARCHAR(32) PRIMARY KEY,
    user_name VARCHAR(32) NOT NULL,
    feedback_type VARCHAR(16) NOT NULL,
    content VARCHAR(255) NOT NULL,
    submit_time DATETIME NOT NULL,
    status VARCHAR(16) NOT NULL,
    process_time INT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_mv_feedback_type (feedback_type),
    KEY idx_mv_feedback_status (status),
    KEY idx_mv_feedback_submit_time (submit_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_dict (
    type VARCHAR(32) NOT NULL,
    code VARCHAR(32) NOT NULL,
    label VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (type, code),
    KEY idx_mv_dict_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_enterprise_user (
    id BIGINT PRIMARY KEY,
    account VARCHAR(64) NOT NULL,
    login_password VARCHAR(128) NOT NULL,
    enterprise_name VARCHAR(128) NOT NULL,
    contact_name VARCHAR(32) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'pending',
    apply_id BIGINT NULL,
    last_login DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_enterprise_user_account (account),
    KEY idx_mv_enterprise_user_status (status),
    KEY idx_mv_enterprise_user_apply_id (apply_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
