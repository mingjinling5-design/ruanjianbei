ALTER TABLE knowledge_libraries
    ADD COLUMN device_type VARCHAR(80) NULL AFTER description;

UPDATE knowledge_libraries
SET device_type = '通用设备'
WHERE device_type IS NULL OR device_type = '';
