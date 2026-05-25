DELIMITER //

CREATE PROCEDURE add_agent_tool_confirmation_column_if_missing(
    IN column_name_value VARCHAR(64),
    IN ddl_value VARCHAR(1000)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'agent_tool_confirmations'
          AND column_name = column_name_value
    ) THEN
        SET @ddl = ddl_value;
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END//

DELIMITER ;

CALL add_agent_tool_confirmation_column_if_missing('tool_name',
    'ALTER TABLE agent_tool_confirmations ADD COLUMN tool_name VARCHAR(100) NULL COMMENT ''tool name'' AFTER step_id');
CALL add_agent_tool_confirmation_column_if_missing('requested_by',
    'ALTER TABLE agent_tool_confirmations ADD COLUMN requested_by BIGINT NULL COMMENT ''requesting user id'' AFTER status');
CALL add_agent_tool_confirmation_column_if_missing('rejected_by',
    'ALTER TABLE agent_tool_confirmations ADD COLUMN rejected_by BIGINT NULL COMMENT ''rejecting user id'' AFTER confirmed_at');
CALL add_agent_tool_confirmation_column_if_missing('rejected_at',
    'ALTER TABLE agent_tool_confirmations ADD COLUMN rejected_at DATETIME NULL COMMENT ''reject time'' AFTER rejected_by');
CALL add_agent_tool_confirmation_column_if_missing('executed_at',
    'ALTER TABLE agent_tool_confirmations ADD COLUMN executed_at DATETIME NULL COMMENT ''tool execution time'' AFTER rejected_at');
CALL add_agent_tool_confirmation_column_if_missing('request_json',
    'ALTER TABLE agent_tool_confirmations ADD COLUMN request_json JSON NULL COMMENT ''tool request JSON'' AFTER executed_at');
CALL add_agent_tool_confirmation_column_if_missing('response_json',
    'ALTER TABLE agent_tool_confirmations ADD COLUMN response_json JSON NULL COMMENT ''tool response JSON'' AFTER request_json');
CALL add_agent_tool_confirmation_column_if_missing('error_message',
    'ALTER TABLE agent_tool_confirmations ADD COLUMN error_message VARCHAR(1000) NULL COMMENT ''execution or rejection reason'' AFTER response_json');

DROP PROCEDURE add_agent_tool_confirmation_column_if_missing;
