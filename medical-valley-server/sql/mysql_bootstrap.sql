SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS mv_apply_task_material;
DROP TABLE IF EXISTS mv_apply_task;
DROP TABLE IF EXISTS mv_knowledge_chunk;
DROP TABLE IF EXISTS mv_knowledge_document;

DROP TABLE IF EXISTS mv_dict;
DROP TABLE IF EXISTS mv_repair_submission;
DROP TABLE IF EXISTS mv_enterprise_verification_audit;
DROP TABLE IF EXISTS mv_enterprise_user;
DROP TABLE IF EXISTS mv_ai_chat_record;
DROP TABLE IF EXISTS mv_ai_conversation;
DROP TABLE IF EXISTS mv_model_config;
DROP TABLE IF EXISTS mv_feedback;
DROP TABLE IF EXISTS mv_notice_read_state;
DROP TABLE IF EXISTS mv_admin_user;
DROP TABLE IF EXISTS mv_notice;
DROP TABLE IF EXISTS mv_repair_event;
DROP TABLE IF EXISTS mv_repair_order;
DROP TABLE IF EXISTS mv_parking_space;
DROP TABLE IF EXISTS mv_contract;
DROP TABLE IF EXISTS mv_apply_material;
DROP TABLE IF EXISTS mv_apply_record;
DROP TABLE IF EXISTS mv_space;
DROP TABLE IF EXISTS mv_enterprise;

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
    owner_user_id BIGINT NULL,
    KEY idx_mv_apply_record_owner (owner_user_id),
    id BIGINT PRIMARY KEY,
    apply_no VARCHAR(32) NOT NULL,
    enterprise_name VARCHAR(128) NOT NULL,
    enterprise_id BIGINT NULL,
    contact_name VARCHAR(32) NOT NULL,
    contact_phone VARCHAR(20) NOT NULL,
    industry VARCHAR(64) NULL,
    scale VARCHAR(32) NULL,
    address VARCHAR(255) NULL,
    description VARCHAR(500) NULL,
    apply_date DATE NOT NULL,
    submit_time DATETIME NULL,
    status VARCHAR(16) NOT NULL,
    reason VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_apply_record_no (apply_no),
    KEY idx_mv_apply_record_enterprise_id (enterprise_id),
    KEY idx_mv_apply_record_status (status),
    KEY idx_mv_apply_record_date (apply_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 入驻申请补充材料（与 migration_apply_material.sql 同结构；不使用申请外键，申请调整不得级联删除已传材料）
CREATE TABLE IF NOT EXISTS mv_apply_material (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apply_id BIGINT NOT NULL,
    owner_user_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(64) NOT NULL,
    size_bytes BIGINT NOT NULL,
    content MEDIUMBLOB NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_apply_id (apply_id),
    KEY idx_owner_user_id (owner_user_id)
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
    received_at DATETIME(6) NULL,
    first_processed_at DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    revision BIGINT NOT NULL DEFAULT 0,
    owner_user_id BIGINT NULL,
    KEY idx_mv_repair_order_owner (owner_user_id),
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
    enterprise_name VARCHAR(128) NULL,
    enterprise_id BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_repair_order_no (repair_no),
    KEY idx_mv_repair_order_status (status),
    KEY idx_mv_repair_order_type (repair_type),
    KEY idx_mv_repair_order_submit_time (submit_time),
    KEY idx_mv_repair_order_enterprise_name (enterprise_name),
    KEY idx_mv_repair_order_enterprise_id (enterprise_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS mv_repair_event (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    repair_id BIGINT NOT NULL,
    revision BIGINT NOT NULL,
    action VARCHAR(16) NOT NULL,
    from_status VARCHAR(16) NULL,
    status VARCHAR(16) NOT NULL,
    from_handler VARCHAR(32) NULL,
    handler_name VARCHAR(32) NULL,
    from_progress INT NULL,
    progress INT NOT NULL,
    actor_name VARCHAR(64) NULL,
    occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_repair_event_revision (repair_id, revision),
    CONSTRAINT fk_repair_event_order FOREIGN KEY (repair_id) REFERENCES mv_repair_order(id) ON DELETE CASCADE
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
    password_change_required TINYINT(1) NOT NULL DEFAULT 0,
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

CREATE TABLE mv_notice_read_state (
    user_id BIGINT NOT NULL,
    notice_id BIGINT NOT NULL,
    read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, notice_id),
    KEY idx_mv_notice_read_notice (notice_id),
    CONSTRAINT fk_mv_notice_read_user FOREIGN KEY (user_id) REFERENCES mv_admin_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_mv_notice_read_notice FOREIGN KEY (notice_id) REFERENCES mv_notice (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE mv_feedback (
    owner_user_id BIGINT NULL,
    KEY idx_mv_feedback_owner (owner_user_id),
    id VARCHAR(32) PRIMARY KEY,
    user_name VARCHAR(32) NOT NULL,
    enterprise_id BIGINT NULL,
    feedback_type VARCHAR(16) NOT NULL,
    content VARCHAR(255) NOT NULL,
    submit_time DATETIME NOT NULL,
    status VARCHAR(16) NOT NULL,
    process_time INT NULL,
    reply_content VARCHAR(1000) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_mv_feedback_enterprise_id (enterprise_id),
    KEY idx_mv_feedback_type (feedback_type),
    KEY idx_mv_feedback_status (status),
    KEY idx_mv_feedback_submit_time (submit_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO mv_enterprise (
    id, name, industry, scale_label, scale_value, contact_name, contact_phone, status, entry_date
)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 60
)
SELECT
    n,
    CONCAT(
        ELT((n MOD 10) + 1, '华润', '康瑞', '诺华', '中科', '蓝海', '瑞康', '天佑', '恒瑞', '金域', '微医'),
        ELT(((n * 3) MOD 10) + 1, '医药', '医疗', '生物', '健康', '智联', '检验', '器械', '信息', '研发', '科技'),
        LPAD(n, 3, '0')
    ),
    ELT((n MOD 8) + 1, '生物医药', '医疗器械', '医疗信息化', '健康管理', '医学检验', '医药研发', '智慧医疗', '康养服务'),
    ELT((n MOD 4) + 1, '50人以下', '50-200人', '200-500人', '500人以上'),
    ELT((n MOD 4) + 1, 1, 2, 3, 4),
    CONCAT(ELT((n MOD 12) + 1, '张', '李', '王', '刘', '陈', '赵', '周', '吴', '孙', '郑', '钱', '冯'), ELT(((n * 5) MOD 6) + 1, '经理', '总监', '总', '主任', '主管', '负责人')),
    CONCAT('13', LPAD(100000000 + n * 3791, 9, '0')),
    ELT((n MOD 10) + 1, 'active', 'active', 'active', 'active', 'active', 'pending', 'active', 'active', 'expired', 'pending'),
    DATE_SUB(CURDATE(), INTERVAL (n * 11) DAY)
FROM seq;

INSERT INTO mv_space (
    id, code, name, location, building, floor_no, area, capacity, status, enterprise_id, enterprise_name
)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 120
)
SELECT
    base.n,
    CONCAT('SP', LPAD(base.n, 4, '0')),
    CASE
        WHEN base.building = '综合楼' AND MOD(base.n, 5) = 0 THEN CONCAT('会议中心', ELT((base.n MOD 4) + 1, 'A厅', 'B厅', 'C厅', '多功能厅'))
        WHEN base.building = '综合楼' AND MOD(base.n, 7) = 0 THEN CONCAT('活动中心', LPAD(base.n, 2, '0'))
        ELSE CONCAT(base.building, base.floor_no, '层', LPAD((base.room_no), 3, '0'), '室')
    END,
    CASE
        WHEN base.building = '综合楼' AND MOD(base.n, 5) = 0 THEN CONCAT(base.building, ' ', base.floor_no, '层 ', ELT((base.n MOD 4) + 1, 'A厅', 'B厅', 'C厅', '多功能厅'))
        WHEN base.building = '综合楼' AND MOD(base.n, 7) = 0 THEN CONCAT(base.building, ' ', base.floor_no, '层 活动中心')
        ELSE CONCAT(base.building, ' ', base.floor_no, '层 ', LPAD(base.room_no, 3, '0'), '室')
    END,
    base.building,
    base.floor_no,
    80 + MOD(base.n * 17, 420),
    12 + MOD(base.n * 7, 190),
    base.space_status,
    CASE WHEN base.space_status IN ('reserved', 'in-use') THEN ent.id ELSE NULL END,
    CASE WHEN base.space_status IN ('reserved', 'in-use') THEN ent.name ELSE NULL END
FROM (
    SELECT
        n,
        ELT((n MOD 3) + 1, 'A栋', 'B栋', '综合楼') AS building,
        (n MOD 6) + 1 AS floor_no,
        100 + MOD(n * 13, 20) AS room_no,
        ELT((n MOD 8) + 1, 'available', 'available', 'reserved', 'in-use', 'available', 'maintenance', 'reserved', 'in-use') AS space_status,
        ((n - 1) MOD 60) + 1 AS enterprise_ref
    FROM seq
) base
LEFT JOIN mv_enterprise ent ON ent.id = base.enterprise_ref;

INSERT INTO mv_apply_record (
    id, apply_no, enterprise_name, enterprise_id, contact_name, contact_phone,
    industry, scale, apply_date, submit_time, status, reason
)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 80
)
SELECT
    n,
    CONCAT('SQ', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL MOD(n * 3, 90) DAY), '%Y%m'), LPAD(n, 4, '0')),
    ent.name,
    ent.id,
    ent.contact_name,
    ent.contact_phone,
    ent.industry,
    ent.scale_label,
    DATE_SUB(CURDATE(), INTERVAL MOD(n * 3, 90) DAY),
    DATE_SUB(CURDATE(), INTERVAL MOD(n * 3, 90) DAY) + INTERVAL MOD(n * 7, 540) + 540 MINUTE,
    ELT((n MOD 10) + 1, 'pending', 'processing', 'approved', 'approved', 'pending', 'rejected', 'processing', 'approved', 'pending', 'approved'),
    CASE
        WHEN MOD(n, 10) = 5 THEN '资质材料不完整'
        WHEN MOD(n, 12) = 0 THEN '场地需求与现有资源不匹配'
        ELSE NULL
    END
FROM seq
JOIN mv_enterprise ent ON ent.id = ((n - 1) MOD 60) + 1;

INSERT INTO mv_contract (
    id, contract_no, enterprise_id, enterprise_name, contract_type, signing_date, expire_date, status, amount
)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 90
)
SELECT
    n,
    CONCAT('CT-', YEAR(CURDATE()), '-', LPAD(n, 4, '0')),
    ent.id,
    ent.name,
    ELT((n MOD 4) + 1, 'lease', 'service', 'management', 'other'),
    -- 签订日期散布在过去 12 个月内；到期日按三组分布：已过期 / 未来 30 天内（临期）/ 远期
    CASE MOD(n, 3)
        WHEN 0 THEN DATE_SUB(CURDATE(), INTERVAL (200 + MOD(n * 13, 160)) DAY)
        WHEN 1 THEN DATE_SUB(CURDATE(), INTERVAL (180 + MOD(n * 13, 180)) DAY)
        ELSE DATE_SUB(CURDATE(), INTERVAL MOD(n * 29, 300) DAY)
    END,
    CASE MOD(n, 3)
        WHEN 0 THEN DATE_SUB(CURDATE(), INTERVAL (10 + MOD(n * 7, 170)) DAY)
        WHEN 1 THEN DATE_ADD(CURDATE(), INTERVAL (2 + MOD(n * 7, 27)) DAY)
        ELSE DATE_ADD(CURDATE(), INTERVAL (60 + MOD(n * 37, 300)) DAY)
    END,
    -- 种子统一置 active，expired / expiring 由启动时的状态流转定时任务按到期日收敛
    'active',
    180000 + MOD(n * 97123, 1380000)
FROM seq
JOIN mv_enterprise ent ON ent.id = ((n - 1) MOD 60) + 1;

INSERT INTO mv_parking_space (
    id, space_no, location, area_code, plate_no, enterprise_id, enterprise_name, owner_name, status, entry_time
)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 180
)
SELECT
    base.n,
    CONCAT(base.area_code, LPAD(base.slot_no, 3, '0')),
    CONCAT(base.area_code, '区-', base.level_no, '层-', LPAD(base.slot_no, 3, '0')),
    base.area_code,
    CASE WHEN base.parking_status = 'occupied' THEN CONCAT('京', CHAR(65 + MOD(base.n, 20)), '·', LPAD(10000 + MOD(base.n * 233, 90000), 5, '0')) ELSE NULL END,
    CASE WHEN base.parking_status = 'occupied' AND MOD(base.n, 5) <> 0 THEN ent.id ELSE NULL END,
    CASE WHEN base.parking_status = 'occupied' AND MOD(base.n, 5) <> 0 THEN ent.name ELSE NULL END,
    CASE
        WHEN base.parking_status = 'occupied' AND MOD(base.n, 5) <> 0 THEN ent.contact_name
        WHEN base.parking_status = 'occupied' THEN '临时车辆'
        ELSE NULL
    END,
    base.parking_status,
    CASE WHEN base.parking_status = 'occupied' THEN DATE_SUB(NOW(), INTERVAL MOD(base.n * 5, 72) HOUR) ELSE NULL END
