-- 使用已核实的当前schema；只补结构，不回填历史时间和事件。

SET @repair_timing_ddl = (
 SELECT IF(COUNT(*)=0, 'ALTER TABLE mv_repair_order ADD COLUMN received_at DATETIME(6) NULL', 'SELECT 1')
 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='mv_repair_order' AND COLUMN_NAME='received_at'
);
PREPARE repair_timing_stmt FROM @repair_timing_ddl;
EXECUTE repair_timing_stmt;
DEALLOCATE PREPARE repair_timing_stmt;

SET @repair_timing_ddl = (
 SELECT IF(COUNT(*)=0, 'ALTER TABLE mv_repair_order ADD COLUMN first_processed_at DATETIME(6) NULL', 'SELECT 1')
 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='mv_repair_order' AND COLUMN_NAME='first_processed_at'
);
PREPARE repair_timing_stmt FROM @repair_timing_ddl;
EXECUTE repair_timing_stmt;
DEALLOCATE PREPARE repair_timing_stmt;

SET @repair_timing_ddl = (
 SELECT IF(COUNT(*)=0, 'ALTER TABLE mv_repair_order ADD COLUMN completed_at DATETIME(6) NULL', 'SELECT 1')
 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='mv_repair_order' AND COLUMN_NAME='completed_at'
);
PREPARE repair_timing_stmt FROM @repair_timing_ddl;
EXECUTE repair_timing_stmt;
DEALLOCATE PREPARE repair_timing_stmt;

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
