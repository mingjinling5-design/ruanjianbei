DELIMITER //

CREATE PROCEDURE add_users_permission_column_if_missing(
    IN column_name_value VARCHAR(64),
    IN alter_sql_value TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'users'
          AND COLUMN_NAME = column_name_value
    ) THEN
        SET @alter_sql = alter_sql_value;
        PREPARE stmt FROM @alter_sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

CALL add_users_permission_column_if_missing('group_name', 'ALTER TABLE users ADD COLUMN group_name VARCHAR(120) NULL COMMENT ''用户分组'' AFTER email');

UPDATE users u
LEFT JOIN user_roles ur ON ur.user_id = u.id
LEFT JOIN roles r ON r.id = ur.role_id
SET u.group_name = CASE
    WHEN r.role_code = 'ADMINISTRATOR' THEN '平台管理组'
    WHEN r.role_code = 'REVIEWER' THEN '知识审核组'
    WHEN r.role_code = 'USER' THEN '维修班组'
    ELSE '未分组'
END
WHERE u.deleted = 0
  AND (u.group_name IS NULL OR u.group_name = '');

DROP PROCEDURE add_users_permission_column_if_missing;
