package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.dto.KnowledgeSearchResponse;
import com.it.g.aifix.dto.RagSourceLocation;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import com.it.g.aifix.service.vector.VectorSearchResult;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeSearchServiceTest {

    private EmbeddingModelService embeddingModelService;
    private ImageDescriptionService imageDescriptionService;
    private VectorStoreService vectorStoreService;
    private DeviceMapper deviceMapper;
    private KnowledgeDocumentMapper documentMapper;
    private KnowledgeDocumentChunkMapper chunkMapper;
    private StorageProperties storageProperties;
    private RagSourceLocationFactory sourceLocationFactory;
    private KnowledgeSearchService service;

    @BeforeEach
    void setUp() {
        embeddingModelService = mock(EmbeddingModelService.class);
        imageDescriptionService = mock(ImageDescriptionService.class);
        vectorStoreService = mock(VectorStoreService.class);
        deviceMapper = mock(DeviceMapper.class);
        documentMapper = mock(KnowledgeDocumentMapper.class);
        chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        storageProperties = new StorageProperties("uploads", "/files");
        sourceLocationFactory = new RagSourceLocationFactory(new ObjectMapper());
        service = new KnowledgeSearchService(
                embeddingModelService,
                imageDescriptionService,
                vectorStoreService,
                deviceMapper,
                documentMapper,
                chunkMapper,
                storageProperties,
                sourceLocationFactory
        );
    }

    @Test
    void should_return_results_when_vector_search_succeeds() {
        when(deviceMapper.selectList(any())).thenReturn(List.of());
        when(embeddingModelService.embedText("电机过热")).thenReturn(List.of(0.1, 0.2, 0.3));
        VectorSearchResult result = new VectorSearchResult(1L, 10L, 0.95, "检查散热风扇", Map.of());
        when(vectorStoreService.search(any(), (VectorSearchFilter) any(), anyInt())).thenReturn(List.of(result));

        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setId(1L);
        doc.setTitle("维修手册");
        doc.setFileUrl("/files/manual.pdf");
        when(documentMapper.selectById(1L)).thenReturn(doc);

        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(10L);
        chunk.setDocumentId(1L);
        when(chunkMapper.selectById(10L)).thenReturn(chunk);

        KnowledgeSearchResponse response = service.search("电机过热", null, null, 5);

        assertThat(response.results()).hasSize(1);
        assertThat(response.queryText()).isEqualTo("电机过热");
        assertThat(response.results().get(0).score()).isEqualTo(0.95);
    }

    @Test
    void should_fallback_to_text_search_when_embedding_fails() {
        when(deviceMapper.selectList(any())).thenReturn(List.of());
        when(embeddingModelService.embedText("故障排查")).thenThrow(new RuntimeException("embedding service down"));
        VectorSearchResult textResult = new VectorSearchResult(2L, 20L, 0.8, "排查步骤", Map.of());
        when(vectorStoreService.searchByText(anyString(), (VectorSearchFilter) any(), anyInt())).thenReturn(List.of(textResult));

        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setId(2L);
        doc.setTitle("故障指南");
        when(documentMapper.selectById(2L)).thenReturn(doc);
        when(chunkMapper.selectById(20L)).thenReturn(null);

        KnowledgeSearchResponse response = service.search("故障排查", null, null, null);

        assertThat(response.results()).hasSize(1);
        verify(vectorStoreService).searchByText(anyString(), (VectorSearchFilter) any(), anyInt());
    }

    @Test
    void should_return_empty_results_when_both_searches_return_nothing() {
        when(deviceMapper.selectList(any())).thenReturn(List.of());
        when(embeddingModelService.embedText("不存在的内容")).thenReturn(List.of(0.1));
        when(vectorStoreService.search(any(), (VectorSearchFilter) any(), anyInt())).thenReturn(List.of());
        when(vectorStoreService.searchByText(anyString(), (VectorSearchFilter) any(), anyInt())).thenReturn(List.of());

        KnowledgeSearchResponse response = service.search("不存在的内容", null, null, 5);

        assertThat(response.results()).isEmpty();
    }

    @Test
    void should_throw_when_text_and_image_and_device_all_blank() {
        assertThatThrownBy(() -> service.search(null, null, null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("至少需要提供一项");
    }

    @Test
    void should_include_device_model_in_query_text() {
        when(deviceMapper.selectList(any())).thenReturn(List.of());
        when(embeddingModelService.embedText("电机过热\n设备型号：DX-2025")).thenReturn(List.of(0.5));
        when(vectorStoreService.search(any(), (VectorSearchFilter) any(), anyInt())).thenReturn(List.of());

        KnowledgeSearchResponse response = service.search("电机过热", null, "DX-2025", 5);

        assertThat(response.queryText()).contains("DX-2025");
        assertThat(response.deviceModel()).isEqualTo("DX-2025");
    }

    @Test
    void should_cap_topK_at_20() {
        when(deviceMapper.selectList(any())).thenReturn(List.of());
        when(embeddingModelService.embedText("test")).thenReturn(List.of(0.1));
        when(vectorStoreService.search(any(), (VectorSearchFilter) any(), anyInt())).thenReturn(List.of());

        service.search("test", null, null, 100);

        verify(vectorStoreService).search(any(), (VectorSearchFilter) any(), eq(20));
    }

    @Test
    void should_default_topK_to_5_when_null() {
        when(deviceMapper.selectList(any())).thenReturn(List.of());
        when(embeddingModelService.embedText("test")).thenReturn(List.of(0.1));
        when(vectorStoreService.search(any(), (VectorSearchFilter) any(), anyInt())).thenReturn(List.of());

        service.search("test", null, null, null);

        verify(vectorStoreService).search(any(), (VectorSearchFilter) any(), eq(5));
    }

    @Test
    void should_handle_null_document_and_chunk_in_results() {
        when(deviceMapper.selectList(any())).thenReturn(List.of());
        when(embeddingModelService.embedText("test")).thenReturn(List.of(0.1));
        VectorSearchResult result = new VectorSearchResult(999L, 999L, 0.5, "text", Map.of());
        when(vectorStoreService.search(any(), (VectorSearchFilter) any(), anyInt())).thenReturn(List.of(result));
        when(documentMapper.selectById(999L)).thenReturn(null);
        when(chunkMapper.selectById(999L)).thenReturn(null);

        KnowledgeSearchResponse response = service.search("test", null, null, 5);

        assertThat(response.results()).hasSize(1);
        assertThat(response.results().get(0).title()).isNull();
        assertThat(response.results().get(0).fileUrl()).isNull();
    }

    @Test
    void should_gracefully_handle_image_insight_extraction_failure() {
        when(deviceMapper.selectList(any())).thenReturn(List.of());
        when(embeddingModelService.embedText("test")).thenReturn(List.of(0.1));
        when(vectorStoreService.search(any(), (VectorSearchFilter) any(), anyInt())).thenReturn(List.of());
        when(imageDescriptionService.describe(anyString(), any())).thenThrow(new RuntimeException("vision model error"));

        // Use temp dir for upload storage in test
        StorageProperties tempStorage = new StorageProperties(System.getProperty("java.io.tmpdir"), "/uploads");
        KnowledgeSearchService svc = new KnowledgeSearchService(
                embeddingModelService, imageDescriptionService, vectorStoreService,
                deviceMapper, documentMapper, chunkMapper, tempStorage, sourceLocationFactory);

        MockMultipartFile image = new MockMultipartFile("image", "test.jpg", "image/jpeg", new byte[]{1, 2, 3});
        KnowledgeSearchResponse response = svc.search("test", image, null, 5);

        assertThat(response.imageInsight()).isNull();
        assertThat(response.queryText()).isEqualTo("test");
    }
}
