SET @chunks_exists = (
    SELECT IF(COUNT(*) = 0, 0, 1)
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
);

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN source_type VARCHAR(50) NOT NULL DEFAULT ''DOCUMENT_TEXT'' AFTER vector_status',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'source_type'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN page_number INT NULL AFTER source_type',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'page_number'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN section_title VARCHAR(255) NULL AFTER page_number',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'section_title'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN text_start_offset BIGINT NULL AFTER section_title',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'text_start_offset'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN text_end_offset BIGINT NULL AFTER text_start_offset',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'text_end_offset'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN page_text_start_offset BIGINT NULL AFTER text_end_offset',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'page_text_start_offset'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN page_text_end_offset BIGINT NULL AFTER page_text_start_offset',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'page_text_end_offset'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN bbox_json JSON NULL AFTER page_text_end_offset',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'bbox_json'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN source_url VARCHAR(512) NULL AFTER bbox_json',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'source_url'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN anchor VARCHAR(255) NULL AFTER source_url',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'anchor'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN parser_name VARCHAR(100) NULL AFTER anchor',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'parser_name'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN ocr_provider VARCHAR(100) NULL AFTER parser_name',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'ocr_provider'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN ocr_confidence DECIMAL(5,4) NULL AFTER ocr_provider',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'ocr_confidence'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN metadata_json JSON NULL AFTER ocr_confidence',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'metadata_json'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'CREATE INDEX idx_chunks_doc_page ON knowledge_document_chunks (document_id, page_number)',
        'SELECT 1'
    )
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND index_name = 'idx_chunks_doc_page'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'CREATE INDEX idx_chunks_doc_anchor ON knowledge_document_chunks (document_id, anchor)',
        'SELECT 1'
    )
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND index_name = 'idx_chunks_doc_anchor'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'CREATE INDEX idx_chunks_doc_offsets ON knowledge_document_chunks (document_id, text_start_offset, text_end_offset)',
        'SELECT 1'
    )
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND index_name = 'idx_chunks_doc_offsets'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
