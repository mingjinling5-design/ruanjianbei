package com.it.g.aifix.service.vector;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.model.EmbeddingModelService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MilvusVectorStoreServiceTest {

    @Test
    void embedChunksUsesSingleBatchEmbeddingCall() {
        EmbeddingModelService embedding = mock(EmbeddingModelService.class);
        when(embedding.embedTexts(anyList())).thenReturn(List.of(List.of(1.0D), List.of(2.0D)));

        MilvusVectorStoreService service = service(embedding);

        List<MilvusVectorStoreService.VectorRow> rows = service.embedChunks(List.of(chunk(1L, 0, "one"), chunk(2L, 1, "two")));

        assertThat(rows).hasSize(2);
        verify(embedding).embedTexts(anyList());
        verify(embedding, never()).embedText(any());
        assertThat(rows.get(0).vectorId()).isEqualTo("doc-10-chunk-0");
    }

    @Test
    void embedChunksFallsBackToPerChunkAndLogsFailedChunkWhenBatchFails() {
        EmbeddingModelService embedding = mock(EmbeddingModelService.class);
        when(embedding.embedTexts(anyList())).thenThrow(new RuntimeException("batch down"));
        when(embedding.embedText("one")).thenReturn(List.of(9.0D));
        when(embedding.embedText("two")).thenThrow(new RuntimeException("bad text"));

        MilvusVectorStoreService service = service(embedding);
        Logger logger = (Logger) LoggerFactory.getLogger(MilvusVectorStoreService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            List<MilvusVectorStoreService.VectorRow> rows = service.embedChunks(List.of(chunk(1L, 0, "one"), chunk(2L, 1, "two")));

            assertThat(rows).hasSize(1);
            assertThat(rows.get(0).chunk().getId()).isEqualTo(1L);
            String logs = appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .reduce("", (left, right) -> left + "\n" + right);
            assertThat(logs).contains("Batch embedding failed").contains("Failed to embed chunk id=2");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void embedChunksSkipsBlankChunks() {
        EmbeddingModelService embedding = mock(EmbeddingModelService.class);
        when(embedding.embedTexts(anyList())).thenReturn(List.of(List.of(1.0D)));

        MilvusVectorStoreService service = service(embedding);

        List<MilvusVectorStoreService.VectorRow> rows = service.embedChunks(List.of(chunk(1L, 0, "one"), chunk(2L, 1, "  ")));

        assertThat(rows).hasSize(1);
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(embedding).embedTexts(captor.capture());
        assertThat(captor.getValue()).containsExactly("one");
    }

    @Test
    void embedChunksTruncatesOnlyEmbeddingInputForLongChunks() {
        EmbeddingModelService embedding = mock(EmbeddingModelService.class);
        when(embedding.embedTexts(anyList())).thenReturn(List.of(List.of(1.0D)));

        String longText = "甲".repeat(600);
        MilvusVectorStoreService service = service(embedding);
        List<MilvusVectorStoreService.VectorRow> rows = service.embedChunks(List.of(chunk(1L, 0, longText)));

        assertThat(rows).hasSize(1);
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(embedding).embedTexts(captor.capture());
        assertThat(captor.getValue().get(0)).hasSize(420).startsWith("甲").endsWith("甲");
        // 向量行仍绑定完整原始 chunk，展示/命中原文不会被截断。
        assertThat(rows.get(0).chunk().getChunkText()).isEqualTo(longText);
    }

    @Test
    void upsertChunksFallsBackToPerRowUpsertWhenBulkFails() {
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        EmbeddingModelService embedding = mock(EmbeddingModelService.class);
        when(chunkMapper.selectList(any())).thenReturn(List.of(chunk(1L, 0, "one"), chunk(2L, 1, "two")));
        when(documentMapper.selectById(10L)).thenReturn(document());
        when(embedding.embedTexts(anyList())).thenReturn(List.of(List.of(1.0D), List.of(2.0D)));

        TestableService service = new TestableService(
                milvusProperties(),
                documentMapper,
                chunkMapper,
                embedding,
                (doc, rows) -> {
                    if (rows.size() > 1) {
                        throw new RuntimeException("bulk fail");
                    }
                }
        );

        service.upsertChunks(10L);

        assertThat(service.upsertCalls()).hasSize(3);
        verify(chunkMapper, times(2)).updateById(any(KnowledgeDocumentChunk.class));
        ArgumentCaptor<KnowledgeDocument> docCaptor = ArgumentCaptor.forClass(KnowledgeDocument.class);
        verify(documentMapper).updateById(docCaptor.capture());
        assertThat(docCaptor.getValue().getVectorStatus()).isEqualTo("INDEXED");
    }

    @Test
    void upsertChunksReportsFailedChunkIdWhenPerRowAlsoFails() {
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        EmbeddingModelService embedding = mock(EmbeddingModelService.class);
        when(chunkMapper.selectList(any())).thenReturn(List.of(chunk(1L, 0, "one"), chunk(2L, 1, "two")));
        when(documentMapper.selectById(10L)).thenReturn(document());
        when(embedding.embedTexts(anyList())).thenReturn(List.of(List.of(1.0D), List.of(2.0D)));

        TestableService service = new TestableService(
                milvusProperties(),
                documentMapper,
                chunkMapper,
                embedding,
                (doc, rows) -> {
                    if (rows.size() > 1) {
                        throw new RuntimeException("bulk fail");
                    }
                    if (rows.get(0).chunk().getId() == 2L) {
                        throw new RuntimeException("row fail");
                    }
                }
        );
        Logger logger = (Logger) LoggerFactory.getLogger(MilvusVectorStoreService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            assertThatThrownBy(() -> service.upsertChunks(10L))
                    .hasMessageContaining("chunkId=2");

            verify(chunkMapper, times(1)).updateById(any(KnowledgeDocumentChunk.class));
            String logs = appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .reduce("", (left, right) -> left + "\n" + right);
            assertThat(logs).contains("Bulk Milvus upsert failed").contains("Failed to upsert chunk id=2");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    private static MilvusVectorStoreService service(EmbeddingModelService embedding) {
        return new MilvusVectorStoreService(
                milvusProperties(),
                mock(KnowledgeDocumentMapper.class),
                mock(KnowledgeDocumentChunkMapper.class),
                embedding
        );
    }

    private static MilvusProperties milvusProperties() {
        return new MilvusProperties(
                null,
                "localhost",
                19530,
                null,
                "default",
                "aifix_knowledge_chunks",
                "aifix_knowledge_images",
                "aifix_knowledge_images_visual_1024",
                true,
                1000L,
                1000L
        );
    }

    private static KnowledgeDocumentChunk chunk(Long id, int index, String text) {
        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(id);
        chunk.setDocumentId(10L);
        chunk.setChunkIndex(index);
        chunk.setChunkText(text);
        return chunk;
    }

    private static KnowledgeDocument document() {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setDeleted(0);
        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setFileName("manual.pdf");
        document.setFileType("PDF");
        document.setDeviceId(0L);
        return document;
    }

    private static class TestableService extends MilvusVectorStoreService {
        private final BiConsumer<KnowledgeDocument, List<VectorRow>> upsertHandler;
        private final List<List<VectorRow>> upsertCalls = new ArrayList<>();

        TestableService(
                MilvusProperties properties,
                KnowledgeDocumentMapper documentMapper,
                KnowledgeDocumentChunkMapper chunkMapper,
                EmbeddingModelService embedding,
                BiConsumer<KnowledgeDocument, List<VectorRow>> upsertHandler
        ) {
            super(properties, documentMapper, chunkMapper, embedding);
            this.upsertHandler = upsertHandler;
        }

        @Override
        protected void ensureCollection(int vectorDimension) {
        }

        @Override
        protected void upsertRowsInMilvus(KnowledgeDocument document, List<VectorRow> rows) {
            upsertCalls.add(rows);
            upsertHandler.accept(document, rows);
        }

        List<List<VectorRow>> upsertCalls() {
            return upsertCalls;
        }
    }
}

