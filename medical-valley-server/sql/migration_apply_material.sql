-- 入驻申请补充材料表。新装库已包含此表；存量库升级时执行一次即可。
-- 不使用申请外键：与 mv_repair_submission 同一考虑，申请记录调整不得级联删除已传材料。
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
