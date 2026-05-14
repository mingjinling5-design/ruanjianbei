package com.it.g.aifix.service.vector;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MilvusVectorStoreService implements VectorStoreService {

    private final MilvusProperties milvusProperties;
    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;

    public MilvusVectorStoreService(
            MilvusProperties milvusProperties,
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper
    ) {
        this.milvusProperties = milvusProperties;
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
    }

    @Override
    public void upsertChunks(Long documentId) {
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId));
        for (KnowledgeDocumentChunk chunk : chunks) {
            chunk.setVectorId("local-" + documentId + "-" + chunk.getChunkIndex());
            chunk.setVectorStatus(VectorStatus.INDEXED);
            chunkMapper.updateById(chunk);
        }

        KnowledgeDocument document = documentMapper.selectById(documentId);
        if (document != null) {
            document.setVectorStatus(VectorStatus.INDEXED);
            document.setVectorCollection(milvusProperties.collection());
            documentMapper.updateById(document);
        }
    }

    @Override
    public List<VectorSearchResult> search(List<Double> queryVector, Long deviceId, Integer topK) {
        return List.of();
    }

    @Override
    public List<VectorSearchResult> searchByText(String queryText, Long deviceId, Integer topK) {
        if (queryText == null || queryText.isBlank()) {
            return List.of();
        }
        List<KnowledgeDocument> documents = documentMapper.selectList(new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getReviewStatus, ReviewStatus.APPROVED)
                .eq(deviceId != null, KnowledgeDocument::getDeviceId, deviceId));
        Set<Long> documentIds = documents.stream().map(KnowledgeDocument::getId).collect(Collectors.toSet());
        if (documentIds.isEmpty()) {
            return List.of();
        }

        int limit = topK == null || topK <= 0 ? 5 : topK;
        return chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                        .in(KnowledgeDocumentChunk::getDocumentId, documentIds))
                .stream()
                .map(chunk -> new VectorSearchResult(
                        chunk.getDocumentId(),
                        chunk.getId(),
                        score(queryText, chunk.getChunkText()),
                        chunk.getChunkText()
                ))
                .filter(result -> result.score() > 0)
                .sorted(Comparator.comparing(VectorSearchResult::score).reversed())
                .limit(limit)
                .toList();
    }

    @Override
    public void deleteByDocumentId(Long documentId) {
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId));
        for (KnowledgeDocumentChunk chunk : chunks) {
            chunk.setVectorId(null);
            chunk.setVectorStatus(VectorStatus.NOT_INDEXED);
            chunkMapper.updateById(chunk);
        }
    }

    private double score(String queryText, String chunkText) {
        String query = queryText.toLowerCase(Locale.ROOT);
        String text = chunkText == null ? "" : chunkText.toLowerCase(Locale.ROOT);
        double score = text.contains(query) ? 1.0 : 0.0;
        for (String token : query.split("[\\s,，。.;；:：/\\\\|()（）\\[\\]{}<>《》!?！？]+")) {
            if (!token.isBlank() && text.contains(token)) {
                score += 0.2;
            }
        }
        return score;
    }
}
