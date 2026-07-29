CREATE TABLE IF NOT EXISTS maintenance_teams (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    team_code VARCHAR(32) NOT NULL,
    team_name VARCHAR(120) NOT NULL,
    specialty VARCHAR(120) NULL,
    description VARCHAR(500) NULL,
    team_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_maintenance_team_code (team_code),
    UNIQUE KEY uk_maintenance_team_name (team_name),
    KEY idx_maintenance_team_status (team_status, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='维修班组';

INSERT IGNORE INTO maintenance_teams(team_code, team_name, specialty, description) VALUES
('MECHANICAL', '机修班组', '机械设备', '负责泵、风机、轴承和传动机构检修'),
('ELECTRICAL', '电气班组', '电气设备', '负责配电柜、电机、变压器和电气安全作业'),
('INSTRUMENT', '仪控班组', '仪表与控制', '负责传感器、仪表、PLC 与控制回路'),
('GENERAL', '综合检修班组', '综合检修', '负责跨专业协同和综合性检修任务');

INSERT IGNORE INTO maintenance_teams(team_code, team_name, specialty, description)
SELECT CONCAT('LEGACY_', UPPER(SUBSTRING(MD5(existing.group_name), 1, 12))),
       existing.group_name, '综合检修', '由现有维修人员分组自动迁移'
FROM (
    SELECT DISTINCT TRIM(u.group_name) AS group_name
    FROM users u
    JOIN user_roles ur ON ur.user_id=u.id
    JOIN roles r ON r.id=ur.role_id AND r.role_code='USER'
    WHERE u.deleted=0 AND u.group_name IS NOT NULL AND TRIM(u.group_name)<>''
      AND u.group_name NOT IN ('未分组', '平台管理组', '知识审核组')
) existing;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE users ADD COLUMN team_id BIGINT NULL COMMENT ''所属维修班组ID'' AFTER group_name',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'team_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE users ADD KEY idx_users_team (team_id)',
    'SELECT 1') FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'users' AND index_name = 'idx_users_team');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE users ADD CONSTRAINT fk_users_maintenance_team FOREIGN KEY (team_id) REFERENCES maintenance_teams(id)',
    'SELECT 1') FROM information_schema.table_constraints
    WHERE constraint_schema = DATABASE() AND table_name = 'users' AND constraint_name = 'fk_users_maintenance_team');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

UPDATE users u
JOIN maintenance_teams t ON t.team_name=TRIM(u.group_name) AND t.deleted=0
SET u.team_id=t.id
WHERE u.deleted=0 AND u.team_id IS NULL;
