-- 处置说明与维修历史结构化扩展：
-- 1) work_order：本次工单处置与根因归档字段（narrative + 标准分类 code，兼容回退旧字段）
-- 2) maintenance_events：维修历史补充结构化字段（标准分类/备件/成本/后续观察）
ALTER TABLE work_order
    ADD COLUMN root_cause_narrative VARCHAR(1000) NULL COMMENT '当前工单自然语言根因说明' AFTER manual_fault_cause,
    ADD COLUMN repair_action_narrative VARCHAR(2000) NULL COMMENT '当前工单处置过程说明' AFTER root_cause_narrative,
    ADD COLUMN repair_result VARCHAR(1000) NULL COMMENT '维修结果' AFTER repair_action_narrative,
    ADD COLUMN verification_result VARCHAR(1000) NULL COMMENT '验证结果' AFTER repair_result,
    ADD COLUMN confirmed_by VARCHAR(60) NULL COMMENT '人工确认人' AFTER verification_result,
    ADD COLUMN root_cause_code VARCHAR(60) NULL COMMENT '标准根因分类' AFTER confirmed_by,
    ADD COLUMN repair_action_code VARCHAR(60) NULL COMMENT '标准维修动作分类' AFTER root_cause_code;

ALTER TABLE maintenance_events
    ADD COLUMN root_cause_code VARCHAR(60) NULL COMMENT '标准根因分类（历史统计用）' AFTER root_cause,
    ADD COLUMN repair_action_code VARCHAR(60) NULL COMMENT '标准维修动作分类（历史统计用）' AFTER repair_action,
    ADD COLUMN spare_parts VARCHAR(500) NULL COMMENT '备件与耗材清单' AFTER repair_action_code,
    ADD COLUMN cost DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '维修成本' AFTER spare_parts,
    ADD COLUMN requires_followup TINYINT NOT NULL DEFAULT 0 COMMENT '是否需要后续观察' AFTER effectiveness;