FROM (
    SELECT
        n,
        ELT((n MOD 4) + 1, 'A', 'B', 'C', 'D') AS area_code,
        (n MOD 3) + 1 AS level_no,
        n AS slot_no,
        ELT((n MOD 10) + 1, 'occupied', 'occupied', 'occupied', 'idle', 'reserved', 'occupied', 'idle', 'occupied', 'reserved', 'idle') AS parking_status,
        ((n - 1) MOD 60) + 1 AS enterprise_ref
    FROM seq
) base
LEFT JOIN mv_enterprise ent ON ent.id = base.enterprise_ref;

INSERT INTO mv_repair_order (
    id, repair_no, repair_type, content, reporter, phone, submit_time, status, handler_name, progress
)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 100
)
SELECT
    n,
    CONCAT('BX', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL MOD(n, 28) DAY), '%Y%m%d'), LPAD(n, 4, '0')),
    ELT((n MOD 4) + 1, 'water', 'ac', 'fire', 'access'),
    CONCAT(
        ELT((n MOD 6) + 1, '园区主楼', '综合楼', '地下车库', 'A栋办公区', 'B栋实验区', '公共区域'),
        ELT(((n * 3) MOD 6) + 1, '供水异常，需要现场排查', '空调制冷效果差', '消防设备告警，需要检修', '门禁刷卡异常', '线路老化，存在安全隐患', '设备噪音过大，影响办公')
    ),
    CONCAT(ELT((n MOD 10) + 1, '张', '李', '王', '刘', '陈', '赵', '周', '吴', '孙', '郑'), ELT(((n * 5) MOD 5) + 1, '先生', '女士', '经理', '主管', '老师')),
    CONCAT('13', LPAD(200000000 + n * 4517, 9, '0')),
    -- pending/processing 的提交时间控制在 48h 内，避免超时定时任务一跑全部转 timeout；
    -- completed/timeout 散布在近四周
    CASE
        WHEN MOD(n, 10) IN (0, 1, 3, 4, 7, 9) THEN DATE_SUB(NOW(), INTERVAL MOD(n * 37, 40) HOUR)
        ELSE DATE_SUB(NOW(), INTERVAL (3 + MOD(n * 11, 25)) DAY)
    END,
    ELT((n MOD 10) + 1, 'pending', 'processing', 'completed', 'pending', 'processing', 'completed', 'timeout', 'processing', 'completed', 'pending'),
    CASE WHEN MOD(n, 10) IN (1, 4, 7) THEN NULL ELSE ELT((n MOD 6) + 1, '王师傅', '李师傅', '张师傅', '赵师傅', '陈师傅', '刘师傅') END,
    ELT((n MOD 10) + 1, 0, 35, 100, 0, 65, 100, 0, 80, 100, 10)
