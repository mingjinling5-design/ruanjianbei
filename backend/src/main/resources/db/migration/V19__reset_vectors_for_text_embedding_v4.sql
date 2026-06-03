UPDATE knowledge_document_chunks
SET vector_status = 'NOT_INDEXED',
    vector_id = NULL
WHERE vector_status = 'INDEXED';

UPDATE knowledge_document_images
SET vector_status = 'NOT_INDEXED',
    vector_id = NULL
WHERE vector_status = 'INDEXED';

UPDATE knowledge_documents
SET vector_status = 'NOT_INDEXED',
    vector_collection = NULL,
    vector_doc_key = NULL
WHERE vector_status = 'INDEXED';

INSERT INTO vector_index_tasks (
    document_id,
    image_id,
    task_type,
    task_status,
    retry_count,
    max_retry
)
SELECT DISTINCT d.id,
       NULL,
       'TEXT_CHUNK_INDEX',
       'PENDING',
       0,
       3
FROM knowledge_documents d
JOIN knowledge_document_chunks c ON c.document_id = d.id
WHERE d.deleted = 0
  AND d.review_status = 'APPROVED'
  AND d.parse_status = 'PARSED'
  AND NOT EXISTS (
      SELECT 1
      FROM vector_index_tasks t
      WHERE t.document_id = d.id
        AND t.image_id IS NULL
        AND t.task_type = 'TEXT_CHUNK_INDEX'
        AND t.task_status IN ('PENDING', 'RUNNING', 'RETRYING')
  );

INSERT INTO vector_index_tasks (
    document_id,
    image_id,
    task_type,
    task_status,
    retry_count,
    max_retry
)
SELECT i.document_id,
       i.id,
       'IMAGE_INDEX',
       'PENDING',
       0,
       3
FROM knowledge_document_images i
JOIN knowledge_documents d ON d.id = i.document_id
WHERE i.deleted = 0
  AND d.deleted = 0
  AND d.review_status = 'APPROVED'
  AND i.parse_status = 'PARSED'
  AND (i.description IS NOT NULL OR i.searchable_text IS NOT NULL)
  AND NOT EXISTS (
      SELECT 1
      FROM vector_index_tasks t
      WHERE t.document_id = i.document_id
        AND t.image_id = i.id
        AND t.task_type = 'IMAGE_INDEX'
        AND t.task_status IN ('PENDING', 'RUNNING', 'RETRYING')
  );
