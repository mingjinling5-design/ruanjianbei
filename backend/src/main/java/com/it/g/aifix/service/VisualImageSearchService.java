package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.config.VisualEmbeddingProperties;
import com.it.g.aifix.dto.VisualImageSearchItem;
import com.it.g.aifix.dto.VisualImageSearchResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.ai.visual.VisualEmbeddingModelService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.ImageVectorSearchResult;
import com.it.g.aifix.service.vector.ImageVectorStoreService;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import com.it.g.aifix.service.vector.VisualVectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 以图搜图：上传图片 -> 视觉 embedding -> 视觉集合 ANN。
 * 支持可选文本双路（文本塔搜视觉集合 + 文本描述向量集合），融合排序；
 * 视觉模型不可用或视觉集合为空时按配置回退到“描述文本向量”检索。
 */
@Service
public class VisualImageSearchService {

    private static final Logger log = LoggerFactory.getLogger(VisualImageSearchService.class);

    private static final String MODE_VISUAL = "visual";
    private static final String MODE_VISUAL_TEXT = "visual_text";
    /** 文搜图通道权重：中文描述向量（bge-m3，与关键词直接匹配）高于 CLIP 文本塔（对专业词/线图匹配弱）。 */
    private static final double TEXT_TO_IMAGE_VISUAL_WEIGHT = 0.6D;
    private static final double TEXT_TO_IMAGE_DESCRIPTION_WEIGHT = 1.0D;
    private static final String MODE_DESCRIPTION_FALLBACK = "description_fallback";
    private static final String FALLBACK_DESCRIPTION_PROMPT = """
            Generate a detailed, structured, searchable maintenance-manual image description in Chinese.
            Include image type, visible parts, labels, arrows, marks, direction, relative position,
            assembly/removal sequence, torque or clearance values, warning text, and searchable keywords.
            If a detail is uncertain, explicitly mark it as uncertain and do not fabricate.
            """;

    private final VisualEmbeddingProperties visualEmbeddingProperties;
    private final VisualEmbeddingModelService visualEmbeddingModelService;
    private final VisualVectorStoreService visualVectorStoreService;
    private final ImageVectorStoreService imageVectorStoreService;
    private final EmbeddingModelService embeddingModelService;
    private final ImageDescriptionService imageDescriptionService;
    private final DeviceMapper deviceMapper;
    private final StorageProperties storageProperties;

    public VisualImageSearchService(
            VisualEmbeddingProperties visualEmbeddingProperties,
            VisualEmbeddingModelService visualEmbeddingModelService,
            VisualVectorStoreService visualVectorStoreService,
            ImageVectorStoreService imageVectorStoreService,
            EmbeddingModelService embeddingModelService,
            ImageDescriptionService imageDescriptionService,
            DeviceMapper deviceMapper,
            StorageProperties storageProperties
    ) {
        this.visualEmbeddingProperties = visualEmbeddingProperties;
        this.visualEmbeddingModelService = visualEmbeddingModelService;
        this.visualVectorStoreService = visualVectorStoreService;
        this.imageVectorStoreService = imageVectorStoreService;
        this.embeddingModelService = embeddingModelService;
        this.imageDescriptionService = imageDescriptionService;
        this.deviceMapper = deviceMapper;
        this.storageProperties = storageProperties;
    }