FROM seq;

INSERT INTO mv_notice (
    id, title, notice_type, content, status, publish_time, publish_date, publisher, views
)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 36
)
SELECT
    n,
    CONCAT(
        ELT((n MOD 6) + 1, '园区服务公告', '安全管理通知', '系统维护公告', '企业活动邀约', '政策申报提醒', '物业服务提示'),
        ' ',
        DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL FLOOR((n - 1) * 12 / 7) DAY), '%m月%d日')
    ),
    ELT((n MOD 4) + 1, 'park', 'activity', 'system', 'tips'),
    CONCAT(
        '第', n, '期公告：',
        ELT((n MOD 5) + 1, '请各企业及时查看并做好相关安排。', '本次活动名额有限，请尽快报名。', '请在规定时间窗口内完成系统操作。', '园区将持续优化企业服务能力。', '如有问题请联系园区运营中心。')
    ),
    ELT((n MOD 8) + 1, 'published', 'published', 'published', 'published', 'draft', 'published', 'offline', 'published'),
    -- 发布日期相对当天散布在近两个月（约每 1.7 天一条），最近一周内有数条
    DATE_ADD(DATE_SUB(CURDATE(), INTERVAL FLOOR((n - 1) * 12 / 7) DAY), INTERVAL 9 HOUR),
    DATE_SUB(CURDATE(), INTERVAL FLOOR((n - 1) * 12 / 7) DAY),
    ELT((n MOD 4) + 1, '园区管理处', '园区运营部', '技术支持部', '物业服务部'),
    120 + MOD(n * 137, 3500)
