-- 为反馈添加独立的园区回复正文；存量回复为空，不从原始反馈内容推造。
-- 先连接并核实目标数据库后执行。本脚本使用当前连接的 schema，不写死业务库名，可重复执行。

SET @feedback_reply_ddl = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE mv_feedback ADD COLUMN reply_content VARCHAR(1000) NULL AFTER process_time',
        'SELECT 1'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mv_feedback'
      AND COLUMN_NAME = 'reply_content'
);
PREPARE feedback_reply_stmt FROM @feedback_reply_ddl;
EXECUTE feedback_reply_stmt;
DEALLOCATE PREPARE feedback_reply_stmt;
