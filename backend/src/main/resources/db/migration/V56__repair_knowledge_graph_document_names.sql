-- Historical graph rebuilds could persist document roots as literal question marks
-- when the runtime/database character sets were inconsistent. The document table
-- remains the source of truth for the root label.
UPDATE knowledge_graph_entities e
JOIN knowledge_documents d ON d.id = e.document_id
SET e.entity_name = d.title,
    e.normalized_name = LOWER(REPLACE(REPLACE(REPLACE(REPLACE(TRIM(d.title), ' ', ''), CHAR(9), ''), CHAR(10), ''), CHAR(13), ''))
WHERE e.entity_type = 'DOCUMENT'
  AND d.title IS NOT NULL
  AND TRIM(d.title) <> '';
