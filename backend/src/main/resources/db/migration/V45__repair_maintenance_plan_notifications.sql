-- Some deployments already have migration versions newer than V40.  In that
-- case the original maintenance notification migration is considered old and
-- is not replayed, so repair the table with a new, higher migration version.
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
