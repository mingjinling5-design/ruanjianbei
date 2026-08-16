-- Agent run 与工单绑定（草案模式 DRAFT_SOP/DRAFT_DISPOSAL/DRAFT_MAINTENANCE_EVENT 可追溯）
ALTER TABLE agent_runs
    ADD COLUMN work_order_id VARCHAR(128) NULL COMMENT 'bound work order id for draft modes' AFTER conversation_id;

CREATE INDEX idx_agent_runs_work_order ON agent_runs (work_order_id);