FROM seq;

INSERT INTO mv_admin_user (
    id, account, login_password, name, role_code, department, phone, last_login, status
)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 18
)
SELECT
    n,
    CONCAT('admin', LPAD(n, 3, '0')),
    'pbkdf2$120000$4LjdJ52ZsKtGIg6Ir/Ho6w==$TkP8sTT5Fh4YPAkJGmKT0Ks1UwiImAkpU83Hu/7SpWY=',
    CONCAT(ELT((n MOD 12) + 1, '张', '李', '王', '刘', '陈', '赵', '周', '吴', '孙', '郑', '钱', '冯'), ELT(((n * 5) MOD 8) + 1, '明', '华', '芳', '强', '静', '伟', '敏', '涛')),
    ELT((n MOD 6) + 1, 'super', 'park', 'park', 'property', 'property', 'park'),
    ELT((n MOD 5) + 1, '园区运营中心', '物业管理处', '安保部', '财务部', '企业服务部'),
    CONCAT('13', LPAD(300000000 + n * 6119, 9, '0')),
    DATE_SUB(NOW(), INTERVAL n * 7 HOUR),
    ELT((n MOD 8) + 1, 'enabled', 'enabled', 'enabled', 'enabled', 'disabled', 'enabled', 'enabled', 'disabled')