    public VisualImageSearchResponse search(
            MultipartFile image,
            String text,
            String deviceModel,
            Integer topK
    ) {
        if (image == null || image.isEmpty()) {
            throw BusinessException.badRequest("image must not be blank");
        }
        int limit = topK == null || topK <= 0 ? 5 : Math.min(topK, 20);
        String normalizedText = blankToNull(text);
        Device device = resolveDevice(deviceModel);
        VectorSearchFilter filter = VectorSearchFilter.of(
                device == null ? null : device.getId(),
                List.of(),
                List.of(),
                null
        );
        String dataUrl;
        try {
            dataUrl = toDataUrl(image);
        } catch (Exception exception) {
            throw BusinessException.badRequest("Cannot read uploaded image: " + messageOf(exception));
        }

        if (visualEmbeddingModelService.isAvailable()) {
            try {
                return visualSearch(dataUrl, normalizedText, filter, limit);
            } catch (BusinessException exception) {
                if (visualEmbeddingProperties.shouldFallbackToDescription()) {
                    log.warn("Visual search failed, falling back to description search: {}", messageOf(exception));
                    return fallbackSearch(image, dataUrl, normalizedText, device, limit);
                }
                throw exception;
            } catch (Exception exception) {
                log.warn("Visual search failed unexpectedly: {}", messageOf(exception));
                if (visualEmbeddingProperties.shouldFallbackToDescription()) {
                    return fallbackSearch(image, dataUrl, normalizedText, device, limit);
                }
                throw new BusinessException("Visual image search failed: " + messageOf(exception));
            }
        }

        if (visualEmbeddingProperties.shouldFallbackToDescription()) {
            log.warn("Visual embedding model is not configured; falling back to description search");
            return fallbackSearch(image, dataUrl, normalizedText, device, limit);
        }
        throw new BusinessException("Visual embedding model is not configured (AIFIX_AI_VISUAL_EMBEDDING_PROVIDER)");
    }

