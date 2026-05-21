package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.dto.KnowledgeSearchItem;
import com.it.g.aifix.dto.KnowledgeSearchResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.VectorSearchResult;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class KnowledgeSearchService {

    private final EmbeddingModelService embeddingModelService;
    private final ImageDescriptionService imageDescriptionService;
    private final VectorStoreService vectorStoreService;
    private final DeviceMapper deviceMapper;
    private final KnowledgeDocumentMapper documentMapper;
    private final StorageProperties storageProperties;

    public KnowledgeSearchService(
            EmbeddingModelService embeddingModelService,
            ImageDescriptionService imageDescriptionService,
            VectorStoreService vectorStoreService,
            DeviceMapper deviceMapper,
            KnowledgeDocumentMapper documentMapper,
            StorageProperties storageProperties
    ) {
        this.embeddingModelService = embeddingModelService;
        this.imageDescriptionService = imageDescriptionService;
        this.vectorStoreService = vectorStoreService;
        this.deviceMapper = deviceMapper;
        this.documentMapper = documentMapper;
        this.storageProperties = storageProperties;
    }

    public KnowledgeSearchResponse search(String text, MultipartFile image, String deviceModel, Integer topK) {
        Device device = resolveDevice(deviceModel);
        String imageInsight = extractImageInsight(image);
        String queryText = buildQuery(text, imageInsight, deviceModel);
        if (queryText.isBlank()) {
            throw new BusinessException("文本、图片或设备型号至少需要提供一项");
        }

        int limit = topK == null || topK <= 0 ? 5 : Math.min(topK, 20);
        List<VectorSearchResult> vectorResults = searchByEmbedding(queryText, device == null ? null : device.getId(), limit);
        if (vectorResults.isEmpty()) {
            vectorResults = vectorStoreService.searchByText(queryText, device == null ? null : device.getId(), limit);
        }
        return new KnowledgeSearchResponse(queryText, imageInsight, deviceModel, toItems(vectorResults));
    }

    private Device resolveDevice(String deviceModel) {
        if (deviceModel == null || deviceModel.isBlank()) {
            return null;
        }
        return deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                        .eq(Device::getDeleted, 0)
                        .eq(Device::getStatus, 1)
                        .and(wrapper -> wrapper.eq(Device::getDeviceModel, deviceModel)
                                .or()
                                .like(Device::getDeviceModel, deviceModel)))
                .stream()
                .findFirst()
                .orElse(null);
    }

    private String extractImageInsight(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            return null;
        }
        try {
            String imageUrl = storeSearchImage(image);
            String insight = imageDescriptionService.describe(imageUrl, null);
            return insight == null || insight.isBlank() ? null : insight;
        } catch (Exception exception) {
            return null;
        }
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

    private String buildQuery(String text, String imageInsight, String deviceModel) {
        List<String> parts = new ArrayList<>();
        if (text != null && !text.isBlank()) {
            parts.add(text);
        }
        if (deviceModel != null && !deviceModel.isBlank()) {
            parts.add("设备型号：" + deviceModel);
        }
        if (imageInsight != null && !imageInsight.isBlank() && !imageInsight.startsWith("未配置")) {
            parts.add("图片信息：" + imageInsight);
        }
        return String.join("\n", parts).strip();
    }

    private List<VectorSearchResult> searchByEmbedding(String queryText, Long deviceId, int topK) {
        try {
            List<Double> queryVector = embeddingModelService.embedText(queryText);
            return vectorStoreService.search(queryVector, deviceId, topK);
        } catch (Exception exception) {
            return List.of();
        }
    }

    private List<KnowledgeSearchItem> toItems(List<VectorSearchResult> results) {
        return results.stream()
                .map(result -> {
                    KnowledgeDocument document = documentMapper.selectById(result.documentId());
                    return new KnowledgeSearchItem(
                            result.documentId(),
                            result.chunkId(),
                            document == null ? null : document.getTitle(),
                            document == null ? null : document.getFileUrl(),
                            result.score(),
                            result.text()
                    );
                })
                .toList();
    }

    private String resolveExtension(String fileName) {
        int index = fileName.lastIndexOf(".");
        return index >= 0 ? fileName.substring(index).toLowerCase() : ".bin";
    }
}
