package com.it.g.aifix.service;

import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.ai.visual.VisualEmbeddingModelService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.ImageVectorStoreService;
import com.it.g.aifix.service.vector.VisualVectorStoreService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImageVectorIndexServiceTest {

    @Test
    void indexImagesUsesBatchEmbeddingAndMarksIndexed() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        EmbeddingModelService embedding = mock(EmbeddingModelService.class);
        ImageVectorStoreService imageStore = mock(ImageVectorStoreService.class);
        VisualEmbeddingModelService visualEmbedding = mock(VisualEmbeddingModelService.class);
        VisualVectorStoreService visualStore = mock(VisualVectorStoreService.class);
        KnowledgeDocument document = document();
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(embedding.embedTexts(anyList())).thenReturn(List.of(List.of(0.1D), List.of(0.2D)));

        ImageVectorIndexService service = new ImageVectorIndexService(
                documentMapper, imageMapper, embedding, imageStore, visualEmbedding, visualStore, mock(StorageProperties.class));

        List<KnowledgeDocumentImage> images = List.of(image(1L, "first text"), image(2L, "second text"));
        service.indexImages(images);

        verify(embedding).embedTexts(anyList());
        verify(embedding, never()).embedText(any());
        verify(imageStore, times(2)).upsertImage(any(), any(), any(), any(), any());
        verify(visualStore, never()).upsertVisual(any(), any(), anyList(), any());
        verify(imageMapper, times(4)).updateById(any(KnowledgeDocumentImage.class));
        assertThat(images).allSatisfy(updated -> {
            assertThat(updated.getVectorStatus()).isEqualTo("INDEXED");
            assertThat(updated.getVisualVectorStatus()).isEqualTo("NOT_INDEXED");
        });
    }

    @Test
    void indexImagesFallsBackToPerImageEmbeddingWhenBatchFails() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        EmbeddingModelService embedding = mock(EmbeddingModelService.class);
        ImageVectorStoreService imageStore = mock(ImageVectorStoreService.class);
        VisualEmbeddingModelService visualEmbedding = mock(VisualEmbeddingModelService.class);
        VisualVectorStoreService visualStore = mock(VisualVectorStoreService.class);
        KnowledgeDocument document = document();
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(embedding.embedTexts(anyList())).thenThrow(new RuntimeException("batch down"));
        when(embedding.embedText("first text")).thenReturn(List.of(0.1D));
        when(embedding.embedText("second text")).thenReturn(List.of(0.2D));

        ImageVectorIndexService service = new ImageVectorIndexService(
                documentMapper, imageMapper, embedding, imageStore, visualEmbedding, visualStore, mock(StorageProperties.class));

        List<KnowledgeDocumentImage> images = List.of(image(1L, "first text"), image(2L, "second text"));
        service.indexImages(images);

        verify(embedding, times(2)).embedText(any());
        verify(imageStore, times(2)).upsertImage(any(), any(), any(), any(), any());
        assertThat(images).allSatisfy(updated -> {
            assertThat(updated.getVectorStatus()).isEqualTo("INDEXED");
        });
    }

    @Test
    void indexImagesMarksFailedImageWhenEmbeddingFails() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        EmbeddingModelService embedding = mock(EmbeddingModelService.class);
        ImageVectorStoreService imageStore = mock(ImageVectorStoreService.class);
        VisualEmbeddingModelService visualEmbedding = mock(VisualEmbeddingModelService.class);
        VisualVectorStoreService visualStore = mock(VisualVectorStoreService.class);
        KnowledgeDocument document = document();
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(embedding.embedTexts(anyList())).thenReturn(List.of(List.of(0.1D)));
        when(embedding.embedText("second text")).thenThrow(new RuntimeException("embed fail"));

        ImageVectorIndexService service = new ImageVectorIndexService(
                documentMapper, imageMapper, embedding, imageStore, visualEmbedding, visualStore, mock(StorageProperties.class));

        List<KnowledgeDocumentImage> images = List.of(image(1L, "first text"), image(2L, "second text"));
        service.indexImages(images);

        verify(imageStore, times(1)).upsertImage(any(), any(), any(), any(), any());
        assertThat(images.get(0).getVectorStatus()).isEqualTo("INDEXED");
        assertThat(images.get(1).getVectorStatus()).isEqualTo("FAILED");
        assertThat(images.get(1).getErrorMessage()).contains("embed fail");
    }

    private KnowledgeDocument document() {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setDeleted(0);
        return document;
    }

    private KnowledgeDocumentImage image(Long id, String searchableText) {
        KnowledgeDocumentImage image = new KnowledgeDocumentImage();
        image.setId(id);
        image.setDocumentId(10L);
        image.setSearchableText(searchableText);
        image.setDeleted(0);
        return image;
    }
}