FROM seq;

INSERT INTO mv_feedback (
    id, user_name, feedback_type, content, submit_time, status, process_time
)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 100
)
SELECT
    CONCAT('FB', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL MOD(n, 28) DAY), '%Y%m%d'), LPAD(n, 4, '0')),
    CONCAT(ELT((n MOD 10) + 1, '张', '李', '王', '刘', '陈', '赵', '周', '吴', '孙', '郑'), ELT(((n * 7) MOD 5) + 1, '先生', '女士', '经理', '主管', '老师')),
    ELT((n MOD 4) + 1, 'facility', 'service', 'feature', 'other'),
    CONCAT(
        ELT((n MOD 6) + 1, '建议增加休息区座椅。', '希望优化停车管理流程。', '建议上线更多线上服务能力。', '物业服务响应速度需要提升。', '园区活动通知希望更及时。', '公共区域导视系统建议优化。'),
        ' 编号 ',
        n
    ),
    DATE_SUB(NOW(), INTERVAL n * 7 HOUR),
    ELT((n MOD 10) + 1, 'pending', 'processing', 'replied', 'closed', 'replied', 'processing', 'pending', 'closed', 'replied', 'processing'),
    ELT((n MOD 10) + 1, 0, 12, 24, 48, 36, 18, 0, 72, 30, 20)
