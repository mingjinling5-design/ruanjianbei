package com.it.g.aifix.service;

import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.config.VisualEmbeddingProperties;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.ai.visual.VisualEmbeddingModelService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.ImageVectorSearchResult;
import com.it.g.aifix.service.vector.ImageVectorStoreService;
import com.it.g.aifix.service.vector.VisualVectorStoreService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VisualImageSearchServiceTest {

    @Test
    void searchByTextUsesClipTextTowerAgainstVisualCollection() {
        VisualEmbeddingModelService visualModel = mock(VisualEmbeddingModelService.class);
        when(visualModel.isAvailable()).thenReturn(true);
        when(visualModel.supportsText()).thenReturn(true);
        when(visualModel.embedText(anyString())).thenReturn(List.of(0.1D, 0.2D, 0.3D));

        VisualVectorStoreService visualStore = mock(VisualVectorStoreService.class);
        ImageVectorSearchResult hit = new ImageVectorSearchResult(
                10L, 200L, null, 8, "/files/img.png", "diagram", 0.9D, "desc", "desc");
        when(visualStore.searchVisual(any(), any(), anyInt())).thenReturn(List.of(hit));

        VisualImageSearchService service = new VisualImageSearchService(
                new VisualEmbeddingProperties("local-http", "https://model.test/v1", "clip", 512, true),
                visualModel,
                visualStore,
                mock(ImageVectorStoreService.class),
                mock(EmbeddingModelService.class),
                mock(ImageDescriptionService.class),
                mock(DeviceMapper.class),
                new StorageProperties("build/test-uploads", "/files")
        );

        List<ImageVectorSearchResult> results = service.searchByText("火花塞结构示意图", 10L, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).imageId()).isEqualTo(200L);
        verify(visualModel).embedText("火花塞结构示意图");
        verify(visualStore).searchVisual(any(), any(), anyInt());
    }

    @Test
    void searchByTextSilentlyReturnsEmptyWhenTowerUnavailableOrFails() {
        VisualEmbeddingModelService visualModel = mock(VisualEmbeddingModelService.class);
        when(visualModel.isAvailable()).thenReturn(false);

        VisualImageSearchService service = new VisualImageSearchService(
                new VisualEmbeddingProperties("local-http", "https://model.test/v1", "clip", 512, true),
                visualModel,
                mock(VisualVectorStoreService.class),
                mock(ImageVectorStoreService.class),
                mock(EmbeddingModelService.class),
                mock(ImageDescriptionService.class),
                mock(DeviceMapper.class),
                new StorageProperties("build/test-uploads", "/files")
        );

        assertThat(service.searchByText("火花塞示意图", 10L, 3)).isEmpty();

        VisualEmbeddingModelService failingModel = mock(VisualEmbeddingModelService.class);
        when(failingModel.isAvailable()).thenReturn(true);
        when(failingModel.supportsText()).thenReturn(true);
        when(failingModel.embedText(anyString())).thenThrow(new IllegalStateException("tower down"));
        VisualImageSearchService failingService = new VisualImageSearchService(
                new VisualEmbeddingProperties("local-http", "https://model.test/v1", "clip", 512, true),
                failingModel,
                mock(VisualVectorStoreService.class),
                mock(ImageVectorStoreService.class),
                mock(EmbeddingModelService.class),
                mock(ImageDescriptionService.class),
                mock(DeviceMapper.class),
                new StorageProperties("build/test-uploads", "/files")
        );

        assertThat(failingService.searchByText("火花塞示意图", 10L, 3)).isEmpty();
    }
}
