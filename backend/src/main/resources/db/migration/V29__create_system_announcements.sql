CREATE TABLE IF NOT EXISTS system_announcements (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'announcement id',
    title VARCHAR(120) NOT NULL COMMENT 'announcement title',
    content VARCHAR(4000) NOT NULL COMMENT 'announcement content',
    category VARCHAR(30) NOT NULL DEFAULT 'NOTICE' COMMENT 'NOTICE/MAINTENANCE/POLICY/SECURITY',
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM' COMMENT 'LOW/MEDIUM/HIGH/URGENT',
    audience VARCHAR(20) NOT NULL DEFAULT 'ALL' COMMENT 'ALL/USER/ADMIN',
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/WITHDRAWN',
    publisher_id BIGINT NOT NULL COMMENT 'publisher user id',
    publisher_name VARCHAR(80) NOT NULL COMMENT 'publisher display name',
    published_at DATETIME NULL COMMENT 'published time',
    expires_at DATETIME NULL COMMENT 'expiration time',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'updated time',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT 'logical delete flag',
    KEY idx_announcement_status_published (status, published_at),
    KEY idx_announcement_audience (audience),
    KEY idx_announcement_expires_at (expires_at),
    KEY idx_announcement_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='system announcements';

CREATE TABLE IF NOT EXISTS announcement_receipts (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'receipt id',
    announcement_id BIGINT NOT NULL COMMENT 'announcement id',
    user_id BIGINT NOT NULL COMMENT 'reader user id',
    read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'read time',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    UNIQUE KEY uk_announcement_receipt (announcement_id, user_id),
    KEY idx_announcement_receipt_user (user_id, read_at),
    CONSTRAINT fk_receipt_announcement FOREIGN KEY (announcement_id) REFERENCES system_announcements(id),
    CONSTRAINT fk_receipt_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='per-user announcement read receipts';

CREATE TABLE IF NOT EXISTS system_settings (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'setting id',
    setting_key VARCHAR(80) NOT NULL COMMENT 'stable setting key',
    setting_value VARCHAR(1000) NOT NULL COMMENT 'serialized setting value',
    value_type VARCHAR(20) NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT/BOOLEAN/NUMBER',
    category VARCHAR(30) NOT NULL DEFAULT 'BASIC' COMMENT 'setting category',
    updated_by BIGINT NOT NULL COMMENT 'last operator user id',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'updated time',
    UNIQUE KEY uk_system_setting_key (setting_key),
    KEY idx_system_setting_category (category),
    CONSTRAINT fk_system_setting_user FOREIGN KEY (updated_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='global system settings';
