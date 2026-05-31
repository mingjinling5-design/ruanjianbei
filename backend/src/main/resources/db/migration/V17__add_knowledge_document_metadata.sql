ALTER TABLE knowledge_documents
    ADD COLUMN metadata_json JSON NULL AFTER content_hash;
