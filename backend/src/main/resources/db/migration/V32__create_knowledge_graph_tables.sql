-- V32: Lightweight knowledge graph nodes and edges for approved maintenance documents.
CREATE TABLE IF NOT EXISTS knowledge_graph_entities (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    document_id BIGINT NOT NULL,
    source_chunk_id BIGINT NULL,
    entity_type VARCHAR(40) NOT NULL,
    entity_name VARCHAR(255) NOT NULL,
    normalized_name VARCHAR(255) NOT NULL,
    metadata_json JSON NULL,
    confidence DOUBLE NOT NULL DEFAULT 0.5,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_graph_entity_document (document_id),
    KEY idx_graph_entity_name (normalized_name),
    KEY idx_graph_entity_type_name (entity_type, normalized_name),
    KEY idx_graph_entity_chunk (source_chunk_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识图谱实体';

CREATE TABLE IF NOT EXISTS knowledge_graph_relations (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    document_id BIGINT NOT NULL,
    source_chunk_id BIGINT NULL,
    subject_entity_id BIGINT NOT NULL,
    predicate VARCHAR(80) NOT NULL,
    object_entity_id BIGINT NOT NULL,
    confidence DOUBLE NOT NULL DEFAULT 0.5,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    KEY idx_graph_relation_document (document_id),
    KEY idx_graph_relation_subject (subject_entity_id),
    KEY idx_graph_relation_object (object_entity_id),
    UNIQUE KEY uk_graph_relation (document_id, subject_entity_id, predicate, object_entity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识图谱关系';