    /**
     * 纯文字搜图（CLIP 文本塔 → 视觉集合 + 中文描述向量 → 描述集合），供 chat/RAG 等链路复用。
     * 只走 CLIP 文本塔时，专业零件名（如"张紧器"）与手册线图的语义匹配分极低（0.03 级）；
     * 融合 bge-m3 中文描述向量通道后，中文关键词可直达图片 AI 描述，召回质量显著提升。
     * 任一通道失败时静默降级为剩余通道，不阻断调用方。
     */
    public List<ImageVectorSearchResult> searchByText(String text, Long deviceId, Integer topK) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        if (!visualEmbeddingModelService.isAvailable() || !visualEmbeddingModelService.supportsText()) {
            return List.of();
        }
        int limit = topK == null || topK <= 0 ? 3 : Math.min(topK, 10);
        VectorSearchFilter filter = VectorSearchFilter.device(deviceId);
        try {
            Map<Long, FusedImage> fused = new LinkedHashMap<>();
            try {
                List<Double> textVector = visualEmbeddingModelService.embedText(text.strip());
                List<ImageVectorSearchResult> visualResults = visualVectorStoreService.searchVisual(
                        textVector, filter, limit * 2);
                addVisualResults(fused, visualResults, TEXT_TO_IMAGE_VISUAL_WEIGHT);
            } catch (Exception exception) {
                log.warn("Visual text-tower search failed: {}", messageOf(exception));
            }
            try {
                List<Double> descriptionVector = embeddingModelService.embedText(text.strip());
                List<ImageVectorSearchResult> descriptionResults = imageVectorStoreService.searchByTextEmbedding(
                        descriptionVector, filter, limit * 2);
                addDescriptionResults(fused, descriptionResults, TEXT_TO_IMAGE_DESCRIPTION_WEIGHT);
            } catch (Exception exception) {
                log.warn("Description-vector search failed: {}", messageOf(exception));
            }
            return fused.values().stream()
                    .sorted(Comparator.comparingDouble(FusedImage::score).reversed())
                    .limit(limit)
                    .map(FusedImage::result)
                    .toList();
        } catch (Exception exception) {
            log.warn("Visual text-tower search failed: {}", messageOf(exception));
            return List.of();
        }
    }

    private VisualImageSearchResponse visualSearch(
            String imageDataUrl,
            String text,
            VectorSearchFilter filter,
            int limit
    ) {
        List<Double> imageVector = visualEmbeddingModelService.embedImage(imageDataUrl);
        List<ImageVectorSearchResult> imageResults = visualVectorStoreService.searchVisual(
                imageVector, filter, limit);
        boolean collectionAvailable = visualVectorStoreService.hasAnyEntity() || !imageResults.isEmpty();
        if (imageResults.isEmpty() && !collectionAvailable) {
            if (visualEmbeddingProperties.shouldFallbackToDescription()) {
                throw new BusinessException("Visual vector collection is empty (no indexed images yet)");
            }
            throw new BusinessException("Visual vector collection is empty: no image has been indexed yet");
        }

        boolean withText = text != null && !text.isBlank();
        double visualImageWeight = withText ? 0.55D : 1.0D;
        double visualTextWeight = withText ? 0.30D : 0.0D;
        double descriptionWeight = withText ? 0.15D : 0.0D;

        Map<Long, FusedImage> fused = new LinkedHashMap<>();
        addVisualResults(fused, imageResults, visualImageWeight);

        String mode = MODE_VISUAL;
        if (withText && visualEmbeddingModelService.supportsText()) {
            try {
                List<Double> textVector = visualEmbeddingModelService.embedText(text);
                List<ImageVectorSearchResult> textVisualResults = visualVectorStoreService.searchVisual(
                        textVector, filter, limit * 2);
                addVisualResults(fused, textVisualResults, visualTextWeight);
                mode = MODE_VISUAL_TEXT;
            } catch (Exception exception) {
                log.warn("Visual text-tower search failed: {}", messageOf(exception));
            }
        }
        if (withText) {
            try {
                List<Double> textEmbedding = embeddingModelService.embedText(text);
                List<ImageVectorSearchResult> descriptionResults = imageVectorStoreService.searchByTextEmbedding(
                        textEmbedding, filter, limit * 2);
                addDescriptionResults(fused, descriptionResults, descriptionWeight);
            } catch (Exception exception) {
                log.warn("Description-vector search failed: {}", messageOf(exception));
            }
        }

        List<VisualImageSearchItem> items = fused.values().stream()
                .sorted(Comparator.comparingDouble(FusedImage::score).reversed())
                .limit(limit)
                .map(fusedImage -> toItem(fusedImage.result()))
                .toList();
        return new VisualImageSearchResponse(
                mode,
                true,
                collectionAvailable,
                false,
                text,
                items
        );
    }

    private void addVisualResults(
            Map<Long, FusedImage> fused,
            List<ImageVectorSearchResult> results,
            double weight
    ) {
        if (results == null) {
            return;
        }
        for (ImageVectorSearchResult result : results) {
            if (result == null || result.imageId() == null) {
                continue;
            }
            FusedImage current = fused.computeIfAbsent(result.imageId(), ignored -> new FusedImage(result));
            current.addScore(normalizedScore(result.score()) * weight);
        }
    }

    private void addDescriptionResults(
            Map<Long, FusedImage> fused,
            List<ImageVectorSearchResult> results,
            double weight
    ) {
        if (results == null) {
            return;
        }
        for (ImageVectorSearchResult result : results) {
            if (result == null || result.imageId() == null) {
                continue;
            }
            FusedImage current = fused.computeIfAbsent(result.imageId(), ignored -> new FusedImage(result));
            current.addScore(normalizedScore(result.score()) * weight);
        }
    }

    private double normalizedScore(Double score) {
        if (score == null) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(1.0D, (score + 1.0D) / 2.0D));
    }

    private VisualImageSearchItem toItem(ImageVectorSearchResult result) {
        Map<String, Object> metadata = result.metadata() == null ? Map.of() : result.metadata();
        return new VisualImageSearchItem(
                result.documentId(),
                result.imageId(),
                result.chunkId(),
                result.pageNo(),
                result.imageUrl(),
                asStringOrNull(metadata.get("fileName")),
                asStringOrNull(metadata.get("fileType")),
                asStringOrNull(metadata.get("sourceType")),
                result.imageType(),
                asStringOrNull(metadata.get("sectionTitle")),
                null,
                normalizedScore(result.score()),
                metadata
        );
    }

    private VisualImageSearchResponse fallbackSearch(
            MultipartFile image,
            String imageDataUrl,
            String text,
            Device device,
            int limit
    ) {
        String imageUrl = null;
        String imageInsight = null;
        try {
            imageUrl = storeSearchImage(image);
        } catch (Exception exception) {
            log.warn("Store uploaded search image failed: {}", messageOf(exception));
        }
        try {
            String input = imageUrl != null ? imageUrl : imageDataUrl;
            imageInsight = imageDescriptionService.describe(input, FALLBACK_DESCRIPTION_PROMPT);
        } catch (Exception exception) {
            log.warn("Image description failed for fallback search: {}", messageOf(exception));
        }

        String queryText = buildQueryText(text, imageInsight);
        if (queryText.isBlank()) {
            throw new BusinessException("Visual search fallback requires text or image description");
        }
        VectorSearchFilter filter = VectorSearchFilter.of(
                device == null ? null : device.getId(),
                List.of(),
                List.of(),
                null
        );
        List<VisualImageSearchItem> items = new ArrayList<>();
        try {
            List<Double> queryVector = embeddingModelService.embedText(queryText);
            List<ImageVectorSearchResult> results = imageVectorStoreService.searchByTextEmbedding(queryVector, filter, limit);
            items = results.stream().map(this::toItem).toList();
        } catch (Exception exception) {
            log.warn("Description fallback search failed: {}", messageOf(exception));
        }
        return new VisualImageSearchResponse(
                MODE_DESCRIPTION_FALLBACK,
                visualEmbeddingModelService.isAvailable(),
                false,
                true,
                displayQueryText(text),
                items
        );
    }

    private String displayQueryText(String text) {
        return text == null || text.isBlank() ? "图片检索" : text.strip();
    }

    private String buildQueryText(String text, String imageInsight) {
        List<String> parts = new ArrayList<>();
        if (text != null && !text.isBlank()) {
            parts.add(text.strip());
        }
        if (imageInsight != null && !imageInsight.isBlank() && !imageInsight.startsWith("未配置")) {
            parts.add("图片信息：" + imageInsight.strip());
        }
        return String.join("\n", parts).strip();
    }

    private String storeSearchImage(MultipartFile image) throws Exception {
        String originalName = image.getOriginalFilename() == null ? "search-image" : image.getOriginalFilename();
        String extension = resolveExtension(originalName);
        String storedName = UUID.randomUUID() + extension;
        Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
        Files.createDirectories(uploadDir);
        Path target = uploadDir.resolve(storedName);
        try (InputStream inputStream = image.getInputStream()) {
            Files.copy(inputStream, target);
        }
        return storageProperties.publicPrefix() + "/" + storedName;
    }

    private String toDataUrl(MultipartFile image) throws Exception {
        byte[] bytes = image.getBytes();
        String extension = resolveExtension(image.getOriginalFilename());
        return "data:image/" + extension + ";base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private String resolveExtension(String fileName) {
        String name = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        int index = name.lastIndexOf('.');
        String extension = index >= 0 && index < name.length() - 1 ? name.substring(index + 1) : "png";
        return switch (extension) {
            case "jpg" -> "jpeg";
            case "jpeg", "png", "webp", "bmp" -> extension;
            default -> "png";
        };
    }

    private Device resolveDevice(String deviceModel) {
        if (deviceModel == null || deviceModel.isBlank()) {
            return null;
        }
        return deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                        .eq(Device::getDeleted, 0)
                        .eq(Device::getStatus, 1)
                        .and(wrapper -> wrapper.eq(Device::getDeviceModel, deviceModel.strip())
                                .or()
                                .like(Device::getDeviceModel, deviceModel.strip())
                                .or()
                                .eq(Device::getDeviceCode, deviceModel.strip())
                                .or()
                                .like(Device::getDeviceName, deviceModel.strip()))
                        .orderByAsc(Device::getId)
                        .last("LIMIT 1"))
                .stream()
                .findFirst()
                .orElse(null);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String asStringOrNull(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? null : text;
    }

    private String messageOf(Exception exception) {
        return exception == null || exception.getMessage() == null
                ? (exception == null ? "unknown" : exception.getClass().getSimpleName())
                : exception.getMessage();
    }

    private static final class FusedImage {
        private final ImageVectorSearchResult result;
        private double score;

        private FusedImage(ImageVectorSearchResult result) {
            this.result = result;
        }

        private void addScore(double value) {
            this.score += value;
        }

        private double score() {
            return score;
        }

        private ImageVectorSearchResult result() {
            return result;
        }
    }
}
