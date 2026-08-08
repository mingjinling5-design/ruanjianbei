-- Older databases may already record V40 as applied even though its
-- assignment columns were not present.  Restore the columns independently so
-- scheduled maintenance execution and team notifications can run safely.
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
LEFT JOIN users u ON u.id = p.assignee_user_id AND u.deleted = 0
SET p.assignment_type = CASE WHEN p.assignee_user_id IS NOT NULL THEN 'USER' ELSE 'NONE' END,
    p.assignee_team_id = CASE WHEN p.assignee_user_id IS NOT NULL THEN u.team_id ELSE NULL END
WHERE p.assignment_type IS NULL OR p.assignment_type = 'NONE';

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
