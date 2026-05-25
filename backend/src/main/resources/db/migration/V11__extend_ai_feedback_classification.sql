DELIMITER //

DROP PROCEDURE IF EXISTS add_ai_feedback_column_if_missing//
CREATE PROCEDURE add_ai_feedback_column_if_missing(
    IN column_name_value VARCHAR(64),
    IN ddl_value VARCHAR(1000)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'ai_feedbacks'
          AND column_name = column_name_value
    ) THEN
        SET @ddl = ddl_value;
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END//

DROP PROCEDURE IF EXISTS add_ai_feedback_index_if_missing//
CREATE PROCEDURE add_ai_feedback_index_if_missing(
    IN index_name_value VARCHAR(64),
    IN ddl_value VARCHAR(1000)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'ai_feedbacks'
          AND index_name = index_name_value
    ) THEN
        SET @ddl = ddl_value;
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END//

DELIMITER ;

CALL add_ai_feedback_column_if_missing('feedback_type',
    'ALTER TABLE ai_feedbacks ADD COLUMN feedback_type VARCHAR(30) NOT NULL DEFAULT ''OTHER'' COMMENT ''feedback classification'' AFTER corrected_answer');
CALL add_ai_feedback_column_if_missing('severity',
    'ALTER TABLE ai_feedbacks ADD COLUMN severity VARCHAR(20) NOT NULL DEFAULT ''MEDIUM'' COMMENT ''feedback severity'' AFTER feedback_type');
CALL add_ai_feedback_column_if_missing('tags_json',
    'ALTER TABLE ai_feedbacks ADD COLUMN tags_json JSON NULL COMMENT ''feedback tags json array'' AFTER severity');
CALL add_ai_feedback_column_if_missing('expected_sources_json',
    'ALTER TABLE ai_feedbacks ADD COLUMN expected_sources_json JSON NULL COMMENT ''expected sources json array'' AFTER tags_json');

UPDATE ai_feedbacks
SET feedback_type = 'OTHER'
WHERE feedback_type IS NULL OR feedback_type = '';

UPDATE ai_feedbacks
SET severity = 'MEDIUM'
WHERE severity IS NULL OR severity = '';

UPDATE ai_feedbacks
SET tags_json = JSON_ARRAY()
WHERE tags_json IS NULL;

UPDATE ai_feedbacks
SET expected_sources_json = JSON_ARRAY()
WHERE expected_sources_json IS NULL;

CALL add_ai_feedback_index_if_missing('idx_ai_feedback_type',
    'CREATE INDEX idx_ai_feedback_type ON ai_feedbacks (feedback_type)');
CALL add_ai_feedback_index_if_missing('idx_ai_feedback_severity',
    'CREATE INDEX idx_ai_feedback_severity ON ai_feedbacks (severity)');
CALL add_ai_feedback_index_if_missing('idx_ai_feedback_type_severity_status',
    'CREATE INDEX idx_ai_feedback_type_severity_status ON ai_feedbacks (feedback_type, severity, feedback_status)');

DROP PROCEDURE add_ai_feedback_column_if_missing;
DROP PROCEDURE add_ai_feedback_index_if_missing;
