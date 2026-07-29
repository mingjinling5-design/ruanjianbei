-- V25 was recorded as applied on some installations while its asset columns
-- were not present. Keep this repair migration idempotent for those databases.
DELIMITER //
CREATE PROCEDURE add_devices_asset_repair_column(
    IN column_name_value VARCHAR(64),
    IN alter_sql_value TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'devices' AND COLUMN_NAME = column_name_value
    ) THEN
        SET @alter_sql = alter_sql_value;
        PREPARE stmt FROM @alter_sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
CREATE PROCEDURE add_devices_asset_repair_index(
    IN index_name_value VARCHAR(64),
    IN create_sql_value TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'devices' AND INDEX_NAME = index_name_value
    ) THEN
        SET @create_sql = create_sql_value;
        PREPARE stmt FROM @create_sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

CALL add_devices_asset_repair_column('area', 'ALTER TABLE devices ADD COLUMN area VARCHAR(120) NULL COMMENT ''所属区域'' AFTER manufacturer');
CALL add_devices_asset_repair_column('department', 'ALTER TABLE devices ADD COLUMN department VARCHAR(120) NULL COMMENT ''使用部门'' AFTER area');
CALL add_devices_asset_repair_column('running_status', 'ALTER TABLE devices ADD COLUMN running_status VARCHAR(30) NULL COMMENT ''运行状态'' AFTER department');
CALL add_devices_asset_repair_column('last_inspection_at', 'ALTER TABLE devices ADD COLUMN last_inspection_at DATE NULL COMMENT ''最近检修日期'' AFTER running_status');
CALL add_devices_asset_repair_column('next_maintenance_at', 'ALTER TABLE devices ADD COLUMN next_maintenance_at DATE NULL COMMENT ''下次保养日期'' AFTER last_inspection_at');
CALL add_devices_asset_repair_column('attachment_original_name', 'ALTER TABLE devices ADD COLUMN attachment_original_name VARCHAR(255) NULL COMMENT ''附件原始文件名'' AFTER next_maintenance_at');
CALL add_devices_asset_repair_column('attachment_url', 'ALTER TABLE devices ADD COLUMN attachment_url VARCHAR(500) NULL COMMENT ''附件访问URL'' AFTER attachment_original_name');

UPDATE devices
SET area = COALESCE(NULLIF(area, ''), manufacturer),
    running_status = COALESCE(NULLIF(running_status, ''), CASE WHEN status = 0 THEN '停用' ELSE '运行中' END)
WHERE deleted = 0;

CALL add_devices_asset_repair_index('idx_devices_area', 'CREATE INDEX idx_devices_area ON devices(area)');
CALL add_devices_asset_repair_index('idx_devices_department', 'CREATE INDEX idx_devices_department ON devices(department)');
CALL add_devices_asset_repair_index('idx_devices_running_status', 'CREATE INDEX idx_devices_running_status ON devices(running_status)');
CALL add_devices_asset_repair_index('idx_devices_next_maintenance_at', 'CREATE INDEX idx_devices_next_maintenance_at ON devices(next_maintenance_at)');

DROP PROCEDURE add_devices_asset_repair_column;
DROP PROCEDURE add_devices_asset_repair_index;
