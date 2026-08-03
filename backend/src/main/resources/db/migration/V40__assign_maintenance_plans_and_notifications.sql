-- Maintenance plans can target one user or an entire maintenance team.
SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE preventive_maintenance_plans ADD COLUMN assignment_type VARCHAR(20) NOT NULL DEFAULT ''NONE'' COMMENT ''NONE/USER/TEAM'' AFTER assignee_user_id',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'preventive_maintenance_plans' AND column_name = 'assignment_type');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE preventive_maintenance_plans ADD COLUMN assignee_team_id BIGINT NULL COMMENT ''负责班组ID'' AFTER assignment_type',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'preventive_maintenance_plans' AND column_name = 'assignee_team_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

UPDATE preventive_maintenance_plans p
LEFT JOIN users u ON u.id=p.assignee_user_id AND u.deleted=0
SET p.assignment_type=CASE WHEN p.assignee_user_id IS NOT NULL THEN 'USER' ELSE 'NONE' END,
    p.assignee_team_id=CASE WHEN p.assignee_user_id IS NOT NULL THEN u.team_id ELSE NULL END
WHERE p.assignment_type IS NULL OR p.assignment_type='NONE';

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE preventive_maintenance_plans ADD KEY idx_pm_plan_assignee_team (assignee_team_id)',
    'SELECT 1') FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'preventive_maintenance_plans' AND index_name = 'idx_pm_plan_assignee_team');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE preventive_maintenance_plans ADD CONSTRAINT fk_pm_plan_assignee_team FOREIGN KEY (assignee_team_id) REFERENCES maintenance_teams(id)',
    'SELECT 1') FROM information_schema.table_constraints
    WHERE constraint_schema = DATABASE() AND table_name = 'preventive_maintenance_plans' AND constraint_name = 'fk_pm_plan_assignee_team');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS maintenance_plan_notifications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    plan_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    dedupe_key VARCHAR(180) NOT NULL,
    notification_type VARCHAR(30) NOT NULL DEFAULT 'PLAN_ASSIGNMENT',
    assignment_type VARCHAR(20) NOT NULL DEFAULT 'USER',
    work_order_id BIGINT NULL,
    title VARCHAR(180) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    read_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_pm_notification_dedupe (dedupe_key),
    KEY idx_pm_notification_user_status (user_id, status, deleted, created_at),
    KEY idx_pm_notification_plan (plan_id, created_at),
    CONSTRAINT fk_pm_notification_plan FOREIGN KEY (plan_id) REFERENCES preventive_maintenance_plans(id),
    CONSTRAINT fk_pm_notification_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_pm_notification_order FOREIGN KEY (work_order_id) REFERENCES work_order(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='维护计划账户通知';
