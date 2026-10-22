-- 无固定USE。仅加结构，存量名单由负责人另行核定。
DROP PROCEDURE IF EXISTS mv_add_password_change_required;
DELIMITER //
CREATE PROCEDURE mv_add_password_change_required()
BEGIN
  -- MySQL DDL非整体事务：异常后核对已完成列，再修正定义重跑，不清标记。
  DECLARE n INT DEFAULT 0;
  DECLARE good INT DEFAULT 0;
  SELECT COUNT(*), COALESCE(SUM(DATA_TYPE='tinyint' AND IS_NULLABLE='NO' AND COLUMN_DEFAULT='0'),0)
    INTO n, good FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='mv_admin_user' AND COLUMN_NAME='password_change_required';
  IF n=0 THEN
    ALTER TABLE mv_admin_user ADD COLUMN password_change_required TINYINT(1) NOT NULL DEFAULT 0;
  ELSEIF good<>1 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='incompatible admin password_change_required';
  END IF;
  SELECT COUNT(*), COALESCE(SUM(DATA_TYPE='tinyint' AND IS_NULLABLE='NO' AND COLUMN_DEFAULT='0'),0)
    INTO n, good FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='mv_enterprise_user' AND COLUMN_NAME='password_change_required';
  IF n=0 THEN
    ALTER TABLE mv_enterprise_user ADD COLUMN password_change_required TINYINT(1) NOT NULL DEFAULT 0;
  ELSEIF good<>1 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='incompatible enterprise password_change_required';
  END IF;
END//
DELIMITER ;
CALL mv_add_password_change_required();
DROP PROCEDURE mv_add_password_change_required;
