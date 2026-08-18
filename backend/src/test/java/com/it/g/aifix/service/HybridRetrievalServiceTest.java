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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.mockito.ArgumentMatchers;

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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.91D, chunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.82D, vectorChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(vectorStoreService.searchByText(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(vectorStoreService.searchByText(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.92D, chunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
    void retrieveDoesNotTreatInjectedDeviceModelAsUserConstraint() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setDeviceId(11L);
        document.setTitle("Pump maintenance procedure");

        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(100L);
        chunk.setDocumentId(10L);
        chunk.setChunkText("Inspect pump bearing lubrication and vibration before restart.");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.92D, chunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20)))
                .thenReturn(List.of());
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

        var response = service.retrieve(
                "pump vibration\n设备型号：DX-2025",
                "pump vibration",
                11L,
                3,
                1
        );

        assertThat(response.hasEvidence()).isTrue();
        assertThat(response.mergedEvidences()).extracting(RagEvidence::chunkId).containsExactly(100L);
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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.91D, dxChunk.getChunkText()),
                new VectorSearchResult(20L, 200L, 0.89D, unrelatedChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.91D, dxChunk.getChunkText()),
                new VectorSearchResult(20L, 200L, 0.90D, vfChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.9D, firstChunk.getChunkText()),
                new VectorSearchResult(10L, 101L, 0.7D, secondChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.9D, chunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
        // 远程 rerank 失败必须自动降级到内置 LocalLexicalRerankService，而不是返回原始 RRF 顺序。
        assertThat(response.mergedEvidences().get(0).metadata()).containsKey("rerankScore");
        assertThat(response.mergedEvidences().get(0).metadata()).containsKey("rerankRank");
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
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(10L, 100L, 0.9D, chunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
            // DashScope rerank 返回 HTTP 错误时必须降级到内置 LocalLexicalRerankService。
            assertThat(response.mergedEvidences().get(0).metadata()).containsKey("rerankScore");
            assertThat(server.requestCount()).isEqualTo(1);
        }
    }

    @Test
    void retrieveMotorcycleSparkPlugKeepsManualPage3AndExcludesAiFeedbackExplosion() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument manual = new KnowledgeDocument();
        manual.setId(3L);
        manual.setTitle("摩托车发动机维修手册");
        manual.setSourceType("PDF_NATIVE_TEXT");

        KnowledgeDocument feedback = new KnowledgeDocument();
        feedback.setId(11L);
        feedback.setTitle("AI修正知识：发动机爆炸反馈");
        feedback.setSourceType("AI_FEEDBACK");

        KnowledgeDocumentChunk tocChunk = chunk(3L, 3L, 1, "目录\n第一章 发动机拆装\n第二章 电气系统检修\n第三章 润滑系统");
        KnowledgeDocumentChunk sparkPlugChunk = chunk(3L, 4L, 2, "火花塞更换步骤：\n1. 熄火并等待发动机冷却。\n2. 拆下高压帽。\n3. 使用专用火花塞套筒拆下旧火花塞。");
        KnowledgeDocumentChunk gapChunk = chunk(3L, 5L, 3, "火花塞间隙与安装：\n检查火花塞间隙标准值 0.7～0.9 mm。\n安装火花塞拧紧扭矩 20 ± 2 N·m。");
        KnowledgeDocumentChunk explosionChunk = chunk(11L, 89L, 1, "问题：发动机爆炸是什么原因？\n修正答案：记录爆炸时间、现象并请审核该回答。当前知识库无直接证据。");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(11L, 89L, 0.95D, explosionChunk.getChunkText()),
                new VectorSearchResult(3L, 4L, 0.90D, sparkPlugChunk.getChunkText()),
                new VectorSearchResult(3L, 5L, 0.88D, gapChunk.getChunkText()),
                new VectorSearchResult(3L, 3L, 0.80D, tocChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(documentMapper.selectById(3L)).thenReturn(manual);
        when(documentMapper.selectById(11L)).thenReturn(feedback);
        when(chunkMapper.selectById(3L)).thenReturn(tocChunk);
        when(chunkMapper.selectById(4L)).thenReturn(sparkPlugChunk);
        when(chunkMapper.selectById(5L)).thenReturn(gapChunk);
        when(chunkMapper.selectById(89L)).thenReturn(explosionChunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        KeywordSearchService keywordSearchService = new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
            @Override
            public boolean hasExactMatchSignal(String query) {
                return false;
            }

            @Override
            public List<RagEvidence> searchTextChunks(String query, VectorSearchFilter filter, int topK) {
                return List.of(
                        new RagEvidence(RagEvidenceType.TEXT, 3L, 5L, null,
                                manual.getTitle(), gapChunk.getChunkText(), null, 3, 1.0D,
                                Map.of("source", "keyword_text")),
                        new RagEvidence(RagEvidenceType.TEXT, 11L, 89L, null,
                                feedback.getTitle(), explosionChunk.getChunkText(), null, 1, 0.9D,
                                Map.of("source", "keyword_text"))
                );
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

        var response = service.retrieve("摩托车火花塞如何更换", (Long) null, 5, 3);

        assertThat(response.hasEvidence()).isTrue();
        // 最终证据包含 chunk 5 / 第 3 页（火花塞间隙 0.7～0.9 mm、扭矩 20 ± 2 N·m）。
        assertThat(response.mergedEvidences())
                .filteredOn(evidence -> Long.valueOf(5L).equals(evidence.chunkId()))
                .first()
                .satisfies(evidence -> {
                    assertThat(evidence.pageNo()).isEqualTo(3);
                    assertThat(evidence.content()).contains("0.7～0.9 mm");
                });
        // AI_FEEDBACK 只能作为补充证据；存在匹配手册时不得进入最终证据集，不得采用爆炸反馈。
        assertThat(response.mergedEvidences())
                .extracting(RagEvidence::chunkId)
                .contains(5L)
                .doesNotContain(89L);
        assertThat(response.mergedEvidences().get(0).chunkId()).isNotEqualTo(89L);
    }

    @Test
    void retrieveNumericSectionIndexIsRankedBelowSubstantiveSection() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument manual = new KnowledgeDocument();
        manual.setId(3L);
        manual.setTitle("摩托车发动机维修手册");
        manual.setSourceType("PDF_NATIVE_TEXT");

        KnowledgeDocumentChunk indexChunk = chunk(3L, 30L, 1,
                "1.1 发动机概述\n1.2 检查火花塞\n1.3 安装火花塞\n1.4 测量压缩压力");
        KnowledgeDocumentChunk answerChunk = chunk(3L, 31L, 3,
                "1.2 检查火花塞\n检查火花塞电极并测量间隙，标准值为 0.7～0.9 mm。");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(3L, 30L, 0.99D, indexChunk.getChunkText()),
                new VectorSearchResult(3L, 31L, 0.80D, answerChunk.getChunkText())
        ));
        when(vectorStoreService.searchByText(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20)))
                .thenReturn(List.of());
        when(documentMapper.selectById(3L)).thenReturn(manual);
        when(chunkMapper.selectById(30L)).thenReturn(indexChunk);
        when(chunkMapper.selectById(31L)).thenReturn(answerChunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper),
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("如何检查火花塞？", (Long) null, 5, 3);

        assertThat(response.mergedEvidences()).isNotEmpty();
        assertThat(response.mergedEvidences().get(0).chunkId()).isEqualTo(31L);
        assertThat(response.mergedEvidences().get(0).content()).contains("0.7～0.9 mm");
    }

    @Test
    void retrieveHowToInstallEngineKeepsManualPage8InTopTwo() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument manual = new KnowledgeDocument();
        manual.setId(3L);
        manual.setTitle("摩托车发动机维修手册");
        manual.setSourceType("PDF_NATIVE_TEXT");

        KnowledgeDocument feedback = new KnowledgeDocument();
        feedback.setId(11L);
        feedback.setTitle("AI修正知识：发动机爆炸反馈");
        feedback.setSourceType("AI_FEEDBACK");

        KnowledgeDocumentChunk tocChunk = chunk(3L, 3L, 1, "目录\n第一章 发动机拆装\n第二章 电气系统检修\n第三章 润滑系统");
        KnowledgeDocumentChunk sparkPlugChunk = chunk(3L, 4L, 2, "火花塞更换步骤：\n1. 熄火并等待发动机冷却。\n2. 拆下高压帽。");
        KnowledgeDocumentChunk gapChunk = chunk(3L, 5L, 3, "火花塞间隙标准值 0.7～0.9 mm。安装扭矩 20 ± 2 N·m。");
        KnowledgeDocumentChunk valveChunk = chunk(3L, 6L, 4, "气门间隙调整步骤与测量方法。");
        KnowledgeDocumentChunk oilChunk = chunk(3L, 7L, 5, "机油加注量检查与更换机油。");
        KnowledgeDocumentChunk installChunk = chunk(3L, 10L, 8, "发动机安装（按拆卸反序）：\n1. 按拆卸的逆序安装发动机。\n2. 复核放油螺栓、放水螺栓拧紧扭矩。\n3. 加注规定标号机油至标准油位。");
        KnowledgeDocumentChunk explosionChunk = chunk(11L, 89L, 1, "问题：发动机爆炸是什么原因？\n修正答案：记录爆炸时间、现象并请审核该回答。");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(11L, 89L, 0.95D, explosionChunk.getChunkText()),
                new VectorSearchResult(3L, 4L, 0.90D, sparkPlugChunk.getChunkText()),
                new VectorSearchResult(3L, 5L, 0.88D, gapChunk.getChunkText()),
                new VectorSearchResult(3L, 7L, 0.85D, oilChunk.getChunkText()),
                new VectorSearchResult(3L, 6L, 0.83D, valveChunk.getChunkText()),
                new VectorSearchResult(3L, 10L, 0.80D, installChunk.getChunkText()),
                new VectorSearchResult(3L, 3L, 0.70D, tocChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(documentMapper.selectById(3L)).thenReturn(manual);
        when(documentMapper.selectById(11L)).thenReturn(feedback);
        when(chunkMapper.selectById(3L)).thenReturn(tocChunk);
        when(chunkMapper.selectById(4L)).thenReturn(sparkPlugChunk);
        when(chunkMapper.selectById(5L)).thenReturn(gapChunk);
        when(chunkMapper.selectById(6L)).thenReturn(valveChunk);
        when(chunkMapper.selectById(7L)).thenReturn(oilChunk);
        when(chunkMapper.selectById(10L)).thenReturn(installChunk);
        when(chunkMapper.selectById(89L)).thenReturn(explosionChunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        KeywordSearchService keywordSearchService = new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
            @Override
            public boolean hasExactMatchSignal(String query) {
                return false;
            }

            @Override
            public List<RagEvidence> searchTextChunks(String query, VectorSearchFilter filter, int topK) {
                return List.of(
                        new RagEvidence(RagEvidenceType.TEXT, 3L, 10L, null,
                                manual.getTitle(), installChunk.getChunkText(), null, 8, 1.0D,
                                Map.of("source", "keyword_text")),
                        new RagEvidence(RagEvidenceType.TEXT, 11L, 89L, null,
                                feedback.getTitle(), explosionChunk.getChunkText(), null, 1, 0.9D,
                                Map.of("source", "keyword_text"))
                );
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

        var response = service.retrieve("如何安装发动机？", (Long) null, 5, 3);

        assertThat(response.hasEvidence()).isTrue();
        // 最终前两条必须包含 chunk 10 / 第 8 页（按拆卸反序安装、扭矩复核、机油加注）。
        assertThat(response.mergedEvidences().stream().limit(2))
                .extracting(RagEvidence::chunkId)
                .contains(10L);
        assertThat(response.mergedEvidences())
                .filteredOn(evidence -> Long.valueOf(10L).equals(evidence.chunkId()))
                .first()
                .satisfies(evidence -> {
                    assertThat(evidence.pageNo()).isEqualTo(8);
                    assertThat(evidence.content()).contains("按拆卸");
                });
        assertThat(response.mergedEvidences())
                .extracting(RagEvidence::chunkId)
                .doesNotContain(89L);
    }

    @Test
    void retrieveExcludesCaseExperienceWhenManualEvidenceExists() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument manual = new KnowledgeDocument();
        manual.setId(3L);
        manual.setTitle("摩托车发动机维修手册");
        manual.setSourceType("PDF_NATIVE_TEXT");

        KnowledgeDocument caseDoc = new KnowledgeDocument();
        caseDoc.setId(19L);
        caseDoc.setTitle("VF-800 变频器 sgs处理复盘");
        caseDoc.setSourceType("CASE");

        KnowledgeDocumentChunk manualChunk = chunk(3L, 5L, 3, "火花塞间隙标准值 0.7～0.9 mm，安装扭矩 20 ± 2 N·m。");
        KnowledgeDocumentChunk caseChunk = chunk(19L, 91L, null, "设备：VF-800 变频器\n故障现象：sgs\n处理过程：sdgsdg\n经验总结：现场人员已完成处理记录提交，等待管理员审核。\n关联工单：WO20260609125137FEACB0F4");

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(19L, 91L, 0.96D, caseChunk.getChunkText()),
                new VectorSearchResult(3L, 5L, 0.85D, manualChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(documentMapper.selectById(3L)).thenReturn(manual);
        when(documentMapper.selectById(19L)).thenReturn(caseDoc);
        when(chunkMapper.selectById(5L)).thenReturn(manualChunk);
        when(chunkMapper.selectById(91L)).thenReturn(caseChunk);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        KeywordSearchService keywordSearchService = new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
            @Override
            public boolean hasExactMatchSignal(String query) {
                return false;
            }

            @Override
            public List<RagEvidence> searchTextChunks(String query, VectorSearchFilter filter, int topK) {
                return List.of(
                        new RagEvidence(RagEvidenceType.TEXT, 19L, 91L, null,
                                caseDoc.getTitle(), caseChunk.getChunkText(), null, null, 1.0D,
                                Map.of("source", "keyword_text")),
                        new RagEvidence(RagEvidenceType.TEXT, 3L, 5L, null,
                                manual.getTitle(), manualChunk.getChunkText(), null, 3, 0.6D,
                                Map.of("source", "keyword_text"))
                );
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

        var response = service.retrieve("这个工单的故障该怎么处理？", (Long) null, 5, 3);

        assertThat(response.hasEvidence()).isTrue();
        // 存在手册证据时，CASE 复盘只能作为补充证据，不得排到手册前面。
        assertThat(response.mergedEvidences())
                .extracting(RagEvidence::chunkId)
                .contains(5L)
                .doesNotContain(91L);
    }

    @Test
    void retrieveWithImageIntentMergesVisualTextTowerHits() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("摩托车发动机维修手册");
        document.setSourceType("PDF_NATIVE_TEXT");
        KnowledgeDocumentImage image = new KnowledgeDocumentImage();
        image.setId(200L);
        image.setDocumentId(10L);
        image.setImageUrl("/files/img.png");
        image.setPageNo(3);
        image.setDescription("火花塞结构示意图");
        image.setDeleted(0);

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(vectorStoreService.searchByText(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(imageMapper.selectById(200L)).thenReturn(image);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );
        VisualImageSearchService visualImageSearchService = mock(VisualImageSearchService.class);
        when(visualImageSearchService.searchByText(anyString(), ArgumentMatchers.<Long>any(), anyInt()))
                .thenReturn(List.of(new ImageVectorSearchResult(
                        10L, 200L, null, 3, image.getImageUrl(), "diagram", 0.9D, "desc", "desc")));
        service.setVisualImageSearchService(visualImageSearchService);

        var response = service.retrieve("火花塞结构示意图", (Long) null, 5, 3);

        assertThat(response.imageEvidences())
                .anyMatch(evidence -> Long.valueOf(200L).equals(evidence.imageId()));
        verify(visualImageSearchService).searchByText(anyString(), isNull(Long.class), anyInt());
    }

    @Test
    void retrieveWithoutImageIntentSkipsVisualTextTower() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KeywordSearchService keywordSearchService = emptyKeywordSearchService(documentMapper, chunkMapper, imageMapper);

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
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
        VisualImageSearchService visualImageSearchService = mock(VisualImageSearchService.class);
        service.setVisualImageSearchService(visualImageSearchService);

        service.retrieve("如何更换火花塞", (Long) null, 5, 3);

        verify(visualImageSearchService, never()).searchByText(anyString(), ArgumentMatchers.<Long>any(), anyInt());
    }

    @Test
    void retrieveKeepsExplicitlyMatchedImagesEvenWhenTextPagesDiffer() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument manual = new KnowledgeDocument();
        manual.setId(3L);
        manual.setTitle("变频器维修手册");
        manual.setSourceType("PDF_NATIVE_TEXT");
        KnowledgeDocumentChunk textChunk = chunk(3L, 5L, 3, "五.保护及故障代码汇总");
        KnowledgeDocumentChunk tablePageChunk = chunk(3L, 6L, 20, "五.保护及故障代码汇总");
        KnowledgeDocumentImage tableImage = new KnowledgeDocumentImage();
        tableImage.setId(305L);
        tableImage.setDocumentId(3L);
        tableImage.setImageUrl("/files/table.png");
        tableImage.setPageNo(20);
        tableImage.setDescription("传感器温度阻值表：-10度 22.671 KOhm，13度对应阻值见表格数据");
        tableImage.setDeleted(0);

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(3L, 5L, 0.9D, textChunk.getChunkText())
        ));
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(documentMapper.selectById(3L)).thenReturn(manual);
        when(chunkMapper.selectById(5L)).thenReturn(textChunk);
        when(chunkMapper.selectById(6L)).thenReturn(tablePageChunk);
        when(chunkMapper.selectList(any())).thenReturn(List.of(tablePageChunk));
        when(imageMapper.selectById(305L)).thenReturn(tableImage);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        KeywordSearchService keywordSearchService = new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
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
                return List.of(new RagEvidence(
                        RagEvidenceType.IMAGE, 3L, null, 305L,
                        manual.getTitle(), tableImage.getDescription(), tableImage.getImageUrl(), 20, 1.0D,
                        Map.of("source", "keyword_image")
                ));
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

        // 无图片意图，文本证据在第 3 页，但关键词明确命中的第 20 页表格图片必须保留。
        var response = service.retrieve("13度时传感器阻值是多少？", (Long) null, 5, 3);

        assertThat(response.imageEvidences())
                .anyMatch(evidence -> Long.valueOf(305L).equals(evidence.imageId())
                        && Integer.valueOf(20).equals(evidence.pageNo()));
        assertThat(response.mergedEvidences())
                .anyMatch(evidence -> Long.valueOf(305L).equals(evidence.imageId()));
        // 图片描述已合成为第 20 页的文本证据，表格数据可进入提示词文本证据。
        assertThat(response.textEvidences())
                .anyMatch(evidence -> evidence.evidenceType() == RagEvidenceType.TEXT
                        && Long.valueOf(6L).equals(evidence.chunkId())
                        && Integer.valueOf(20).equals(evidence.pageNo())
                        && evidence.content().contains("22.671"));
    }

    @Test
    void retrieveKeepsSynthesizedTablePageOnTopWhenCrowdedByGenericHits() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument manual = new KnowledgeDocument();
        manual.setId(3L);
        manual.setTitle("变频器维修手册");
        manual.setSourceType("PDF_NATIVE_TEXT");
        KnowledgeDocumentChunk tablePageChunk = chunk(3L, 6L, 20, "五.保护及故障代码汇总");
        KnowledgeDocumentImage tableImage = new KnowledgeDocumentImage();
        tableImage.setId(305L);
        tableImage.setDocumentId(3L);
        tableImage.setImageUrl("/files/table.png");
        tableImage.setPageNo(20);
        tableImage.setDescription("这是一张传感器温度阻值表：14度对应阻值 7.760 KOhm，两端电压 3.017V");
        tableImage.setDeleted(0);
        KnowledgeDocumentImage exhaustTableImage = new KnowledgeDocumentImage();
        exhaustTableImage.setId(306L);
        exhaustTableImage.setDocumentId(3L);
        exhaustTableImage.setImageUrl("/files/exhaust-table.png");
        exhaustTableImage.setPageNo(20);
        exhaustTableImage.setDescription("这是一张排气传感器阻值表：温度范围60到120度，100度包含在范围内");
        exhaustTableImage.setDeleted(0);

        // 30 个同时出现在向量与关键词两路召回里的“接线/通用”候选，RRF 融合分高于合成证据，
        // 旧逻辑会在融合裁剪（20 条）或重排候选裁剪时把含答案的表格页拦掉。
        List<VectorSearchResult> vectorResults = new ArrayList<>();
        List<RagEvidence> keywordResults = new ArrayList<>();
        for (int index = 0; index < 30; index++) {
            long chunkId = 100L + index;
            KnowledgeDocumentChunk genericChunk = chunk(3L, chunkId, 3 + index, "电控接线说明：传感器线缆连接与端子定义");
            vectorResults.add(new VectorSearchResult(3L, chunkId, 0.95D, genericChunk.getChunkText()));
            keywordResults.add(new RagEvidence(
                    RagEvidenceType.TEXT, 3L, chunkId, null,
                    manual.getTitle(), genericChunk.getChunkText(), null, 3 + index, 1.0D,
                    Map.of("source", "keyword_text")
            ));
            when(chunkMapper.selectById(chunkId)).thenReturn(genericChunk);
        }
        when(chunkMapper.selectById(6L)).thenReturn(tablePageChunk);
        when(chunkMapper.selectList(any())).thenReturn(List.of(tablePageChunk));
        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(vectorResults);
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(documentMapper.selectById(3L)).thenReturn(manual);
        when(imageMapper.selectById(305L)).thenReturn(tableImage);
        when(imageMapper.selectList(any())).thenReturn(List.of());

        KeywordSearchService keywordSearchService = new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
            @Override
            public boolean hasExactMatchSignal(String query) {
                return false;
            }

            @Override
            public List<RagEvidence> searchTextChunks(String query, VectorSearchFilter filter, int topK) {
                return keywordResults;
            }

            @Override
            public List<RagEvidence> searchImageDescriptions(String query, VectorSearchFilter filter, int topK) {
                return List.of(
                        new RagEvidence(
                                RagEvidenceType.IMAGE, 3L, null, 305L,
                                manual.getTitle(), tableImage.getDescription(), tableImage.getImageUrl(), 20, 1.0D,
                                Map.of("source", "keyword_image", "matchedKeywords", List.of("传感器", "14", "阻值"))
                        ),
                        new RagEvidence(
                                RagEvidenceType.IMAGE, 3L, null, 306L,
                                manual.getTitle(), exhaustTableImage.getDescription(), exhaustTableImage.getImageUrl(), 20, 1.0D,
                                Map.of("source", "keyword_image", "matchedKeywords", List.of("排气", "传感器", "阻值"))
                        )
                );
            }
        };

        // 词法重排把合成表格页排在末尾且只返回 topN：显式命中证据必须靠重排分下限保留。
        RerankService cappingRerank = (query, candidates, topK) -> candidates.stream()
                .limit(topK)
                .map(candidate -> new RerankResult(candidate, 0.05D, 1))
                .toList();

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                cappingRerank,
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("传感器14度的阻值是多少？", (Long) null, 5, 3);

        List<RagEvidence> synthesized = response.mergedEvidences().stream()
                .filter(evidence -> evidence.evidenceType() == RagEvidenceType.TEXT
                        && Long.valueOf(6L).equals(evidence.chunkId())
                        && Integer.valueOf(20).equals(evidence.pageNo())
                        && evidence.content().contains("7.760"))
                .toList();
        // 答案页的合成文本证据必须存活到最终证据集，且排在最前。
        assertThat(synthesized).isNotEmpty();
        assertThat(response.mergedEvidences().get(0)).isSameAs(synthesized.get(0));
        // 同页多张表（温度阻值表 + 排气传感器阻值表）的描述必须合并进同一条合成证据。
        assertThat(synthesized.get(0).content()).contains("排气传感器阻值表");
        // 引用口径（最终顺序前 3 条文本）同样以答案页为首。
        assertThat(response.mergedEvidences().stream()
                .filter(evidence -> evidence.evidenceType() == RagEvidenceType.TEXT)
                .limit(3).findFirst().orElseThrow().chunkId()).isEqualTo(6L);
    }

    @Test
    void retrieveSkipsSynthesizedImageTextWhenPageHasSubstantialTextChunk() {
        EmbeddingModelService embeddingModelService = mock(EmbeddingModelService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        ImageVectorStoreService imageVectorStoreService = mock(ImageVectorStoreService.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument manual = new KnowledgeDocument();
        manual.setId(3L);
        manual.setTitle("摩托车发动机维修手册");
        manual.setSourceType("PDF_NATIVE_TEXT");
        // 第 3 页有实质正文（火花塞检查/安装步骤与标准值），页面附带关键词命中的示意图。
        KnowledgeDocumentChunk sparkPlugChunk = chunk(3L, 190L, 3,
                "1.2 检查火花塞 用塞尺测量火花塞间隙a，超出范围须更换火花塞。间隙标准值：0.7～0.9 mm。1.3 安装火花塞 顺时针拧紧3圈预紧，再转1/4圈，或用定扭扳手拧紧至20±2 N·m。");
        KnowledgeDocumentChunk engineRenderChunk = chunk(3L, 195L, 7,
                "2. 排放冷却液 拆下水泵盖上的放水螺栓，让冷却液自动流出。3. 松开发动机安装螺栓。");
        KnowledgeDocumentImage renderImage = new KnowledgeDocumentImage();
        renderImage.setId(201L);
        renderImage.setDocumentId(3L);
        renderImage.setPageNo(7);
        renderImage.setImageUrl("/files/page-7-render.png");
        renderImage.setDescription("这是一张摩托车发动机及周围部件的渲染图，重点展示了火花塞的安装位置。");
        renderImage.setDeleted(0);

        when(embeddingModelService.embedText(any())).thenReturn(List.of(0.1D, 0.2D, 0.3D));
        when(vectorStoreService.search(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of(
                new VectorSearchResult(3L, 190L, 0.92D, sparkPlugChunk.getChunkText())
        ));
        when(vectorStoreService.searchByText(any(), any(VectorSearchFilter.class), eq(20))).thenReturn(List.of());
        when(imageVectorStoreService.searchByTextEmbedding(any(), any(VectorSearchFilter.class), eq(20)))
                .thenReturn(List.of());
        when(documentMapper.selectById(3L)).thenReturn(manual);
        when(chunkMapper.selectById(190L)).thenReturn(sparkPlugChunk);
        when(chunkMapper.selectById(195L)).thenReturn(engineRenderChunk);
        when(imageMapper.selectById(201L)).thenReturn(renderImage);
        when(imageMapper.selectList(any())).thenReturn(List.of(renderImage));

        // 关键词命中第 7 页示意图（仅提及“火花塞”），但该页有实质正文（269 字）——不得合成。
        KeywordSearchService keywordSearchService = new KeywordSearchService(documentMapper, chunkMapper, imageMapper) {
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
                return List.of(new RagEvidence(
                        RagEvidenceType.IMAGE, 3L, null, 201L,
                        manual.getTitle(), renderImage.getDescription(), renderImage.getImageUrl(), 7, 0.9D,
                        Map.of("source", "keyword_image", "matchedKeywords", List.of("火花塞"))
                ));
            }
        };

        HybridRetrievalService service = service(
                embeddingModelService,
                vectorStoreService,
                imageVectorStoreService,
                new NoopRerankService(),
                keywordSearchService,
                documentMapper,
                chunkMapper,
                imageMapper
        );

        var response = service.retrieve("如何更换火花塞？", (Long) null, 5, 3);

        assertThat(response.hasEvidence()).isTrue();
        // 有实质正文的页面不得生成“关键词：”锚点合成文本。
        assertThat(response.mergedEvidences()).noneMatch(evidence ->
                evidence.metadata() != null && "image_description_text".equals(
                        String.valueOf(evidence.metadata().get("source"))));
        // 真实正文 chunk 必须进入最终证据集（第 3 页）。
        assertThat(response.mergedEvidences()).anyMatch(evidence ->
                Long.valueOf(190L).equals(evidence.chunkId()) && evidence.evidenceType() == RagEvidenceType.TEXT);
    }

    private static KnowledgeDocumentChunk chunk(Long documentId, Long chunkId, Integer pageNo, String text) {
        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(chunkId);
        chunk.setDocumentId(documentId);
        chunk.setPageNumber(pageNo);
        chunk.setChunkText(text);
        return chunk;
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
