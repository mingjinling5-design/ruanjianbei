ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS source_type VARCHAR(50) NOT NULL DEFAULT 'DOCUMENT_TEXT';
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS page_number INT;
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS section_title VARCHAR(255);
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS text_start_offset BIGINT;
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS text_end_offset BIGINT;
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS page_text_start_offset BIGINT;
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS page_text_end_offset BIGINT;
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS bbox_json JSON;
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS source_url VARCHAR(512);
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS anchor VARCHAR(255);
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS parser_name VARCHAR(100);
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS ocr_provider VARCHAR(100);
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS ocr_confidence DECIMAL(5,4);
ALTER TABLE knowledge_document_chunks ADD COLUMN IF NOT EXISTS metadata_json JSON;

CREATE INDEX IF NOT EXISTS idx_chunks_doc_page ON knowledge_document_chunks (document_id, page_number);
CREATE INDEX IF NOT EXISTS idx_chunks_doc_anchor ON knowledge_document_chunks (document_id, anchor);
CREATE INDEX IF NOT EXISTS idx_chunks_doc_offsets ON knowledge_document_chunks (document_id, text_start_offset, text_end_offset);
