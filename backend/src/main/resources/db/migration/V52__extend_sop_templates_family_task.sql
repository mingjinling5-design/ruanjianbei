-- SOP 模板级联兜底扩展：设备族通用模板 / 任务类型模板匹配字段（最小可用，保留扩展位）
ALTER TABLE sop_templates
    ADD COLUMN device_family VARCHAR(100) NULL COMMENT '设备族（如 DX 系列）用于设备族通用模板匹配' AFTER device_model,
    ADD COLUMN task_type VARCHAR(100) NULL COMMENT '任务类型（如 PM/故障检修/大修）用于任务类型模板匹配' AFTER inspection_level;

CREATE INDEX idx_sop_templates_family ON sop_templates (device_family);
CREATE INDEX idx_sop_templates_task_type ON sop_templates (task_type);
