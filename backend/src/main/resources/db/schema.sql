CREATE DATABASE IF NOT EXISTS aifix
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE aifix;

CREATE TABLE IF NOT EXISTS roles (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '角色ID',
    role_code VARCHAR(50) NOT NULL COMMENT '角色编码',
    role_name VARCHAR(100) NOT NULL COMMENT '角色名称',
    description VARCHAR(255) NULL COMMENT '角色描述',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_roles_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(64) NOT NULL COMMENT '登录用户名',
    password_hash VARCHAR(255) NOT NULL COMMENT '密码哈希',
    real_name VARCHAR(100) NULL COMMENT '真实姓名',
    phone VARCHAR(30) NULL COMMENT '手机号',
    email VARCHAR(120) NULL COMMENT '邮箱',
    group_name VARCHAR(120) NULL COMMENT '用户分组',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0禁用，1启用',
    last_login_at DATETIME NULL COMMENT '最后登录时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
    UNIQUE KEY uk_users_username (username),
    KEY idx_users_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS user_roles (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户角色关联ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    UNIQUE KEY uk_user_roles_user_role (user_id, role_id),
    KEY idx_user_roles_role_id (role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色关联表';

CREATE TABLE IF NOT EXISTS devices (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '设备ID',
    device_code VARCHAR(64) NOT NULL COMMENT '设备编码',
    device_name VARCHAR(120) NOT NULL COMMENT '设备名称',
    device_model VARCHAR(120) NOT NULL COMMENT '设备型号',
    category VARCHAR(100) NULL COMMENT '设备分类',
    manufacturer VARCHAR(120) NULL COMMENT '生产厂商',
    area VARCHAR(120) NULL COMMENT '所属区域',
    department VARCHAR(120) NULL COMMENT '使用部门',
    running_status VARCHAR(30) NULL COMMENT '运行状态：运行中/检修中/异常/停用',
    last_inspection_at DATE NULL COMMENT '最近检修日期',
    next_maintenance_at DATE NULL COMMENT '下次保养日期',
    attachment_original_name VARCHAR(255) NULL COMMENT '附件原始文件名',
    attachment_url VARCHAR(500) NULL COMMENT '附件访问URL',
    description TEXT NULL COMMENT '设备描述',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0停用，1启用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
    UNIQUE KEY uk_devices_code (device_code),
    KEY idx_devices_model (device_model),
    KEY idx_devices_status (status),
    KEY idx_devices_area (area),
    KEY idx_devices_department (department),
    KEY idx_devices_running_status (running_status),
    KEY idx_devices_next_maintenance_at (next_maintenance_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备表';

CREATE TABLE IF NOT EXISTS knowledge_documents (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '知识库文档ID',
    title VARCHAR(255) NOT NULL COMMENT '文档标题',
    source_type VARCHAR(50) NOT NULL DEFAULT 'UPLOAD' COMMENT '来源类型',
    file_type VARCHAR(30) NULL COMMENT '文件类型',
    file_name VARCHAR(255) NULL COMMENT '原始文件名',
    file_url VARCHAR(500) NULL COMMENT '文件访问URL',
    file_size BIGINT NULL COMMENT '文件大小，单位字节',
    content_hash VARCHAR(128) NULL COMMENT '文件内容哈希',
    uploader_id BIGINT NOT NULL COMMENT '上传人ID',
    device_id BIGINT NULL COMMENT '关联设备ID',
    review_status VARCHAR(30) NOT NULL DEFAULT 'PENDING' COMMENT '审核状态',
    parse_status VARCHAR(30) NOT NULL DEFAULT 'UPLOADED' COMMENT '解析状态',
    vector_status VARCHAR(30) NOT NULL DEFAULT 'NOT_INDEXED' COMMENT '向量状态',
    vector_collection VARCHAR(100) NULL COMMENT '向量库集合名称',
    vector_doc_key VARCHAR(128) NULL COMMENT '向量库文档引用Key',
    chunk_count INT NOT NULL DEFAULT 0 COMMENT '文档分块数量',
    reject_reason VARCHAR(500) NULL COMMENT '最近一次驳回原因',
    approved_at DATETIME NULL COMMENT '审核通过时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
    KEY idx_docs_uploader_id (uploader_id),
    KEY idx_docs_device_id (device_id),
    KEY idx_docs_review_status (review_status),
    KEY idx_docs_parse_status (parse_status),
    KEY idx_docs_vector_status (vector_status),
    KEY idx_docs_content_hash (content_hash),
    CONSTRAINT fk_docs_uploader FOREIGN KEY (uploader_id) REFERENCES users(id),
    CONSTRAINT fk_docs_device FOREIGN KEY (device_id) REFERENCES devices(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库文档表';

CREATE TABLE IF NOT EXISTS audit_records (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '审核记录ID',
    document_id BIGINT NOT NULL COMMENT '知识库文档ID',
    reviewer_id BIGINT NOT NULL COMMENT '审核人ID',
    action VARCHAR(30) NOT NULL COMMENT '审核动作',
    from_status VARCHAR(30) NOT NULL COMMENT '审核前状态',
    to_status VARCHAR(30) NOT NULL COMMENT '审核后状态',
    reason VARCHAR(500) NULL COMMENT '审核原因',
    remark VARCHAR(1000) NULL COMMENT '审核备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审核时间',
    KEY idx_audit_document_id (document_id),
    KEY idx_audit_reviewer_id (reviewer_id),
    KEY idx_audit_action (action),
    CONSTRAINT fk_audit_document FOREIGN KEY (document_id) REFERENCES knowledge_documents(id),
    CONSTRAINT fk_audit_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审核记录表';

CREATE TABLE IF NOT EXISTS chat_sessions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '会话ID',
    conversation_id VARCHAR(128) NOT NULL COMMENT '会话ID',
    user_id BIGINT NOT NULL COMMENT '会话所有者ID',
    title VARCHAR(255) NOT NULL COMMENT '会话标题',
    mode VARCHAR(30) NOT NULL DEFAULT 'CHAT' COMMENT '会话模式',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE' COMMENT '会话状态',
    source VARCHAR(30) NOT NULL DEFAULT 'API' COMMENT '来源',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
    UNIQUE KEY uk_chat_sessions_conversation_id (conversation_id),
    KEY idx_chat_sessions_user_id (user_id),
    KEY idx_chat_sessions_status (status),
    CONSTRAINT fk_chat_sessions_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天会话表';

CREATE TABLE IF NOT EXISTS chat_messages (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '消息ID',
    message_id VARCHAR(128) NOT NULL COMMENT '消息编号',
    conversation_id VARCHAR(128) NOT NULL COMMENT '会话ID',
    user_id BIGINT NOT NULL COMMENT '消息所属用户ID',
    role VARCHAR(30) NOT NULL COMMENT '消息角色',
    content MEDIUMTEXT NOT NULL COMMENT '消息内容',
    content_type VARCHAR(30) NOT NULL DEFAULT 'TEXT' COMMENT '内容类型',
    model_name VARCHAR(100) NULL COMMENT '模型名称',
    parent_message_id VARCHAR(128) NULL COMMENT '父消息ID',
    metadata_json JSON NULL COMMENT '扩展元数据',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
    UNIQUE KEY uk_chat_messages_message_id (message_id),
    KEY idx_chat_messages_conversation_id (conversation_id),
    KEY idx_chat_messages_user_id (user_id),
    KEY idx_chat_messages_created_at (created_at),
    CONSTRAINT fk_chat_messages_session FOREIGN KEY (conversation_id) REFERENCES chat_sessions(conversation_id),
    CONSTRAINT fk_chat_messages_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天消息表';

CREATE TABLE IF NOT EXISTS knowledge_document_chunks (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '文档分块ID',
    document_id BIGINT NOT NULL COMMENT '知识库文档ID',
    chunk_index INT NOT NULL COMMENT '分块序号',
    chunk_text TEXT NOT NULL COMMENT '分块文本',
    token_count INT NULL COMMENT 'Token数量',
    vector_id VARCHAR(128) NULL COMMENT 'Milvus中的向量主键',
    vector_status VARCHAR(30) NOT NULL DEFAULT 'NOT_INDEXED' COMMENT '向量状态',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_doc_chunk_index (document_id, chunk_index),
    KEY idx_chunks_document_id (document_id),
    KEY idx_chunks_vector_status (vector_status),
    CONSTRAINT fk_chunks_document FOREIGN KEY (document_id) REFERENCES knowledge_documents(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库文档分块表';

CREATE TABLE IF NOT EXISTS knowledge_document_images (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'knowledge document image id',
    document_id BIGINT NOT NULL COMMENT 'knowledge document id',
    chunk_id BIGINT NULL COMMENT 'related chunk id',
    image_key VARCHAR(128) NOT NULL COMMENT 'stable image key',
    image_url VARCHAR(512) NOT NULL COMMENT 'image access url',
    file_name VARCHAR(255) NOT NULL COMMENT 'image file name',
    page_no INT NULL COMMENT 'source page number',
    image_index INT NOT NULL COMMENT 'image order in source document',
    chapter_title VARCHAR(255) NULL COMMENT 'chapter title',
    section_title VARCHAR(255) NULL COMMENT 'section title',
    image_type VARCHAR(64) NULL COMMENT 'image type',
    description TEXT NULL COMMENT 'image description',
    searchable_text TEXT NULL COMMENT 'searchable extracted text',
    related_chunk_ids_json TEXT NULL COMMENT 'related chunk ids json',
    metadata_json TEXT NULL COMMENT 'extra metadata json',
    vector_id VARCHAR(128) NULL COMMENT 'vector primary key',
    vector_status VARCHAR(30) NOT NULL DEFAULT 'NOT_INDEXED' COMMENT 'vector status',
    parse_status VARCHAR(30) NOT NULL DEFAULT 'UPLOADED' COMMENT 'parse status',
    error_message TEXT NULL COMMENT 'latest error message',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'updated time',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT 'logic delete flag',
    KEY idx_kdi_document_id (document_id),
    KEY idx_kdi_chunk_id (chunk_id),
    KEY idx_kdi_page_no (document_id, page_no),
    UNIQUE KEY uk_kdi_image_key (image_key),
    KEY idx_kdi_vector_status (vector_status),
    KEY idx_kdi_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='knowledge document image assets';

CREATE TABLE IF NOT EXISTS vector_index_tasks (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '向量化任务ID',
    document_id BIGINT NOT NULL COMMENT '知识库文档ID',
    image_id BIGINT NULL COMMENT '知识库图片ID',
    task_type VARCHAR(30) NOT NULL COMMENT '任务类型',
    task_status VARCHAR(30) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态',
    retry_count INT NOT NULL DEFAULT 0 COMMENT '重试次数',
    max_retry INT NOT NULL DEFAULT 3 COMMENT '最大重试次数',
    error_message VARCHAR(1000) NULL COMMENT '失败原因',
    started_at DATETIME NULL COMMENT '开始时间',
    finished_at DATETIME NULL COMMENT '完成时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    KEY idx_vector_tasks_document_id (document_id),
    KEY idx_vector_tasks_image_id (image_id),
    KEY idx_vector_tasks_status (task_status),
    KEY idx_vector_tasks_type_status (task_type, task_status),
    CONSTRAINT fk_vector_tasks_document FOREIGN KEY (document_id) REFERENCES knowledge_documents(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='向量化任务表';

CREATE TABLE IF NOT EXISTS task_alerts (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'task alert id',
    task_id BIGINT NOT NULL COMMENT 'vector index task id',
    task_status VARCHAR(30) NOT NULL COMMENT 'task status snapshot',
    alert_type VARCHAR(50) NOT NULL COMMENT 'alert type',
    severity VARCHAR(20) NOT NULL DEFAULT 'HIGH' COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
    message VARCHAR(500) NOT NULL COMMENT 'sanitized alert message',
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/HANDLED',
    handled_at DATETIME NULL COMMENT 'handled time',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'updated time',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT 'logical delete flag',
    UNIQUE KEY uk_task_alert_task_type (task_id, alert_type),
    KEY idx_task_alert_task_status (task_status),
    KEY idx_task_alert_severity (severity),
    KEY idx_task_alert_status (status),
    KEY idx_task_alert_created_at (created_at),
    KEY idx_task_alert_deleted (deleted),
    CONSTRAINT fk_task_alert_task FOREIGN KEY (task_id) REFERENCES vector_index_tasks(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='vector index task alert table';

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
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
    UNIQUE KEY uk_sop_template_code (template_code),
    UNIQUE KEY uk_sop_template_model_level_version (device_model, inspection_level, version),
    KEY idx_sop_template_device_id (device_id),
    KEY idx_sop_template_model_level_status (device_model, inspection_level, template_status),
    CONSTRAINT fk_sop_template_device FOREIGN KEY (device_id) REFERENCES devices(id),
    CONSTRAINT fk_sop_template_created_by FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_sop_template_updated_by FOREIGN KEY (updated_by) REFERENCES users(id)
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
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
    UNIQUE KEY uk_sop_record_no (record_no),
    KEY idx_sop_record_template_id (template_id),
    KEY idx_sop_record_operator_id (operator_id),
    KEY idx_sop_record_device_id (device_id),
    KEY idx_sop_record_status (record_status),
    KEY idx_sop_record_completed_at (completed_at),
    CONSTRAINT fk_sop_record_template FOREIGN KEY (template_id) REFERENCES sop_templates(id),
    CONSTRAINT fk_sop_record_operator FOREIGN KEY (operator_id) REFERENCES users(id),
    CONSTRAINT fk_sop_record_device FOREIGN KEY (device_id) REFERENCES devices(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='SOP执行记录表';

CREATE TABLE IF NOT EXISTS ai_feedbacks (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'AI反馈ID',
    conversation_id VARCHAR(128) NULL COMMENT '会话ID',
    message_id VARCHAR(128) NULL COMMENT 'AI消息ID',
    submitter_id BIGINT NOT NULL COMMENT '提交人ID',
    device_id BIGINT NULL COMMENT '关联设备ID',
    question_text TEXT NOT NULL COMMENT '用户原始问题',
    original_answer MEDIUMTEXT NULL COMMENT 'AI原始回答',
    corrected_answer MEDIUMTEXT NOT NULL COMMENT '用户修正后的正确答案',
    feedback_type VARCHAR(30) NOT NULL DEFAULT 'OTHER' COMMENT '反馈分类：FACT_ERROR/SOURCE_ERROR/STEP_MISSING/SAFETY_RISK/FORMAT_ISSUE/RETRIEVAL_MISS/OTHER',
    severity VARCHAR(20) NOT NULL DEFAULT 'MEDIUM' COMMENT '严重级别：LOW/MEDIUM/HIGH/CRITICAL',
    tags_json JSON NULL COMMENT '反馈标签JSON数组',
    expected_sources_json JSON NULL COMMENT '期望引用来源JSON数组',
    feedback_status TINYINT NOT NULL DEFAULT 0 COMMENT '状态：0待审核，1审核通过，2已驳回',
    reviewer_id BIGINT NULL COMMENT '审核人ID',
    review_remark VARCHAR(1000) NULL COMMENT '审核备注',
    reject_reason VARCHAR(500) NULL COMMENT '驳回原因',
    reviewed_at DATETIME NULL COMMENT '审核时间',
    indexed_document_id BIGINT NULL COMMENT '审核通过后生成的知识库文档ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
    KEY idx_ai_feedback_submitter_id (submitter_id),
    KEY idx_ai_feedback_device_id (device_id),
    KEY idx_ai_feedback_status (feedback_status),
    KEY idx_ai_feedback_type (feedback_type),
    KEY idx_ai_feedback_severity (severity),
    KEY idx_ai_feedback_type_severity_status (feedback_type, severity, feedback_status),
    KEY idx_ai_feedback_reviewer_id (reviewer_id),
    KEY idx_ai_feedback_document_id (indexed_document_id),
    KEY idx_ai_feedback_created_at (created_at),
    CONSTRAINT fk_ai_feedback_submitter FOREIGN KEY (submitter_id) REFERENCES users(id),
    CONSTRAINT fk_ai_feedback_device FOREIGN KEY (device_id) REFERENCES devices(id),
    CONSTRAINT fk_ai_feedback_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id),
    CONSTRAINT fk_ai_feedback_indexed_document FOREIGN KEY (indexed_document_id) REFERENCES knowledge_documents(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI问答人工修正反馈表';

CREATE TABLE IF NOT EXISTS eval_runs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'quality eval run id',
    run_id VARCHAR(128) NOT NULL COMMENT 'external eval run id',
    status VARCHAR(20) NOT NULL DEFAULT 'RUNNING' COMMENT 'RUNNING/PASS/FAIL/ERROR',
    case_source VARCHAR(500) NULL COMMENT 'eval case source file or API',
    total INT NOT NULL DEFAULT 0 COMMENT 'total case count',
    passed INT NOT NULL DEFAULT 0 COMMENT 'passed case count',
    failed INT NOT NULL DEFAULT 0 COMMENT 'failed case count',
    pass_rate DECIMAL(8,4) NOT NULL DEFAULT 0 COMMENT 'passed / total',
    min_pass_rate DECIMAL(8,4) NOT NULL DEFAULT 0 COMMENT 'run pass threshold',
    thresholds_json JSON NULL COMMENT 'run-level threshold config',
    summary_json JSON NULL COMMENT 'summary metrics JSON',
    report_json_path VARCHAR(500) NULL COMMENT 'generated JSON report path',
    report_md_path VARCHAR(500) NULL COMMENT 'generated markdown report path',
    failure_reason VARCHAR(1000) NULL COMMENT 'run failure reason',
    started_at DATETIME NULL COMMENT 'run started time',
    finished_at DATETIME NULL COMMENT 'run finished time',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'updated time',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT 'logical delete flag',
    UNIQUE KEY uk_eval_runs_run_id (run_id),
    KEY idx_eval_runs_status (status),
    KEY idx_eval_runs_created_at (created_at),
    KEY idx_eval_runs_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='quality eval run table';

CREATE TABLE IF NOT EXISTS eval_run_items (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'quality eval run item id',
    run_id VARCHAR(128) NOT NULL COMMENT 'external eval run id',
    case_id VARCHAR(128) NOT NULL COMMENT 'eval case id',
    title VARCHAR(255) NULL COMMENT 'eval case title',
    query_text TEXT NULL COMMENT 'case query',
    actual_answer MEDIUMTEXT NULL COMMENT 'deterministic actual answer or generated answer',
    actual_sources_json JSON NULL COMMENT 'actual RagEvidence source list JSON',
    scores_json JSON NULL COMMENT 'metric scores JSON',
    passed TINYINT NOT NULL DEFAULT 0 COMMENT 'whether this case passed all required metrics',
    failure_reason VARCHAR(1000) NULL COMMENT 'case failure reason',
    latency_ms INT NULL COMMENT 'case execution latency in milliseconds',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'created time',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'updated time',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT 'logical delete flag',
    KEY idx_eval_items_run_id (run_id),
    KEY idx_eval_items_case_id (case_id),
    KEY idx_eval_items_passed (passed),
    KEY idx_eval_items_deleted (deleted),
    CONSTRAINT fk_eval_items_run FOREIGN KEY (run_id) REFERENCES eval_runs(run_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='quality eval run item table';

INSERT INTO roles (role_code, role_name, description) VALUES
('ADMINISTRATOR', '管理员', '拥有用户管理、审核管理、系统配置等最高权限'),
('REVIEWER', '审核员', '负责知识库文档、AI修正内容的审核'),
('USER', '维修人员', '使用检索、问答、上传知识内容和执行作业流程')
ON DUPLICATE KEY UPDATE
role_name = VALUES(role_name),
description = VALUES(description);
