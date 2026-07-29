-- schema.sql is also used to initialize local databases, so these additions must
-- tolerate a schema that already contains some or all of the V33 fields.
SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN assigned_user_id BIGINT NULL COMMENT ''当前责任人用户ID'' AFTER contact_email',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'assigned_user_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN assigned_team VARCHAR(120) NULL COMMENT ''当前责任班组'' AFTER assigned_user_id',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'assigned_team');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN accepted_at DATETIME NULL COMMENT ''接单时间'' AFTER assigned_team',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'accepted_at');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN planned_start_at DATETIME NULL COMMENT ''计划开始时间'' AFTER accepted_at',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'planned_start_at');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN due_at DATETIME NULL COMMENT ''SLA截止时间'' AFTER planned_start_at',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'due_at');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN paused_at DATETIME NULL COMMENT ''暂停时间'' AFTER due_at',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'paused_at');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD COLUMN pause_reason VARCHAR(500) NULL COMMENT ''暂停原因'' AFTER paused_at',
    'SELECT 1') FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND column_name = 'pause_reason');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD KEY idx_work_order_assigned_user (assigned_user_id)',
    'SELECT 1') FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND index_name = 'idx_work_order_assigned_user');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD KEY idx_work_order_due_at (due_at)',
    'SELECT 1') FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'work_order' AND index_name = 'idx_work_order_due_at');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE work_order ADD CONSTRAINT fk_work_order_assigned_user FOREIGN KEY (assigned_user_id) REFERENCES users(id)',
    'SELECT 1') FROM information_schema.table_constraints
    WHERE constraint_schema = DATABASE() AND table_name = 'work_order' AND constraint_name = 'fk_work_order_assigned_user');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS device_measurements (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    device_id BIGINT NOT NULL,
    metric_code VARCHAR(64) NOT NULL,
    metric_name VARCHAR(120) NOT NULL,
    metric_value DECIMAL(18,6) NOT NULL,
    unit VARCHAR(30) NULL,
    warning_min DECIMAL(18,6) NULL,
    warning_max DECIMAL(18,6) NULL,
    measured_at DATETIME NOT NULL,
    source VARCHAR(30) NOT NULL DEFAULT 'MANUAL',
    quality VARCHAR(20) NOT NULL DEFAULT 'GOOD',
    note VARCHAR(500) NULL,
    created_by BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_measurement_device_time (device_id, measured_at),
    KEY idx_measurement_metric_time (device_id, metric_code, measured_at),
    CONSTRAINT fk_measurement_device FOREIGN KEY (device_id) REFERENCES devices(id),
    CONSTRAINT fk_measurement_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备状态检测数据';

CREATE TABLE IF NOT EXISTS safety_permits (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    permit_no VARCHAR(64) NOT NULL,
    work_order_id BIGINT NOT NULL,
    work_order_no VARCHAR(64) NOT NULL,
    device_id BIGINT NULL,
    operator_id BIGINT NOT NULL,
    reviewer_id BIGINT NULL,
    permit_status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    risk_level VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    energy_isolated TINYINT NOT NULL DEFAULT 0,
    lockout_tagout TINYINT NOT NULL DEFAULT 0,
    zero_energy_verified TINYINT NOT NULL DEFAULT 0,
    ppe_confirmed TINYINT NOT NULL DEFAULT 0,
    isolation_point VARCHAR(255) NULL,
    lock_tag_no VARCHAR(120) NULL,
    operator_signature VARCHAR(255) NULL,
    reviewer_signature VARCHAR(255) NULL,
    evidence_json JSON NULL,
    notes VARCHAR(1000) NULL,
    submitted_at DATETIME NULL,
    approved_at DATETIME NULL,
    closed_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_safety_permit_no (permit_no),
    KEY idx_safety_permit_order (work_order_id),
    KEY idx_safety_permit_status (permit_status),
    CONSTRAINT fk_safety_permit_order FOREIGN KEY (work_order_id) REFERENCES work_order(id),
    CONSTRAINT fk_safety_permit_device FOREIGN KEY (device_id) REFERENCES devices(id),
    CONSTRAINT fk_safety_permit_operator FOREIGN KEY (operator_id) REFERENCES users(id),
    CONSTRAINT fk_safety_permit_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='检修安全作业许可证';

CREATE TABLE IF NOT EXISTS work_order_assignment_events (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    work_order_id BIGINT NOT NULL,
    action VARCHAR(30) NOT NULL,
    from_user_id BIGINT NULL,
    to_user_id BIGINT NULL,
    actor_user_id BIGINT NOT NULL,
    comment VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_assignment_order_time (work_order_id, created_at),
    CONSTRAINT fk_assignment_order FOREIGN KEY (work_order_id) REFERENCES work_order(id),
    CONSTRAINT fk_assignment_from_user FOREIGN KEY (from_user_id) REFERENCES users(id),
    CONSTRAINT fk_assignment_to_user FOREIGN KEY (to_user_id) REFERENCES users(id),
    CONSTRAINT fk_assignment_actor_user FOREIGN KEY (actor_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工单分派与流转记录';

CREATE TABLE IF NOT EXISTS maintenance_events (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    work_order_id BIGINT NOT NULL,
    device_id BIGINT NOT NULL,
    failure_mode VARCHAR(120) NOT NULL,
    failure_component VARCHAR(120) NULL,
    root_cause VARCHAR(500) NULL,
    repair_action VARCHAR(1000) NOT NULL,
    downtime_started_at DATETIME NULL,
    restored_at DATETIME NULL,
    repair_started_at DATETIME NULL,
    repair_completed_at DATETIME NULL,
    downtime_minutes BIGINT NOT NULL DEFAULT 0,
    repair_minutes BIGINT NOT NULL DEFAULT 0,
    repeat_failure TINYINT NOT NULL DEFAULT 0,
    effectiveness VARCHAR(30) NOT NULL DEFAULT 'RESOLVED',
    created_by BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_maintenance_event_order (work_order_id),
    KEY idx_maintenance_device_time (device_id, restored_at),
    KEY idx_maintenance_failure_mode (failure_mode),
    CONSTRAINT fk_maintenance_order FOREIGN KEY (work_order_id) REFERENCES work_order(id),
    CONSTRAINT fk_maintenance_device FOREIGN KEY (device_id) REFERENCES devices(id),
    CONSTRAINT fk_maintenance_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='标准化故障与维修历史';

CREATE TABLE IF NOT EXISTS spare_parts (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    part_code VARCHAR(64) NOT NULL,
    part_name VARCHAR(180) NOT NULL,
    specification VARCHAR(255) NULL,
    manufacturer VARCHAR(120) NULL,
    unit VARCHAR(30) NOT NULL DEFAULT '件',
    stock_quantity DECIMAL(18,3) NOT NULL DEFAULT 0,
    safety_stock DECIMAL(18,3) NOT NULL DEFAULT 0,
    storage_location VARCHAR(120) NULL,
    part_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_spare_part_code (part_code),
    KEY idx_spare_part_stock (stock_quantity, safety_stock)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='备件库存';

CREATE TABLE IF NOT EXISTS device_bom (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    device_id BIGINT NOT NULL,
    spare_part_id BIGINT NOT NULL,
    required_quantity DECIMAL(18,3) NOT NULL DEFAULT 1,
    substitute_part_id BIGINT NULL,
    note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_device_bom_part (device_id, spare_part_id),
    CONSTRAINT fk_device_bom_device FOREIGN KEY (device_id) REFERENCES devices(id),
    CONSTRAINT fk_device_bom_part FOREIGN KEY (spare_part_id) REFERENCES spare_parts(id),
    CONSTRAINT fk_device_bom_substitute FOREIGN KEY (substitute_part_id) REFERENCES spare_parts(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备备件BOM';

CREATE TABLE IF NOT EXISTS inventory_transactions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    spare_part_id BIGINT NOT NULL,
    work_order_id BIGINT NULL,
    transaction_type VARCHAR(20) NOT NULL,
    quantity DECIMAL(18,3) NOT NULL,
    before_quantity DECIMAL(18,3) NOT NULL,
    after_quantity DECIMAL(18,3) NOT NULL,
    operator_id BIGINT NOT NULL,
    note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_inventory_part_time (spare_part_id, created_at),
    KEY idx_inventory_order (work_order_id),
    CONSTRAINT fk_inventory_part FOREIGN KEY (spare_part_id) REFERENCES spare_parts(id),
    CONSTRAINT fk_inventory_order FOREIGN KEY (work_order_id) REFERENCES work_order(id),
    CONSTRAINT fk_inventory_operator FOREIGN KEY (operator_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='备件出入库流水';

CREATE TABLE IF NOT EXISTS preventive_maintenance_plans (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    device_id BIGINT NOT NULL,
    plan_name VARCHAR(180) NOT NULL,
    inspection_level VARCHAR(50) NOT NULL DEFAULT 'A',
    cycle_days INT NOT NULL,
    next_run_at DATETIME NOT NULL,
    last_generated_at DATETIME NULL,
    auto_create_order TINYINT NOT NULL DEFAULT 1,
    enabled TINYINT NOT NULL DEFAULT 1,
    priority VARCHAR(20) NOT NULL DEFAULT '中',
    assignee_user_id BIGINT NULL,
    instructions VARCHAR(1000) NULL,
    created_by BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_pm_plan_due (enabled, next_run_at),
    KEY idx_pm_plan_device (device_id),
    CONSTRAINT fk_pm_plan_device FOREIGN KEY (device_id) REFERENCES devices(id),
    CONSTRAINT fk_pm_plan_assignee FOREIGN KEY (assignee_user_id) REFERENCES users(id),
    CONSTRAINT fk_pm_plan_creator FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预防性维护计划';
