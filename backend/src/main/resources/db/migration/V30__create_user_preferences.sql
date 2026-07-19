CREATE TABLE IF NOT EXISTS user_preferences (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'preference id',
    user_id BIGINT NOT NULL COMMENT 'user id',
    announcement_enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT 'receive system announcements',
    work_order_enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT 'receive work-order notifications',
    maintenance_enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT 'receive maintenance notifications',
    email_enabled TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'enable email delivery',
    quiet_hours_enabled TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'enable quiet hours',
    quiet_start VARCHAR(5) NOT NULL DEFAULT '22:00' COMMENT 'quiet period start HH:mm',
    quiet_end VARCHAR(5) NOT NULL DEFAULT '07:00' COMMENT 'quiet period end HH:mm',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'updated time',
    UNIQUE KEY uk_user_preference_user (user_id),
    CONSTRAINT fk_user_preference_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='per-user notification preferences';
