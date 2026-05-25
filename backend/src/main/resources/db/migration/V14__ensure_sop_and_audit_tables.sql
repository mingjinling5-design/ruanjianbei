-- V14: Ensure sop_templates, sop_records, and audit_records tables exist.
-- These tables were originally only in schema.sql; this migration makes Flyway
-- manage them so existing databases upgraded via Flyway also get them.
-- All statements use IF NOT EXISTS for idempotency (safe for databases that
-- were initialized via schema.sql directly).

CREATE TABLE IF NOT EXISTS sop_templates (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'SOP模板ID',
    template_code VARCHAR(64) NOT NULL COMMENT '模板编码',
    title VARCHAR(255) NOT NULL COMMENT '模板标题',
    device_id BIGINT NULL COMMENT '关联设备ID',
    device_model VARCHAR(120) NOT NULL COMMENT '设备型号快照',
    inspection_level VARCHAR(50) NOT NULL COMMENT '检修等级',
    version VARCHAR(30) NOT NULL DEFAULT '1.0' COMMENT '模板版本',
    step_count INT NOT NULL DEFAULT 0 COMMENT '步骤数量',
    content_json JSON NOT NULL COMMENT 'SOP步骤JSON，包含步骤、标准、工具、安全要求等',
    template_status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0停用，1启用',
    created_by BIGINT NULL COMMENT '创建人ID',
    updated_by BIGINT NULL COMMENT '更新人ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='SOP标准作业模板表';

CREATE TABLE IF NOT EXISTS sop_records (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'SOP执行记录ID',
    record_no VARCHAR(64) NOT NULL COMMENT '执行记录编号',
    template_id BIGINT NOT NULL COMMENT 'SOP模板ID',
    operator_id BIGINT NOT NULL COMMENT '执行人ID',
    device_id BIGINT NULL COMMENT '关联设备ID',
    device_model VARCHAR(120) NOT NULL COMMENT '设备型号快照',
    inspection_level VARCHAR(50) NOT NULL COMMENT '检修等级快照',
    work_order_no VARCHAR(64) NULL COMMENT '工单编号',
    started_at DATETIME NULL COMMENT '开始时间',
    completed_at DATETIME NULL COMMENT '完成时间',
    record_status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0草稿，1已完成，2异常',
    result_json JSON NOT NULL COMMENT '执行结果JSON，包含每步完成情况、备注、附件等',
    abnormal_desc VARCHAR(1000) NULL COMMENT '异常说明',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='SOP执行记录表';

CREATE TABLE IF NOT EXISTS audit_records (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '审核记录ID',
    document_id BIGINT NOT NULL COMMENT '知识库文档ID',
    reviewer_id BIGINT NOT NULL COMMENT '审核人ID',
    action VARCHAR(30) NOT NULL COMMENT '审核动作',
    from_status VARCHAR(30) NOT NULL COMMENT '审核前状态',
    to_status VARCHAR(30) NOT NULL COMMENT '审核后状态',
    reason VARCHAR(500) NULL COMMENT '审核原因',
    remark VARCHAR(1000) NULL COMMENT '审核备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审核时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审核记录表';
