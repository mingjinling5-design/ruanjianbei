ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS source_location VARCHAR(768);

CREATE INDEX IF NOT EXISTS idx_chunks_doc_source_location
    ON knowledge_document_chunks (document_id, source_location);
