CREATE TABLE IF NOT EXISTS knowledge_libraries (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'knowledge library id',
    name VARCHAR(120) NOT NULL COMMENT 'library name',
    description VARCHAR(500) NULL COMMENT 'library description',
    category VARCHAR(80) NULL COMMENT 'library category',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    created_by BIGINT NULL COMMENT 'creator user id',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'updated time',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT 'logical delete flag',
    UNIQUE KEY uk_knowledge_library_name (name),
    KEY idx_knowledge_library_status (status),
    KEY idx_knowledge_library_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='knowledge library catalog';

CREATE TABLE IF NOT EXISTS attachment_records (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'attachment id',
    file_name VARCHAR(255) NOT NULL COMMENT 'original file name',
    content_type VARCHAR(120) NULL COMMENT 'mime type',
    file_size BIGINT NOT NULL DEFAULT 0 COMMENT 'file size in bytes',
    file_url VARCHAR(500) NULL COMMENT 'stored file url',
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED/UPLOADED/DELETED',
    uploader_id BIGINT NULL COMMENT 'uploader user id',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'updated time',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT 'logical delete flag',
    KEY idx_attachment_uploader (uploader_id),
    KEY idx_attachment_status (status),
    KEY idx_attachment_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='frontend attachment record';

CREATE TABLE IF NOT EXISTS admin_operation_logs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'operation log id',
    operator_id BIGINT NULL COMMENT 'operator user id',
    operator_name VARCHAR(120) NOT NULL COMMENT 'operator display name',
    action VARCHAR(120) NOT NULL COMMENT 'operation action',
    detail VARCHAR(1000) NULL COMMENT 'operation detail',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT 'logical delete flag',
    KEY idx_admin_log_operator (operator_id),
    KEY idx_admin_log_created_at (created_at),
    KEY idx_admin_log_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='administrator operation log';

INSERT IGNORE INTO knowledge_libraries (name, description, category, status)
VALUES
    ('设备检修手册', '设备说明书、点检标准和检修规程。', '手册', 'ACTIVE'),
    ('现场经验库', '维修人员提交并通过审核的现场经验。', '经验', 'ACTIVE'),
    ('故障案例库', '历史故障现象、诊断过程和处理结果。', '案例', 'ACTIVE');