FROM seq;

-- ID 发号器表：替代 SELECT MAX(id)+1 的应用层取号，行锁 + LAST_INSERT_ID 保证并发安全
CREATE TABLE mv_id_generator (
    name VARCHAR(64) PRIMARY KEY,
    value BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 发号器初始值与种子数据的最大ID对齐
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
UNION ALL SELECT 'enterprise_user', 0;

-- 登录会话表：会话持久化到 MySQL，服务重启后登录态不失效；过期会话由应用读写时顺带清理
CREATE TABLE mv_session (
    token VARCHAR(64) PRIMARY KEY,
    user_type VARCHAR(16) NOT NULL,
    user_id BIGINT NULL,
    payload TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at DATETIME NOT NULL,
    KEY idx_mv_session_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- AI 模型配置表：base_url / api_key / chat_model / embedding_model 入库，交付时换模型不改代码
-- 允许多行配置，enabled=1 唯一生效（同时只启用一条由后端 ModelConfigService 保证）
CREATE TABLE mv_model_config (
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

-- AI 对话记录表：user / assistant 各一条落库，供审计与多轮记忆回放
CREATE TABLE mv_ai_chat_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL,
    user_type VARCHAR(16) NOT NULL,
    user_name VARCHAR(64) NOT NULL DEFAULT '',
    role VARCHAR(16) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    owner_user_id BIGINT NULL,
    external_session_id CHAR(36) NULL,
    event_type VARCHAR(32) NULL,
    event_id CHAR(36) NULL,
    event_payload MEDIUMTEXT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_mv_ai_chat_record_session (session_id),
    KEY idx_mv_ai_chat_record_owner_external (owner_user_id, external_session_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 企业端可恢复会话索引；所有会话按登录账号 owner_user_id 隔离
CREATE TABLE mv_ai_conversation (
    session_id CHAR(36) NOT NULL PRIMARY KEY,
    owner_user_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    preview VARCHAR(240) NOT NULL DEFAULT '',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_mv_ai_conversation_owner_updated (owner_user_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 数据字典表：统一管理系统中的状态、类型等枚举值
-- 注意：本表以 (type, code) 复合主键为准；optimization_v2.sql 曾给出另一版带
-- id/status/审计字段的结构，后端仅查询 type/code/label/sort_order 四列，该版已废弃
CREATE TABLE mv_dict (
    type VARCHAR(32) NOT NULL,
    code VARCHAR(32) NOT NULL,
    label VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (type, code),
    KEY idx_mv_dict_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 入驻申请状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('apply_status', 'pending', '待审核', 1),
('apply_status', 'processing', '审核中', 2),
('apply_status', 'approved', '已通过', 3),
('apply_status', 'rejected', '已拒绝', 4);

-- 场地状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('space_status', 'available', '可用', 1),
('space_status', 'reserved', '已预留', 2),
('space_status', 'in-use', '使用中', 3),
('space_status', 'maintenance', '维护中', 4);

-- 合同状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('contract_status', 'active', '生效中', 1),
('contract_status', 'expiring', '即将到期', 2),
('contract_status', 'expired', '已到期', 3);

-- 合同类型
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('contract_type', 'lease', '租赁合同', 1),
('contract_type', 'service', '服务合同', 2),
('contract_type', 'management', '管理合同', 3),
('contract_type', 'other', '其他', 4);

-- 报修类型
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('repair_type', 'water', '水电维修', 1),
('repair_type', 'ac', '空调维修', 2),
('repair_type', 'fire', '消防维修', 3),
('repair_type', 'access', '门禁维修', 4);

-- 报修状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('repair_status', 'pending', '待处理', 1),
('repair_status', 'processing', '处理中', 2),
('repair_status', 'completed', '已完成', 3),
('repair_status', 'timeout', '已超时', 4);

-- 公告状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('notice_status', 'published', '已发布', 1),
('notice_status', 'draft', '草稿', 2),
('notice_status', 'offline', '已下线', 3);

-- 公告类型
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('notice_type', 'park', '园区通知', 1),
('notice_type', 'activity', '活动公告', 2),
('notice_type', 'system', '系统公告', 3),
('notice_type', 'tips', '温馨提示', 4);

-- 反馈状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('feedback_status', 'pending', '待处理', 1),
('feedback_status', 'processing', '处理中', 2),
('feedback_status', 'replied', '已回复', 3),
('feedback_status', 'closed', '已关闭', 4);

-- 反馈类型
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('feedback_type', 'facility', '设施建议', 1),
('feedback_type', 'service', '服务投诉', 2),
('feedback_type', 'feature', '功能建议', 3),
('feedback_type', 'other', '其他', 4);

-- 车位状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('parking_status', 'occupied', '已占用', 1),
('parking_status', 'idle', '空闲', 2),
('parking_status', 'reserved', '已预留', 3);

-- 企业状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('enterprise_status', 'active', '正常', 1),
('enterprise_status', 'pending', '待入驻', 2),
('enterprise_status', 'expired', '已到期', 3);

-- 企业规模（对应 mv_enterprise.scale_value 1-4）
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('enterprise_scale', 'small', '50人以下', 1),
('enterprise_scale', 'medium', '50-200人', 2),
('enterprise_scale', 'large', '200-500人', 3),
('enterprise_scale', 'xlarge', '500人以上', 4);

-- 管理员角色（对应 mv_admin_user.role_code）
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('admin_role', 'super', '超级管理员', 1),
('admin_role', 'park', '园区管理员', 2),
('admin_role', 'property', '物业管理员', 3);

-- 管理员状态（对应 mv_admin_user.status）
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('admin_status', 'enabled', '启用', 1),
('admin_status', 'disabled', '禁用', 2);

-- 企业入驻用户表：企业端登录账号，与入驻申请（apply_id）和企业（enterprise_id）关联
CREATE TABLE mv_enterprise_user (
    enterprise_verified BOOLEAN NOT NULL DEFAULT FALSE,
    verification_revision BIGINT NOT NULL DEFAULT 0,
    id BIGINT PRIMARY KEY,
    account VARCHAR(64) NOT NULL,
    password_change_required TINYINT(1) NOT NULL DEFAULT 0,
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

SET FOREIGN_KEY_CHECKS = 1;

-- 园区知识库（文档原件、版本元数据及解析片段）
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

CREATE TABLE IF NOT EXISTS mv_enterprise_verification_audit (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 user_id BIGINT NOT NULL,
 account VARCHAR(64) NOT NULL,
 actor_id BIGINT NOT NULL,
 actor_name VARCHAR(32) NOT NULL,
 source VARCHAR(16) NOT NULL,
 apply_id BIGINT NULL,
 action VARCHAR(16) NOT NULL,
 before_enterprise_id BIGINT NULL,
 after_enterprise_id BIGINT NULL,
 before_verified BOOLEAN NOT NULL,
 after_verified BOOLEAN NOT NULL,
 evidence VARCHAR(1000) NOT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 KEY idx_verification_audit_user (user_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 不使用工单外键：工单删除后仍保留首次提交凭证，重试不得重新建单。
CREATE TABLE IF NOT EXISTS mv_repair_submission (
 user_type VARCHAR(16) NOT NULL,
 user_id BIGINT NOT NULL,
 request_id CHAR(36) NOT NULL,
 request_hash CHAR(64) NOT NULL,
 response_json JSON NOT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 PRIMARY KEY(user_type,user_id,request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 企业助手办理草稿（独立账号归属）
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

-- 仅全新临时库演示种子；存量账号不得按用户名或哈希推断。
UPDATE mv_admin_user SET password_change_required = 1;
