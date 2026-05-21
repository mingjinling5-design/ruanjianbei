SET @chat_sessions_exists = (
    SELECT IF(
        COUNT(*) = 0,
        0,
        1
    )
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_name = 'chat_sessions'
);

SET @chat_messages_exists = (
    SELECT IF(
        COUNT(*) = 0,
        0,
        1
    )
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_name = 'chat_messages'
);

SET @sql = (
    SELECT IF(
        @chat_sessions_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE chat_sessions ADD COLUMN mode VARCHAR(30) NOT NULL DEFAULT ''CHAT'' AFTER title',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'chat_sessions'
      AND column_name = 'mode'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chat_sessions_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE chat_sessions ADD COLUMN status VARCHAR(30) NOT NULL DEFAULT ''ACTIVE'' AFTER mode',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'chat_sessions'
      AND column_name = 'status'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chat_sessions_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE chat_sessions ADD COLUMN source VARCHAR(30) NOT NULL DEFAULT ''API'' AFTER status',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'chat_sessions'
      AND column_name = 'source'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chat_sessions_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE chat_sessions ADD COLUMN user_id BIGINT NOT NULL DEFAULT 0 AFTER conversation_id',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'chat_sessions'
      AND column_name = 'user_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chat_messages_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE chat_messages ADD COLUMN user_id BIGINT NOT NULL DEFAULT 0 AFTER conversation_id',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'chat_messages'
      AND column_name = 'user_id'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (
    SELECT IF(
        @chat_messages_exists = 1 AND COUNT(*) = 0,
        'ALTER TABLE chat_messages ADD COLUMN metadata_json JSON NULL AFTER parent_message_id',
        'SELECT 1'
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'chat_messages'
      AND column_name = 'metadata_json'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
