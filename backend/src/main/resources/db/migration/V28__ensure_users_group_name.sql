SET @column_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'group_name'
);

SET @sql := IF(
    @column_exists = 0,
    'ALTER TABLE users ADD COLUMN group_name VARCHAR(120) NULL COMMENT ''User group'' AFTER email',
    'SELECT 1'
);

PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE users
SET group_name = CASE
    WHEN username = 'admin' THEN 'System Administrators'
    WHEN username = 'auditor' THEN 'Review Team'
    WHEN username = 'worker' THEN 'Maintenance Team'
    ELSE 'Default Group'
END
WHERE group_name IS NULL
  AND deleted = 0;
