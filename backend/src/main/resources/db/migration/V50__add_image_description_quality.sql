-- 图片描述质量自评结果（HIGH/MEDIUM/LOW/UNKNOWN），供管理员识别低置信描述并触发重新生成
ALTER TABLE knowledge_document_images
    ADD COLUMN description_quality VARCHAR(32) NULL COMMENT 'description quality from LLM self assessment' AFTER description;
