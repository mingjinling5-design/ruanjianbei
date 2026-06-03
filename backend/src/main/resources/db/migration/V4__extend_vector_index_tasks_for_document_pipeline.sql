SET @vector_index_tasks_exists = (
    SELECT IF(COUNT(*) = 0, 0, 1)
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_name = 'vector_index_tasks'
);

SET @sql = (
    SELECT IF(
        @vector_index_tasks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE vector_index_tasks ADD COLUMN image_id BIGINT NULL AFTER document_id',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'vector_index_tasks'
      AND column_name = 'image_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @vector_index_tasks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE vector_index_tasks ADD COLUMN max_retry INT NOT NULL DEFAULT 3 AFTER retry_count',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'vector_index_tasks'
      AND column_name = 'max_retry'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @vector_index_tasks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE vector_index_tasks ADD INDEX idx_vector_tasks_image_id (image_id)',
        'SELECT 1'
    )
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'vector_index_tasks'
      AND index_name = 'idx_vector_tasks_image_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @vector_index_tasks_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE vector_index_tasks ADD INDEX idx_vector_tasks_type_status (task_type, task_status)',
        'SELECT 1'
    )
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'vector_index_tasks'
      AND index_name = 'idx_vector_tasks_type_status'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
