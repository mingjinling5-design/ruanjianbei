-- 管理员人工复检状态与 AI 输出/人工修正的不可变留痕。
SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN review_status VARCHAR(20) NOT NULL DEFAULT ''待复检'' COMMENT ''人工复检状态'' AFTER diagnosis_source',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'review_status');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN review_comment VARCHAR(1000) NULL COMMENT ''人工复检意见'' AFTER review_status',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'review_comment');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN reviewed_by BIGINT NULL COMMENT ''人工复检人'' AFTER review_comment',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'reviewed_by');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN reviewed_at DATETIME NULL COMMENT ''人工复检时间'' AFTER reviewed_by',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'reviewed_at');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS work_order_revisions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    work_order_id BIGINT NOT NULL,
    action VARCHAR(40) NOT NULL,
    actor_id BIGINT NULL,
    actor_name VARCHAR(120) NULL,
    changed_fields JSON NOT NULL,
    before_snapshot JSON NULL,
    after_snapshot JSON NULL,
    comment VARCHAR(1000) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_work_order_revision_order_time (work_order_id, created_at),
    CONSTRAINT fk_work_order_revision_order FOREIGN KEY (work_order_id) REFERENCES work_order(id),
    CONSTRAINT fk_work_order_revision_actor FOREIGN KEY (actor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工单 AI 生成与人工复检修正留痕';
