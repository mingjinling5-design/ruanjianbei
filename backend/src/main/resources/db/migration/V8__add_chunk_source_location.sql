SET @chunks_exists = (
    SELECT IF(COUNT(*) = 0, 0, 1)
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
);

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE knowledge_document_chunks ADD COLUMN source_location VARCHAR(768) NULL AFTER anchor',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND column_name = 'source_location'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chunks_exists = 1 AND COUNT(*) = 0,
        'CREATE INDEX idx_chunks_doc_source_location ON knowledge_document_chunks (document_id, source_location(255))',
        'SELECT 1'
    )
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'knowledge_document_chunks'
      AND index_name = 'idx_chunks_doc_source_location'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
