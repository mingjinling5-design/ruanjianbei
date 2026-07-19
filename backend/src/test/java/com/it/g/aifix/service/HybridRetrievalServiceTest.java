package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.ai.rerank.NoopRerankService;
import com.it.g.aifix.service.ai.rerank.QwenRerankService;
import com.it.g.aifix.service.ai.rerank.RerankCandidate;
import com.it.g.aifix.service.ai.rerank.RerankResult;
import com.it.g.aifix.service.ai.rerank.RerankService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.ImageVectorSearchResult;
import com.it.g.aifix.service.vector.ImageVectorStoreService;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import com.it.g.aifix.service.vector.VectorSearchResult;
import com.it.g.aifix.service.vector.VectorStoreService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HybridRetrievalServiceTest {

    @Test
    void retrieveMergesTextAndImageEvidence() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("DX-2025 maintenance manual");

        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(100L);
        chunk.setDocumentId(10L);
        chunk.setChunkText("Align the fan bracket mark before tightening the bolts.");
        chunk.setPageNumber(8);
        chunk.setTextStartOffset(120L);
        chunk.setTextEndOffset(180L);
        chunk.setPageTextStartOffset(20L);
        chunk.setPageTextEndOffset(80L);
        chunk.setSourceUrl("/files/manual.pdf");
        chunk.setAnchor("page-8:text-20-80");
        chunk.setSourceType("PDF_NATIVE_TEXT");
        chunk.setParserName("pdfbox-text-stripper");

        KnowledgeDocumentImage image = new KnowledgeDocumentImage();
        image.setId(200L);
        image.setDocumentId(10L);
        image.setChunkId(100L);
        image.setImageUrl("/uploads/fan-bracket.png");
        image.setPageNo(8);
        image.setDescription("Fan bracket alignment mark and bolt sequence.");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(2))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.91D, chunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(2))).thenReturn(List.of(
                new ImageVectorSearchResult(10L, 200L, 100L, 8, image.getImageUrl(), "diagram", 0.88D, image.getDescription(), image.getDescription())
        ));
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectById(100L)).thenReturn(chunk);
        when(imageMapper.selectById(200L)).thenReturn(image);
        when(imageMapper.selectList(any())).thenReturn(List.of(image));

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("How to align the fan bracket?", (Long) null, 2, 2);

        assertThat(response.textEvidences()).anyMatch(evidence -> evidence.evidenceType() == RagEvidenceType.TEXT);
        assertThat(response.imageEvidences()).anyMatch(evidence -> evidence.evidenceType() == RagEvidenceType.IMAGE);
        assertThat(response.mergedEvidences()).hasSizeGreaterThanOrEqualTo(2);
        RagEvidence textEvidence = response.textEvidences().stream()
                .filter(evidence -> Long.valueOf(100L).equals(evidence.chunkId()))
                .findFirst()
                .orElseThrow();
        assertThat(textEvidence.pageNo()).isEqualTo(8);
        Map<?, ?> locator = (Map<?, ?>) textEvidence.metadata().get("locator");
        assertThat(locator.get("anchor")).isEqualTo("page-8:text-20-80");
        assertThat(locator.get("textStartOffset")).isEqualTo(120L);
        assertThat(textEvidence.sourceLocation().sourceUrl()).isEqualTo("/api/knowledge/documents/10/file");
        assertThat(textEvidence.sourceLocation().viewerUrl()).isEqualTo("/knowledge/viewer?documentId=10&page=8&chunkId=100&anchor=page-8%3Atext-20-80");
        assertThat(textEvidence.sourceLocation().sourceType()).isEqualTo("PDF_NATIVE_TEXT");
        RagEvidence imageEvidence = response.imageEvidences().stream()
                .filter(evidence -> Long.valueOf(200L).equals(evidence.imageId()))
                .findFirst()
                .orElseThrow();
        assertThat(imageEvidence.sourceLocation().sourceType()).isEqualTo("IMAGE_DESCRIPTION");
        assertThat(imageEvidence.sourceLocation().sourceUrl()).isEqualTo("/uploads/fan-bracket.png");
        assertThat(imageEvidence.sourceLocation().viewerUrl()).isEqualTo("/knowledge/viewer?documentId=10&page=8&chunkId=100&imageId=200");
    }

    @Test
    void retrieveKeepsKeywordEvidenceWhenVectorMissesExactToken() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("EX-M maintenance manual");

        KnowledgeDocumentChunk vectorChunk = new KnowledgeDocumentChunk();
        vectorChunk.setId(100L);
        vectorChunk.setDocumentId(10L);
        vectorChunk.setChunkText("General inspection steps.");

        KnowledgeDocumentChunk keywordChunk = new KnowledgeDocumentChunk();
        keywordChunk.setId(101L);
        keywordChunk.setDocumentId(10L);
        keywordChunk.setChunkText("M6 bolt tightening torque is 30N\u00b7m on EX-M units.");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(2))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.82D, vectorChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of());
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectById(100L)).thenReturn(vectorChunk);
        when(chunkMapper.selectById(101L)).thenReturn(keywordChunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        KeywordSearchService keywordSearchService = new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
            @Override
            public boolean hasExactMatchSignal(String query) {
                return true;
            }

            @Override
            public List<RagEvidence> searchTextChunks(String query, VectorSearchFilter filter, int topK) {
                return List.of(new RagEvidence(
                        RagEvidenceType.TEXT,
                        10L,
                        101L,
                        null,
                        document.getTitle(),
                        keywordChunk.getChunkText(),
                        null,
                        null,
                        1.0D,
                        Map.of("source", "keyword_text")
                ));
            }

            @Override
            public List<RagEvidence> searchImageDescriptions(String query, VectorSearchFilter filter, int topK) {
                return List.of();
            }
        };

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("M6 \u87ba\u6813\u626d\u77e9", (Long) null, 2, 1);

        assertThat(response.textEvidences()).anyMatch(evidence -> Long.valueOf(101L).equals(evidence.chunkId()));
        assertThat(response.mergedEvidences()).anyMatch(evidence -> Long.valueOf(101L).equals(evidence.chunkId()));
    }

    @Test
    void retrieveKeepsKeywordEvidenceWhenRerankScoreIsLow() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("Motorcycle engine manual");

        KnowledgeDocumentChunk keywordChunk = new KnowledgeDocumentChunk();
        keywordChunk.setId(101L);
        keywordChunk.setDocumentId(10L);
        keywordChunk.setChunkText("Spark plug replacement: remove the cap, loosen the spark plug, inspect the gap, and install the new plug.");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(2))).thenReturn(List.of());
        when(vectorStoreService.searchByText(any(), any(VectorSearchFilter.class), eq(2))).thenReturn(List.of());
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of());
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectById(101L)).thenReturn(keywordChunk);

        KeywordSearchService keywordSearchService = new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
            @Override
            public boolean hasExactMatchSignal(String query) {
                return true;
            }

            @Override
            public List<RagEvidence> searchTextChunks(String query, VectorSearchFilter filter, int topK) {
                return List.of(new RagEvidence(
                        RagEvidenceType.TEXT,
                        10L,
                        101L,
                        null,
                        document.getTitle(),
                        keywordChunk.getChunkText(),
                        null,
                        4,
                        1.0D,
                        Map.of("source", "keyword_text", "matchedKeywords", List.of("Spark plug"))
                ));
            }

            @Override
            public List<RagEvidence> searchExactTextChunks(String query, VectorSearchFilter filter, int topK) {
                return List.of();
            }

            @Override
            public List<RagEvidence> searchImageDescriptions(String query, VectorSearchFilter filter, int topK) {
                return List.of();
            }
        };

        RerankService lowScoreRerank = (query, candidates, topK) -> candidates.stream()
                .limit(topK)
                .map(candidate -> new RerankResult(candidate, 0.05D, 1))
                .toList();

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                lowScoreRerank,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("Spark plug replacement", (Long) null, 2, 1);

        assertThat(response.hasEvidence()).isTrue();
        assertThat(response.confidence()).isEqualTo(0.05D);
        assertThat(response.mergedEvidences()).anyMatch(evidence -> Long.valueOf(101L).equals(evidence.chunkId()));
    }

    @Test
    void retrieveDeduplicatesSameManualPageAcrossDuplicateDocuments() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        String samePageText = "3.3 Install the engine. Add engine oil and tighten drain bolts to the specified torque.";
        KnowledgeDocument firstDocument = new KnowledgeDocument();
        firstDocument.setId(3L);
        firstDocument.setTitle("Motorcycle engine manual");
        KnowledgeDocument secondDocument = new KnowledgeDocument();
        secondDocument.setId(4L);
        secondDocument.setTitle("Motorcycle engine manual");
        KnowledgeDocumentChunk firstChunk = new KnowledgeDocumentChunk();
        firstChunk.setId(301L);
        firstChunk.setDocumentId(3L);
        firstChunk.setChunkText(samePageText);
        firstChunk.setPageNumber(8);
        KnowledgeDocumentChunk secondChunk = new KnowledgeDocumentChunk();
        secondChunk.setId(401L);
        secondChunk.setDocumentId(4L);
        secondChunk.setChunkText(samePageText);
        secondChunk.setPageNumber(8);
        KeywordSearchService keywordSearchService = new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
            @Override
            public boolean hasExactMatchSignal(String query) {
                return true;
            }

            @Override
            public List<RagEvidence> searchTextChunks(String query, VectorSearchFilter filter, int topK) {
                return List.of(
                        new RagEvidence(RagEvidenceType.TEXT, 3L, 301L, null,
                                "Motorcycle engine manual", samePageText, null, 8, 1.0D,
                                Map.of("source", "keyword_text")),
                        new RagEvidence(RagEvidenceType.TEXT, 4L, 401L, null,
                                "Motorcycle engine manual", samePageText, null, 8, 0.98D,
                                Map.of("source", "keyword_text"))
                );
            }

            @Override
            public List<RagEvidence> searchImageDescriptions(String query, VectorSearchFilter filter, int topK) {
                return List.of();
            }
        };

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(5))).thenReturn(List.of());
        when(vectorStoreService.searchByText(any(), any(VectorSearchFilter.class), eq(5))).thenReturn(List.of());
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of());
        when(documentMapper.selectById(3L)).thenReturn(firstDocument);
        when(documentMapper.selectById(4L)).thenReturn(secondDocument);
        when(chunkMapper.selectById(301L)).thenReturn(firstChunk);
        when(chunkMapper.selectById(401L)).thenReturn(secondChunk);

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("install engine oil", (Long) null, 5, 1);

        assertThat(response.textEvidences()).hasSize(1);
        assertThat(response.mergedEvidences()).hasSize(1);
        assertThat(response.mergedEvidences().get(0).pageNo()).isEqualTo(8);
    }

    @Test
    void retrieveDropsEvidenceWhenTechnicalModelTokenIsUnsupported() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("DX-2025 maintenance manual");

        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(100L);
        chunk.setDocumentId(10L);
        chunk.setChunkText("DX-2025 E03 fan temperature rise: inspect airflow and fan harness first.");
        chunk.setPageNumber(3);

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(3))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.92D, chunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of());
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectById(100L)).thenReturn(chunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("ZZ-9999 专用校准参数是多少？", (Long) null, 3, 1);

        assertThat(response.hasEvidence()).isFalse();
        assertThat(response.textEvidences()).isEmpty();
        assertThat(response.imageEvidences()).isEmpty();
    }

    @Test
    void retrieveFiltersIndividualEvidenceMissingTechnicalConstraints() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        KnowledgeDocument dxDocument = new KnowledgeDocument();
        dxDocument.setId(10L);
        dxDocument.setTitle("DX-2025 maintenance manual");

        KnowledgeDocument unrelatedDocument = new KnowledgeDocument();
        unrelatedDocument.setId(20L);
        unrelatedDocument.setTitle("Generic engine manual");

        KnowledgeDocumentChunk dxChunk = new KnowledgeDocumentChunk();
        dxChunk.setId(100L);
        dxChunk.setDocumentId(10L);
        dxChunk.setChunkText("DX-2025 E03 temperature rise: inspect fan airflow first.");
        dxChunk.setPageNumber(3);

        KnowledgeDocumentChunk unrelatedChunk = new KnowledgeDocumentChunk();
        unrelatedChunk.setId(200L);
        unrelatedChunk.setDocumentId(20L);
        unrelatedChunk.setChunkText("General fan torque table for unrelated equipment.");
        unrelatedChunk.setPageNumber(8);

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(5))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.91D, dxChunk.getChunkText()),
                new VectorSearchResult(20L, 200L, 0.89D, unrelatedChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of());
        when(documentMapper.selectById(10L)).thenReturn(dxDocument);
        when(documentMapper.selectById(20L)).thenReturn(unrelatedDocument);
        when(chunkMapper.selectById(100L)).thenReturn(dxChunk);
        when(chunkMapper.selectById(200L)).thenReturn(unrelatedChunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("DX-2025 E03 温升异常先检查什么？", (Long) null, 5, 1);

        assertThat(response.hasEvidence()).isTrue();
        assertThat(response.textEvidences()).extracting(RagEvidence::chunkId).containsExactly(100L);
        assertThat(response.mergedEvidences()).extracting(RagEvidence::chunkId).containsExactly(100L);
    }

    @Test
    void retrieveAllowsMultipleTechnicalModelsAcrossSeparateEvidence() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        KnowledgeDocument dxDocument = new KnowledgeDocument();
        dxDocument.setId(10L);
        dxDocument.setTitle("DX-2025 maintenance manual");
        KnowledgeDocument vfDocument = new KnowledgeDocument();
        vfDocument.setId(20L);
        vfDocument.setTitle("VF-800 maintenance manual");

        KnowledgeDocumentChunk dxChunk = new KnowledgeDocumentChunk();
        dxChunk.setId(100L);
        dxChunk.setDocumentId(10L);
        dxChunk.setChunkText("DX-2025 fan and bearing inspection procedure.");
        KnowledgeDocumentChunk vfChunk = new KnowledgeDocumentChunk();
        vfChunk.setId(200L);
        vfChunk.setDocumentId(20L);
        vfChunk.setChunkText("VF-800 overload and cooling inspection procedure.");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(5))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.91D, dxChunk.getChunkText()),
                new VectorSearchResult(20L, 200L, 0.90D, vfChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of());
        when(documentMapper.selectById(10L)).thenReturn(dxDocument);
        when(documentMapper.selectById(20L)).thenReturn(vfDocument);
        when(chunkMapper.selectById(100L)).thenReturn(dxChunk);
        when(chunkMapper.selectById(200L)).thenReturn(vfChunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("DX-2025 与 VF-800 的检修重点分别是什么？", (Long) null, 5, 1);

        assertThat(response.hasEvidence()).isTrue();
        assertThat(response.mergedEvidences()).extracting(RagEvidence::chunkId).containsExactlyInAnyOrder(100L, 200L);
    }

    @Test
    void retrieveKeepsRetrievalScoreAndStoresRerankScoreSeparately() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("Pump manual");

        KnowledgeDocumentChunk firstChunk = new KnowledgeDocumentChunk();
        firstChunk.setId(100L);
        firstChunk.setDocumentId(10L);
        firstChunk.setChunkText("General inspection.");

        KnowledgeDocumentChunk secondChunk = new KnowledgeDocumentChunk();
        secondChunk.setId(101L);
        secondChunk.setDocumentId(10L);
        secondChunk.setChunkText("Reset the overload relay after checking the thermal trip.");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(2))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.9D, firstChunk.getChunkText()),
                new VectorSearchResult(10L, 101L, 0.7D, secondChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of());
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectById(100L)).thenReturn(firstChunk);
        when(chunkMapper.selectById(101L)).thenReturn(secondChunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        RerankService rerankService = (query, candidates, topK) -> IntStream.range(0, Math.min(topK, candidates.size()))
                .mapToObj(index -> {
                    RerankCandidate candidate = candidates.get(index);
                    double rerankScore = "TEXT:101".equals(candidate.id()) ? 0.99D : 0.1D;
                    return new RerankResult(candidate, rerankScore, index + 1);
                })
                .sorted((left, right) -> Double.compare(right.score(), left.score()))
                .toList();

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                rerankService,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("thermal trip reset", (Long) null, 2, 1);

        assertThat(response.mergedEvidences().get(0).chunkId()).isEqualTo(101L);
        assertThat(response.mergedEvidences().get(0).score()).isGreaterThan(0.0D);
        assertThat(response.mergedEvidences().get(0).metadata()).containsKey("retrievalScore");
        assertThat(response.mergedEvidences().get(0).metadata()).containsEntry("rerankScore", 0.99D);
    }

    @Test
    void retrieveFallsBackWhenRerankFails() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("Pump manual");

        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(100L);
        chunk.setDocumentId(10L);
        chunk.setChunkText("Inspect pressure switch wiring.");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.9D, chunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of());
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectById(100L)).thenReturn(chunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                (query, candidates, topK) -> {
                    throw new IllegalStateException("rerank unavailable");
                },
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("pressure switch", (Long) null, 1, 1);

        assertThat(response.mergedEvidences()).hasSize(1);
        assertThat(response.mergedEvidences().get(0).chunkId()).isEqualTo(100L);
        assertThat(response.mergedEvidences().get(0).metadata()).doesNotContainKey("rerankScore");
    }

    @Test
    void retrieveFallsBackWhenQwenRerankReturnsHttpError() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("Pump manual");

        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(100L);
        chunk.setDocumentId(10L);
        chunk.setChunkText("Inspect pressure switch wiring.");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.9D, chunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(1))).thenReturn(List.of());
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectById(100L)).thenReturn(chunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        try (LocalHttpErrorServer server = new LocalHttpErrorServer()) {
            HybridRetrievalService service = service(
                    embeddingModelService,
                    vectorStoreService,
                    imageVectorStoreService,
                    new QwenRerankService("test-api-key", "qwen3-rerank", server.endpoint(), 5, 0, new ObjectMapper()),
                    keywordSearchService,
                    documentMapper,
                    chunkMapper,
                    imageMapper
            );

            var response = service.retrieve("pressure switch", (Long) null, 1, 1);

            assertThat(response.mergedEvidences()).hasSize(1);
            assertThat(response.mergedEvidences().get(0).chunkId()).isEqualTo(100L);
            assertThat(response.mergedEvidences().get(0).score()).isGreaterThan(0.0D);
            assertThat(response.mergedEvidences().get(0).metadata()).doesNotContainKey("rerankScore");
            assertThat(server.requestCount()).isEqualTo(1);
        }
    }

    private HybridRetrievalService service(
            EmbeddingModelService embeddingModelService,
            VectorStoreService vectorStoreService,
            ImageVectorStoreService imageVectorStoreService,
            KeywordSearchService keywordSearchService,
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper
    ) {
        return new HybridRetrievalService(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                new NoopRerankService(),
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper,
                new ObjectMapper(),
                new RagSourceLocationFactory(new ObjectMapper())
        );
    }

    private HybridRetrievalService service(
            EmbeddingModelService embeddingModelService,
            VectorStoreService vectorStoreService,
            ImageVectorStoreService imageVectorStoreService,
            RerankService rerankService,
            KeywordSearchService keywordSearchService,
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper
    ) {
        return new HybridRetrievalService(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                rerankService,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper,
                new ObjectMapper(),
                new RagSourceLocationFactory(new ObjectMapper())
        );
    }

    private KeywordSearchService emptyKeywordSearchService(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper
    ) {
        return new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
            @Override
            public boolean hasExactMatchSignal(String query) {
                return false;
            }

            @Override
            public List<RagEvidence> searchTextChunks(String query, VectorSearchFilter filter, int topK) {
                return List.of();
            }

            @Override
            public List<RagEvidence> searchImageDescriptions(String query, VectorSearchFilter filter, int topK) {
                return List.of();
            }
        };
    }

    static class LocalHttpErrorServer implements AutoCloseable {

        private final HttpServer server;
        private int requestCount;

        LocalHttpErrorServer() {
            try {
                this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to create local HTTP server", exception);
            }
            this.server.createContext("/rerank", exchange -> {
                requestCount++;
                byte[] bytes = "{\"message\":\"rerank unavailable\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(500, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            this.server.start();
        }

        String endpoint() {
            return "http://127.0.0.1:" + server.getAddress().getPort() + "/rerank";
        }

        int requestCount() {
            return requestCount;
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
