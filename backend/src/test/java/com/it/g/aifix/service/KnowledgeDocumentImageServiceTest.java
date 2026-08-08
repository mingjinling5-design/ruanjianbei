package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeDocumentImageServiceTest {

    @Test
    void regenerateDescriptionClaimsDescribingThenWritesBackParsed() {
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        ImageDescriptionService descriptionService = (imageInput, prompt) -> "Image type: TORQUE_DIAGRAM\nM6 bolt torque 25 N.m.";
        KnowledgeDocumentImage image = image();
        when(imageMapper.selectById(1L)).thenReturn(image);
        when(imageMapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);
        List<String> statusUpdates = captureParseStatuses(imageMapper);

        KnowledgeDocumentImageService service = new KnowledgeDocumentImageService(
                imageMapper,
                descriptionService,
                null,
                new StorageProperties("build/test-uploads", "/files"),
                noOpTransactionManager()
        );

        var response = service.regenerateDescription(1L);

        verify(imageMapper, times(1)).update(isNull(), any(UpdateWrapper.class));
        ArgumentCaptor<KnowledgeDocumentImage> captor = ArgumentCaptor.forClass(KnowledgeDocumentImage.class);
        verify(imageMapper, times(1)).updateById(captor.capture());
        assertThat(statusUpdates).containsExactly("PARSED");
        assertThat(captor.getValue().getVectorStatus()).isEqualTo("NOT_INDEXED");
        assertThat(captor.getValue().getSearchableText()).contains("M6 bolt torque");
        assertThat(response.searchableText()).contains("TORQUE_DIAGRAM");
    }

    @Test
    void regenerateDescriptionStoresErrorWhenModelFails() {
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        ImageDescriptionService descriptionService = (imageInput, prompt) -> {
            throw new IllegalStateException("vision model unavailable");
        };
        KnowledgeDocumentImage image = image();
        when(imageMapper.selectById(1L)).thenReturn(image);
        when(imageMapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);
        List<String> statusUpdates = captureParseStatuses(imageMapper);

        KnowledgeDocumentImageService service = new KnowledgeDocumentImageService(
                imageMapper,
                descriptionService,
                null,
                new StorageProperties("build/test-uploads", "/files"),
                noOpTransactionManager()
        );

        assertThatThrownBy(() -> service.regenerateDescription(1L))
                .hasMessageContaining("Image description generation failed")
                .hasMessageContaining("vision model unavailable");

        verify(imageMapper, times(1)).update(isNull(), any(UpdateWrapper.class));
        ArgumentCaptor<KnowledgeDocumentImage> captor = ArgumentCaptor.forClass(KnowledgeDocumentImage.class);
        verify(imageMapper, times(1)).updateById(captor.capture());
        KnowledgeDocumentImage failedUpdate = captor.getValue();
        assertThat(statusUpdates).containsExactly("DESCRIPTION_FAILED");
        assertThat(failedUpdate.getParseStatus()).isEqualTo("DESCRIPTION_FAILED");
        assertThat(failedUpdate.getErrorMessage()).contains("vision model unavailable");
    }

    @Test
    void regenerateDescriptionSkipsDuplicateCallWhenAlreadyDescribing() {
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        ImageDescriptionService descriptionService = (imageInput, prompt) -> {
            throw new AssertionError("vision model must not be called for duplicate describe");
        };
        KnowledgeDocumentImage image = image();
        image.setParseStatus("DESCRIBING");
        when(imageMapper.selectById(1L)).thenReturn(image);
        when(imageMapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(0);

        KnowledgeDocumentImageService service = new KnowledgeDocumentImageService(
                imageMapper,
                descriptionService,
                null,
                new StorageProperties("build/test-uploads", "/files"),
                noOpTransactionManager()
        );

        var response = service.regenerateDescription(1L);

        assertThat(response.parseStatus()).isEqualTo("DESCRIBING");
        verify(imageMapper, never()).updateById(any(KnowledgeDocumentImage.class));
    }

    private List<String> captureParseStatuses(KnowledgeDocumentImageMapper imageMapper) {
        List<String> statuses = new ArrayList<>();
        when(imageMapper.updateById(any(KnowledgeDocumentImage.class))).thenAnswer(invocation -> {
            KnowledgeDocumentImage image = invocation.getArgument(0);
            statuses.add(image.getParseStatus());
            return 1;
        });
        return statuses;
    }

    private PlatformTransactionManager noOpTransactionManager() {
        return new AbstractPlatformTransactionManager() {
            @Override
            protected Object doGetTransaction() {
                return new Object();
            }

            @Override
            protected void doBegin(Object transaction, TransactionDefinition definition) {
            }

            @Override
            protected void doCommit(DefaultTransactionStatus status) {
            }

            @Override
            protected void doRollback(DefaultTransactionStatus status) {
            }
        };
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
        image.setParseStatus("EXTRACTED");
        return image;
    }
}