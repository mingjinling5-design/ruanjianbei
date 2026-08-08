-- 以图搜图：知识图片增加“视觉向量”独立状态（与描述文本向量同生命周期、独立集合）
ALTER TABLE knowledge_document_images
    ADD COLUMN visual_vector_id VARCHAR(128) NULL AFTER vector_id,
    ADD COLUMN visual_vector_status VARCHAR(30) NOT NULL DEFAULT 'NOT_INDEXED' AFTER visual_vector_id,
    ADD KEY idx_kdi_visual_vector_status (visual_vector_status);
