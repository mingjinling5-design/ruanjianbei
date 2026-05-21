CREATE TABLE IF NOT EXISTS devices (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    device_code VARCHAR(64) NOT NULL,
    device_name VARCHAR(120) NOT NULL,
    device_model VARCHAR(120) NOT NULL,
    category VARCHAR(100),
    manufacturer VARCHAR(120),
    description TEXT,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_devices_code UNIQUE (device_code)
);

CREATE TABLE IF NOT EXISTS knowledge_documents (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    title VARCHAR(255) NOT NULL,
    source_type VARCHAR(50) NOT NULL DEFAULT 'UPLOAD',
    file_type VARCHAR(30),
    file_name VARCHAR(255),
    file_url VARCHAR(500),
    file_size BIGINT,
    content_hash VARCHAR(128),
    uploader_id BIGINT NOT NULL,
    device_id BIGINT,
    review_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    parse_status VARCHAR(30) NOT NULL DEFAULT 'UPLOADED',
    vector_status VARCHAR(30) NOT NULL DEFAULT 'NOT_INDEXED',
    vector_collection VARCHAR(100),
    vector_doc_key VARCHAR(128),
    chunk_count INT NOT NULL DEFAULT 0,
    reject_reason VARCHAR(500),
    approved_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_docs_uploader FOREIGN KEY (uploader_id) REFERENCES users(id),
    CONSTRAINT fk_docs_device FOREIGN KEY (device_id) REFERENCES devices(id)
);

CREATE INDEX IF NOT EXISTS idx_docs_uploader_id ON knowledge_documents (uploader_id);
CREATE INDEX IF NOT EXISTS idx_docs_device_id ON knowledge_documents (device_id);
CREATE INDEX IF NOT EXISTS idx_docs_review_status ON knowledge_documents (review_status);
CREATE INDEX IF NOT EXISTS idx_docs_parse_status ON knowledge_documents (parse_status);
CREATE INDEX IF NOT EXISTS idx_docs_vector_status ON knowledge_documents (vector_status);
CREATE INDEX IF NOT EXISTS idx_docs_content_hash ON knowledge_documents (content_hash);

CREATE TABLE IF NOT EXISTS knowledge_document_chunks (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    document_id BIGINT NOT NULL,
    chunk_index INT NOT NULL,
    chunk_text TEXT NOT NULL,
    token_count INT,
    vector_id VARCHAR(128),
    vector_status VARCHAR(30) NOT NULL DEFAULT 'NOT_INDEXED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_doc_chunk_index UNIQUE (document_id, chunk_index),
    CONSTRAINT fk_chunks_document FOREIGN KEY (document_id) REFERENCES knowledge_documents(id)
);

CREATE INDEX IF NOT EXISTS idx_chunks_document_id ON knowledge_document_chunks (document_id);
CREATE INDEX IF NOT EXISTS idx_chunks_vector_status ON knowledge_document_chunks (vector_status);

CREATE TABLE IF NOT EXISTS knowledge_document_images (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    document_id BIGINT NOT NULL,
    chunk_id BIGINT,
    image_key VARCHAR(128) NOT NULL,
    image_url VARCHAR(512) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    page_no INT,
    image_index INT NOT NULL,
    chapter_title VARCHAR(255),
    section_title VARCHAR(255),
    image_type VARCHAR(64),
    description TEXT,
    searchable_text TEXT,
    related_chunk_ids_json TEXT,
    metadata_json TEXT,
    vector_id VARCHAR(128),
    vector_status VARCHAR(30) NOT NULL DEFAULT 'NOT_INDEXED',
    parse_status VARCHAR(30) NOT NULL DEFAULT 'UPLOADED',
    error_message TEXT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_kdi_image_key UNIQUE (image_key)
);

CREATE INDEX IF NOT EXISTS idx_kdi_document_id ON knowledge_document_images (document_id);
CREATE INDEX IF NOT EXISTS idx_kdi_chunk_id ON knowledge_document_images (chunk_id);
CREATE INDEX IF NOT EXISTS idx_kdi_page_no ON knowledge_document_images (document_id, page_no);
CREATE INDEX IF NOT EXISTS idx_kdi_vector_status ON knowledge_document_images (vector_status);
CREATE INDEX IF NOT EXISTS idx_kdi_deleted ON knowledge_document_images (deleted);

CREATE TABLE IF NOT EXISTS vector_index_tasks (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    document_id BIGINT NOT NULL,
    image_id BIGINT,
    task_type VARCHAR(30) NOT NULL,
    task_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    max_retry INT NOT NULL DEFAULT 3,
    error_message VARCHAR(1000),
    started_at DATETIME,
    finished_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_vector_tasks_document FOREIGN KEY (document_id) REFERENCES knowledge_documents(id)
);

CREATE INDEX IF NOT EXISTS idx_vector_tasks_document_id ON vector_index_tasks (document_id);
CREATE INDEX IF NOT EXISTS idx_vector_tasks_image_id ON vector_index_tasks (image_id);
CREATE INDEX IF NOT EXISTS idx_vector_tasks_status ON vector_index_tasks (task_status);
CREATE INDEX IF NOT EXISTS idx_vector_tasks_type_status ON vector_index_tasks (task_type, task_status);
