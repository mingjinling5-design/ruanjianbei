package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.ai.ocr.NoopOcrService;
import com.it.g.aifix.service.ai.ocr.OcrService;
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
                noOpTransactionManager(),
                new NoopOcrService()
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
                noOpTransactionManager(),
                new NoopOcrService()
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
                noOpTransactionManager(),
                new NoopOcrService()
        );

        var response = service.regenerateDescription(1L);

        assertThat(response.parseStatus()).isEqualTo("DESCRIBING");
        verify(imageMapper, never()).updateById(any(KnowledgeDocumentImage.class));
    }

    @Test
    void regenerateDescriptionStoresQualityFromSelfAssessmentBlock() {
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        ImageDescriptionService descriptionService = (imageInput, prompt) -> """
                图片类型：标记图
                核心内容：火花塞安装位置标注图。
                关键信息：
                - 部件：火花塞
                可检索关键词：
                - 火花塞
                【质量自评】
                置信度：高
                不确定项数：1
                不确定项：
                - 扭矩值未标注
                缺失关键信息：
                - 扭矩值
                """;
        KnowledgeDocumentImage image = image();
        when(imageMapper.selectById(1L)).thenReturn(image);
        when(imageMapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);

        KnowledgeDocumentImageService service = new KnowledgeDocumentImageService(
                imageMapper,
                descriptionService,
                null,
                new StorageProperties("build/test-uploads", "/files"),
                noOpTransactionManager(),
                new NoopOcrService()
        );

        var response = service.regenerateDescription(1L);

        assertThat(response.descriptionQuality()).isEqualTo("HIGH");
        ArgumentCaptor<KnowledgeDocumentImage> captor = ArgumentCaptor.forClass(KnowledgeDocumentImage.class);
        verify(imageMapper, times(1)).updateById(captor.capture());
        assertThat(captor.getValue().getDescriptionQuality()).isEqualTo("HIGH");
    }

    @Test
    void parseDescriptionQualityHandlesLowConfidenceAndLegacyText() {
        String lowQuality = """
                图片类型：未知
                核心内容：无法识别具体部件。
                可检索关键词：
                - 未知
                【质量自评】
                置信度：低
                不确定项数：4
                不确定项：
                - 部件名称
                - 参数
                - 型号
                - 文字标注
                缺失关键信息：
                - 扭矩值
                - 型号
                """;
        KnowledgeDocumentImageService.DescriptionQuality low = KnowledgeDocumentImageService.parseDescriptionQuality(lowQuality);
        assertThat(low.quality()).isEqualTo("LOW");
        assertThat(low.uncertainCount()).isEqualTo(4);
        assertThat(low.missingCriticalInfo()).isTrue();
        assertThat(low.isLowConfidence()).isTrue();

        KnowledgeDocumentImageService.DescriptionQuality legacy = KnowledgeDocumentImageService.parseDescriptionQuality(
                "Image type: TORQUE_DIAGRAM\nM6 bolt torque 25 N.m.");
        assertThat(legacy.quality()).isEqualTo("HIGH");
        assertThat(legacy.isLowConfidence()).isFalse();

        // 无自评块但充满占位话术 → 按密度兜底判低置信。
        KnowledgeDocumentImageService.DescriptionQuality noisy = KnowledgeDocumentImageService.parseDescriptionQuality(
                "部件名称不确定，型号无法确认，扭矩值未标注，推测为油泵壳体。");
        assertThat(noisy.quality()).isEqualTo("LOW");
        assertThat(noisy.isLowConfidence()).isTrue();

        KnowledgeDocumentImageService.DescriptionQuality blank = KnowledgeDocumentImageService.parseDescriptionQuality(null);
        assertThat(blank.quality()).isEqualTo("UNKNOWN");
    }

    @Test
    void regenerateDescriptionUsesOcrFirstThenMergesOcrRawIntoDescription() {
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        OcrService ocrService = mock(OcrService.class);
        when(ocrService.extractResult(any(), any())).thenReturn(new com.it.g.aifix.service.ai.ocr.OcrResult(
                "| 100 | 1.299 | 1.478 | 1.678 |\n| 110 | 0.989 | 1.135 | 1.299 |", "local-ocr", "tesseract",
                java.math.BigDecimal.valueOf(0.95D), null, java.util.Map.of()
        ));
        List<String> visionPrompts = new ArrayList<>();
        ImageDescriptionService descriptionService = (imageInput, prompt) -> {
            visionPrompts.add(prompt);
            return "图片类型：数据表\n核心内容：排气传感器阻值表。\n【质量自评】\n置信度：高\n不确定项数：0\n缺失关键信息：\n无";
        };
        KnowledgeDocumentImage image = image();
        when(imageMapper.selectById(1L)).thenReturn(image);
        when(imageMapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);

        KnowledgeDocumentImageService service = new KnowledgeDocumentImageService(
                imageMapper,
                descriptionService,
                null,
                new StorageProperties("build/test-uploads", "/files"),
                noOpTransactionManager(),
                ocrService
        );

        var response = service.regenerateDescription(1L);

        verify(ocrService, times(1)).extractResult(any(), any());
        assertThat(visionPrompts).singleElement().satisfies(prompt -> {
            assertThat(prompt).contains("1.299");
            assertThat(prompt).contains("不得省略、概括或跳行");
        });
        assertThat(response.description()).contains("【OCR 原文转录】");
        assertThat(response.description()).contains("| 100 | 1.299 | 1.478 | 1.678 |");
        // 质量自评不被 OCR 原文污染：追加 OCR 后仍解析为 HIGH。
        ArgumentCaptor<KnowledgeDocumentImage> captor = ArgumentCaptor.forClass(KnowledgeDocumentImage.class);
        verify(imageMapper, times(1)).updateById(captor.capture());
        assertThat(captor.getValue().getDescriptionQuality()).isEqualTo("HIGH");
        assertThat(captor.getValue().getSearchableText()).contains("ocrText:");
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