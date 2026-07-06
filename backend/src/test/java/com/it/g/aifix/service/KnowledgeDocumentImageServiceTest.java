package com.it.g.aifix.service;

import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeDocumentImageServiceTest {

    @AfterEach
    void clearUserContext() {
        UserContextHolder.clear();
    }

    @Test
    void regenerateDescriptionUpdatesStatusAndSearchableText() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        ImageDescriptionService descriptionService = (imageInput, prompt) -> "Image type: TORQUE_DIAGRAM\nM6 bolt torque 25 N.m.";
        KnowledgeDocumentImage image = image();
        when(imageMapper.selectById(1L)).thenReturn(image);
        List<String> statusUpdates = captureParseStatuses(imageMapper);

        KnowledgeDocumentImageService service = new KnowledgeDocumentImageService(
                documentMapper,
                imageMapper,
                descriptionService,
                null,
                new StorageProperties("build/test-uploads", "/files")
        );

        var response = service.regenerateDescription(1L);

        ArgumentCaptor<KnowledgeDocumentImage> captor = ArgumentCaptor.forClass(KnowledgeDocumentImage.class);
        verify(imageMapper, times(2)).updateById(captor.capture());
        assertThat(statusUpdates).containsExactly("DESCRIBING", "PARSED");
        assertThat(captor.getValue().getVectorStatus()).isEqualTo("NOT_INDEXED");
        assertThat(captor.getValue().getSearchableText()).contains("M6 bolt torque");
        assertThat(response.searchableText()).contains("TORQUE_DIAGRAM");
    }

    @Test
    void regenerateDescriptionStoresErrorWhenModelFails() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        ImageDescriptionService descriptionService = (imageInput, prompt) -> {
            throw new IllegalStateException("vision model unavailable");
        };
        KnowledgeDocumentImage image = image();
        when(imageMapper.selectById(1L)).thenReturn(image);
        List<String> statusUpdates = captureParseStatuses(imageMapper);

        KnowledgeDocumentImageService service = new KnowledgeDocumentImageService(
                documentMapper,
                imageMapper,
                descriptionService,
                null,
                new StorageProperties("build/test-uploads", "/files")
        );

        assertThatThrownBy(() -> service.regenerateDescription(1L))
                .hasMessageContaining("Image description generation failed")
                .hasMessageContaining("vision model unavailable");

        ArgumentCaptor<KnowledgeDocumentImage> captor = ArgumentCaptor.forClass(KnowledgeDocumentImage.class);
        verify(imageMapper, times(2)).updateById(captor.capture());
        KnowledgeDocumentImage failedUpdate = captor.getAllValues().get(1);
        assertThat(statusUpdates).containsExactly("DESCRIBING", "DESCRIPTION_FAILED");
        assertThat(failedUpdate.getParseStatus()).isEqualTo("DESCRIPTION_FAILED");
        assertThat(failedUpdate.getErrorMessage()).contains("vision model unavailable");
    }

    @Test
    void userCannotListImagesForPendingDocument() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        when(documentMapper.selectById(10L)).thenReturn(document(10L, ReviewStatus.PENDING));
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        KnowledgeDocumentImageService service = service(documentMapper, imageMapper);

        assertThatThrownBy(() -> service.listResponsesByDocumentId(10L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Permission denied");
        verify(imageMapper, never()).selectList(any());
    }

    @Test
    void adminCanListImagesForPendingDocument() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        when(documentMapper.selectById(10L)).thenReturn(document(10L, ReviewStatus.PENDING));
        when(imageMapper.selectList(any())).thenReturn(List.of(image()));
        UserContextHolder.set(new AuthPrincipal(1L, "admin", List.of("ADMINISTRATOR")));

        KnowledgeDocumentImageService service = service(documentMapper, imageMapper);

        assertThat(service.listResponsesByDocumentId(10L)).hasSize(1);
    }

    @Test
    void userCannotReadImageFromPendingDocumentByImageId() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        when(imageMapper.selectById(1L)).thenReturn(image());
        when(documentMapper.selectById(10L)).thenReturn(document(10L, ReviewStatus.PENDING));
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        KnowledgeDocumentImageService service = service(documentMapper, imageMapper);

        assertThatThrownBy(() -> service.getResponseById(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Permission denied");
    }

    private KnowledgeDocumentImageService service(KnowledgeDocumentMapper documentMapper, KnowledgeDocumentImageMapper imageMapper) {
        return new KnowledgeDocumentImageService(
                documentMapper,
                imageMapper,
                (imageInput, prompt) -> "description",
                null,
                new StorageProperties("build/test-uploads", "/files")
        );
    }

    private List<String> captureParseStatuses(KnowledgeDocumentImageMapper imageMapper) {
        List<String> statuses = new ArrayList<>();
        when(imageMapper.updateById(org.mockito.ArgumentMatchers.any(KnowledgeDocumentImage.class))).thenAnswer(invocation -> {
            KnowledgeDocumentImage image = invocation.getArgument(0);
            statuses.add(image.getParseStatus());
            return 1;
        });
        return statuses;
    }

    private KnowledgeDocument document(Long id, String reviewStatus) {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(id);
        document.setReviewStatus(reviewStatus);
        document.setDeleted(0);
        return document;
    }

    private KnowledgeDocumentImage image() {
        KnowledgeDocumentImage image = new KnowledgeDocumentImage();
        image.setId(1L);
        image.setDocumentId(10L);
        image.setImageKey("doc-10-page-1-img-1");
        image.setImageUrl("https://example.test/manual-image.png");
        image.setFileName("manual-image.png");
        image.setPageNo(1);
        image.setImageIndex(1);
        image.setDeleted(0);
        return image;
    }
}