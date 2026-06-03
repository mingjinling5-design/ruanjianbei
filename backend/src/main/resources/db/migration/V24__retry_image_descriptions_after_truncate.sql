UPDATE vector_index_tasks
SET task_status = 'PENDING',
    retry_count = 0,
    error_message = NULL,
    started_at = NULL,
    finished_at = NULL,
    updated_at = CURRENT_TIMESTAMP
WHERE task_type = 'IMAGE_DESCRIBE'
  AND task_status IN ('FAILED', 'RUNNING');
