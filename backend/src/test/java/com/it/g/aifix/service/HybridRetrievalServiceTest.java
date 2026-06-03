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
