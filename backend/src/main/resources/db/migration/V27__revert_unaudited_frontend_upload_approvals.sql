UPDATE knowledge_documents
SET review_status = 'PENDING',
    approved_at = NULL,
    vector_status = 'NOT_INDEXED'
WHERE deleted = 0
  AND UPPER(source_type) = 'FRONTEND_UPLOAD'
  AND review_status = 'APPROVED'
  AND NOT EXISTS (
      SELECT 1
      FROM audit_records a
      WHERE a.document_id = knowledge_documents.id
        AND a.to_status = 'APPROVED'
  );
