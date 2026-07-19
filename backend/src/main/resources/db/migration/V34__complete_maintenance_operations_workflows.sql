ALTER TABLE safety_permits
    ADD COLUMN rejected_at DATETIME NULL COMMENT '驳回时间' AFTER approved_at,
    ADD COLUMN reject_reason VARCHAR(1000) NULL COMMENT '驳回原因' AFTER rejected_at;

ALTER TABLE work_order_assignment_events
    MODIFY COLUMN actor_user_id BIGINT NULL,
    ADD COLUMN actor_type VARCHAR(20) NOT NULL DEFAULT 'USER' COMMENT 'USER/SYSTEM' AFTER actor_user_id;

ALTER TABLE preventive_maintenance_plans
    ADD COLUMN last_work_order_id BIGINT NULL COMMENT '最近自动生成工单ID' AFTER last_generated_at,
    ADD KEY idx_pm_plan_last_order (last_work_order_id),
    ADD CONSTRAINT fk_pm_plan_last_order FOREIGN KEY (last_work_order_id) REFERENCES work_order(id);

CREATE TABLE IF NOT EXISTS preventive_maintenance_runs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    plan_id BIGINT NOT NULL,
    scheduled_for DATETIME NOT NULL,
    work_order_id BIGINT NULL,
    run_status VARCHAR(20) NOT NULL DEFAULT 'PROCESSING',
    triggered_by VARCHAR(20) NOT NULL DEFAULT 'SYSTEM',
    completed_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_pm_run_schedule (plan_id, scheduled_for),
    KEY idx_pm_run_order (work_order_id),
    KEY idx_pm_run_status (run_status, created_at),
    CONSTRAINT fk_pm_run_plan FOREIGN KEY (plan_id) REFERENCES preventive_maintenance_plans(id),
    CONSTRAINT fk_pm_run_order FOREIGN KEY (work_order_id) REFERENCES work_order(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预防性维护计划执行与防重复记录';
