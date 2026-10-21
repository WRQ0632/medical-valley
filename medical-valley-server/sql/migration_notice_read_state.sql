-- 园区用户公告已读状态。新装库已包含此表；存量库升级时执行一次即可。
-- 用户或公告删除时级联清理，不修改任何现有公告或用户数据。
CREATE TABLE IF NOT EXISTS mv_notice_read_state (
    user_id BIGINT NOT NULL,
    notice_id BIGINT NOT NULL,
    read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, notice_id),
    KEY idx_mv_notice_read_notice (notice_id),
    CONSTRAINT fk_mv_notice_read_user FOREIGN KEY (user_id) REFERENCES mv_admin_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_mv_notice_read_notice FOREIGN KEY (notice_id) REFERENCES mv_notice (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
