package com.it.g.aifix.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 文档解析提交后的异步辅助操作（知识图谱重建等）。
 * 独立 Bean + 独立线程池，避免在长事务内执行规则匹配等慢操作。
 */
@Service
public class DocumentIndexingAsyncService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIndexingAsyncService.class);

    private final KnowledgeGraphService knowledgeGraphService;

    public DocumentIndexingAsyncService(KnowledgeGraphService knowledgeGraphService) {
        this.knowledgeGraphService = knowledgeGraphService;
    }

    @Async("aifixTaskExecutor")
    public void rebuildKnowledgeGraph(Long documentId) {
        if (documentId == null || knowledgeGraphService == null) {
            return;
        }
        try {
            Map<String, Object> graph = knowledgeGraphService.rebuildDocument(documentId);
            log.info("Rebuilt knowledge graph for document {}: {} entities, {} relations",
                    documentId, graph.get("entityCount"), graph.get("relationCount"));
        } catch (Exception exception) {
            log.warn("Knowledge graph rebuild failed for document {}: {}",
                    documentId, exception.getMessage() == null
                            ? exception.getClass().getSimpleName()
                            : exception.getMessage());
        }
    }
}