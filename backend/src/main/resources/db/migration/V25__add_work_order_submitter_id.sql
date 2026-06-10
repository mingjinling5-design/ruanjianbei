ALTER TABLE work_order
    ADD COLUMN submitter_id BIGINT NULL COMMENT '提交人ID' AFTER source,
    ADD KEY idx_work_order_submitter_id (submitter_id);
