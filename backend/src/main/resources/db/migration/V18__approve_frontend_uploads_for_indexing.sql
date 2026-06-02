UPDATE knowledge_documents
SET review_status = 'APPROVED',
    approved_at = COALESCE(approved_at, NOW())
WHERE deleted = 0
  AND UPPER(source_type) = 'FRONTEND_UPLOAD'
  AND review_status <> 'APPROVED';

INSERT INTO vector_index_tasks (
    document_id,
    image_id,
    task_type,
    task_status,
    retry_count,
    max_retry
)
SELECT d.id,
       NULL,
       'DOCUMENT_PARSE',
       'PENDING',
       0,
       3
FROM knowledge_documents d
WHERE d.deleted = 0
  AND UPPER(d.source_type) = 'FRONTEND_UPLOAD'
  AND d.review_status = 'APPROVED'
  AND (d.parse_status IN ('UPLOADED', 'PARSE_FAILED') OR d.vector_status IN ('NOT_INDEXED', 'FAILED'))
  AND NOT EXISTS (
      SELECT 1
      FROM vector_index_tasks t
      WHERE t.document_id = d.id
        AND t.task_type = 'DOCUMENT_PARSE'
  );
