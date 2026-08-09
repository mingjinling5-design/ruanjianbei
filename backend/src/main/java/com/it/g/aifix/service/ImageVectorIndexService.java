package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.ai.visual.VisualEmbeddingModelService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.ImageVectorStoreService;
import com.it.g.aifix.service.vector.VisualVectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

@Service
public class ImageVectorIndexService {

    private static final Logger log = LoggerFactory.getLogger(ImageVectorIndexService.class);
    private static final int ERROR_MESSAGE_MAX_LENGTH = 500;
    /** 图片描述做文本 embedding 的输入上限（网关 tokenizer 对中文/结构文本比率最高约 1.8 token/字，512 上限留余量）。 */
    private static final int EMBEDDING_TEXT_MAX_CHARS = 260;
    private static final String VISUAL_VECTOR_ID_PREFIX = "vimg-";

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentImageMapper imageMapper;
    private final EmbeddingModelService embeddingModelService;
    private final ImageVectorStoreService imageVectorStoreService;
    private final VisualEmbeddingModelService visualEmbeddingModelService;
    private final VisualVectorStoreService visualVectorStoreService;
    private final StorageProperties storageProperties;

    public ImageVectorIndexService(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentImageMapper imageMapper,
            EmbeddingModelService embeddingModelService,
            ImageVectorStoreService imageVectorStoreService,
            VisualEmbeddingModelService visualEmbeddingModelService,
            VisualVectorStoreService visualVectorStoreService,
            StorageProperties storageProperties
    ) {
        this.documentMapper = documentMapper;
        this.imageMapper = imageMapper;
        this.embeddingModelService = embeddingModelService;
        this.imageVectorStoreService = imageVectorStoreService;
        this.visualEmbeddingModelService = visualEmbeddingModelService;
        this.visualVectorStoreService = visualVectorStoreService;
        this.storageProperties = storageProperties;
    }

    public void indexDocumentImages(Long documentId) {
        if (documentId == null) {
            return;
        }
        List<KnowledgeDocumentImage> images = imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDocumentId, documentId)
                .eq(KnowledgeDocumentImage::getDeleted, 0)
                .orderByAsc(KnowledgeDocumentImage::getPageNo)
                .orderByAsc(KnowledgeDocumentImage::getImageIndex)
                .orderByAsc(KnowledgeDocumentImage::getId));
        indexImages(images);
    }

    /**
     * 批量索引图片向量：先批量文本 embedding（失败时逐条回退），逐条写入描述向量集合；
     * 同时在原图基础上生成视觉向量写入独立视觉集合（与描述向量同生命周期）。
     * 失败条目记录具体 imageId 与错误信息后继续，不整体丢失。
     */
    public void indexImages(List<KnowledgeDocumentImage> images) {
        if (images == null || images.isEmpty()) {
            return;
        }
        List<KnowledgeDocumentImage> candidates = new ArrayList<>(images.size());
        for (KnowledgeDocumentImage image : images) {
            if (image == null || image.getId() == null) {
                continue;
            }
            String vectorText = vectorText(image);
            if (vectorText.isBlank()) {
                image.setVectorId(null);
                image.setVectorStatus(VectorStatus.NOT_INDEXED);
                image.setErrorMessage(null);
                imageMapper.updateById(image);
                indexVisualVector(image, null, true);
                continue;
            }
            KnowledgeDocument document = documentMapper.selectById(image.getDocumentId());
            if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
                markFailed(image, "Knowledge document does not exist");
                continue;
            }
            image.setVectorStatus(VectorStatus.INDEXING);
            image.setErrorMessage(null);
            imageMapper.updateById(image);
            candidates.add(image);
        }
        if (candidates.isEmpty()) {
            return;
        }

        List<String> texts = candidates.stream().map(this::embeddingText).toList();
        List<List<Double>> embeddings = null;
        try {
            embeddings = embeddingModelService.embedTexts(texts);
        } catch (Exception batchException) {
            log.warn("Batch image embedding failed for {} images: {}; falling back to per-image embedding",
                    texts.size(), messageOf(batchException));
        }

        for (int index = 0; index < candidates.size(); index++) {
            KnowledgeDocumentImage image = candidates.get(index);
            List<Double> embedding = embeddings != null && index < embeddings.size()
                    ? embeddings.get(index)
                    : null;
            if (embedding == null || embedding.isEmpty()) {
                try {
                    embedding = embeddingModelService.embedText(embeddingText(image));
                } catch (Exception embeddingException) {
                    log.warn("Failed to embed image {}: {}", image.getId(), messageOf(embeddingException));
                    markFailed(image, embeddingException.getMessage());
                    indexVisualVector(image, null, true);
                    continue;
                }
            }
            if (embedding == null || embedding.isEmpty()) {
                markFailed(image, "Empty image embedding");
                indexVisualVector(image, null, true);
                continue;
            }

            KnowledgeDocument document = documentMapper.selectById(image.getDocumentId());
            if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
                markFailed(image, "Knowledge document does not exist");
                indexVisualVector(image, null, true);
                continue;
            }
            try {
                String vectorId = buildVectorId(image.getId());
                imageVectorStoreService.upsertImage(document, image, embedding, vectorText(image), vectorId);
                image.setVectorId(vectorId);
                image.setVectorStatus(VectorStatus.INDEXED);
                image.setErrorMessage(null);
                indexVisualVector(image, document, false);
                imageMapper.updateById(image);
            } catch (Exception exception) {
                log.warn("Failed to index image vector for image {}", image.getId(), exception);
                markFailed(image, exception.getMessage());
                indexVisualVector(image, null, true);
            }
        }
    }

    public void indexImage(KnowledgeDocumentImage image) {
        if (image == null || image.getId() == null) {
            return;
        }
        String vectorText = vectorText(image);
        if (vectorText.isBlank()) {
            image.setVectorId(null);
            image.setVectorStatus(VectorStatus.NOT_INDEXED);
            image.setErrorMessage(null);
            imageMapper.updateById(image);
            indexVisualVector(image, null, true);
            return;
        }

        KnowledgeDocument document = documentMapper.selectById(image.getDocumentId());
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            markFailed(image, "Knowledge document does not exist");
            indexVisualVector(image, null, true);
            return;
        }

        String vectorId = buildVectorId(image.getId());
        boolean textAlreadyIndexed = VectorStatus.INDEXED.equals(image.getVectorStatus())
                && image.getVectorId() != null && !image.getVectorId().isBlank();
        try {
            image.setVectorStatus(VectorStatus.INDEXING);
            image.setErrorMessage(null);
            imageMapper.updateById(image);

            if (!textAlreadyIndexed) {
                List<Double> embedding = embeddingModelService.embedText(embeddingText(image));
                imageVectorStoreService.upsertImage(document, image, embedding, vectorText, vectorId);
                image.setVectorId(vectorId);
            }

            image.setVectorStatus(VectorStatus.INDEXED);
            image.setErrorMessage(null);
            indexVisualVector(image, document, false);
            imageMapper.updateById(image);
        } catch (Exception exception) {
            log.warn("Failed to index image vector for image {}", image.getId(), exception);
            markFailed(image, exception.getMessage());
            indexVisualVector(image, null, true);
        }
    }

    public void deleteByDocumentId(Long documentId) {
        if (documentId == null) {
            return;
        }
        imageVectorStoreService.deleteByDocumentId(documentId);
        visualVectorStoreService.deleteByDocumentId(documentId);
        List<KnowledgeDocumentImage> images = imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDocumentId, documentId));
        for (KnowledgeDocumentImage image : images) {
            image.setVectorId(null);
            image.setVectorStatus(VectorStatus.NOT_INDEXED);
            image.setVisualVectorId(null);
            image.setVisualVectorStatus(VectorStatus.NOT_INDEXED);
            imageMapper.updateById(image);
        }
    }

    /**
     * 原图 -> 视觉 embedding -> 独立视觉集合。
     * 视觉模型不可用时静默降级（保持描述向量索引不受影响）。
     *
     * @param persist true 时立即写库（用于文本索引失败的独立路径），false 时仅更新内存对象（与文本状态一次写库）。
     */
    private void indexVisualVector(KnowledgeDocumentImage image, KnowledgeDocument document, boolean persist) {
        if (image == null || image.getId() == null) {
            return;
        }
        if (!visualEmbeddingModelService.isAvailable()) {
            image.setVisualVectorId(null);
            image.setVisualVectorStatus(VectorStatus.NOT_INDEXED);
            if (persist) {
                imageMapper.updateById(image);
            }
            return;
        }
        String imageInput;
        try {
            imageInput = toModelImageInput(image);
        } catch (Exception exception) {
            log.warn("Visual indexing skipped for image {}: cannot resolve original image: {}",
                    image.getId(), messageOf(exception));
            image.setVisualVectorId(null);
            image.setVisualVectorStatus(VectorStatus.NOT_INDEXED);
            if (persist) {
                imageMapper.updateById(image);
            }
            return;
        }
        try {
            KnowledgeDocument resolvedDocument = document != null
                    ? document
                    : documentMapper.selectById(image.getDocumentId());
            if (resolvedDocument == null || Integer.valueOf(1).equals(resolvedDocument.getDeleted())) {
                image.setVisualVectorId(null);
                image.setVisualVectorStatus(VectorStatus.NOT_INDEXED);
                if (persist) {
                    imageMapper.updateById(image);
                }
                return;
            }
            List<Double> embedding = visualEmbeddingModelService.embedImage(imageInput);
            String visualVectorId = buildVisualVectorId(image.getId());
            visualVectorStoreService.upsertVisual(resolvedDocument, image, embedding, visualVectorId);
            image.setVisualVectorId(visualVectorId);
            image.setVisualVectorStatus(VectorStatus.INDEXED);
            if (persist) {
                imageMapper.updateById(image);
            }
        } catch (Exception exception) {
            log.warn("Failed to index visual vector for image {}", image.getId(), exception);
            image.setVisualVectorId(null);
            image.setVisualVectorStatus(VectorStatus.FAILED);
            if (persist) {
                imageMapper.updateById(image);
            }
        }
    }

    private String vectorText(KnowledgeDocumentImage image) {
        if (image.getSearchableText() != null && !image.getSearchableText().isBlank()) {
            return image.getSearchableText().strip();
        }
        if (image.getDescription() != null && !image.getDescription().isBlank()) {
            return image.getDescription().strip();
        }
        return "";
    }

    /** embedding 输入截断，避免超长描述超过 embedding 服务的单条 token 上限；原描述保留用于展示。 */
    private String embeddingText(KnowledgeDocumentImage image) {
        String text = vectorText(image);
        if (text.length() <= EMBEDDING_TEXT_MAX_CHARS) {
            return text;
        }
        return text.substring(0, EMBEDDING_TEXT_MAX_CHARS);
    }

    private String toModelImageInput(KnowledgeDocumentImage image) throws Exception {
        if (image.getImageUrl() == null || image.getImageUrl().isBlank()) {
            throw new BusinessException("Image url must not be blank");
        }
        String normalizedUrl = image.getImageUrl().strip();
        if (isRemoteUrl(normalizedUrl)) {
            return normalizedUrl;
        }
        Path imagePath = resolveStoredPath(normalizedUrl);
        if (Files.exists(imagePath)) {
            return toDataUrl(imagePath);
        }
        throw new BusinessException("Original image file does not exist: " + normalizedUrl);
    }

    private boolean isRemoteUrl(String value) {
        String lower = value == null ? "" : value.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("data:image/");
    }

    private Path resolveStoredPath(String fileUrl) {
        String normalized = fileUrl == null ? "" : fileUrl.strip();
        String publicPrefix = storageProperties.publicPrefix() == null ? "" : storageProperties.publicPrefix().strip();
        if (!publicPrefix.isBlank() && normalized.startsWith(publicPrefix)) {
            normalized = normalized.substring(publicPrefix.length());
        }
        normalized = normalized.replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize().resolve(normalized).normalize();
    }

    private String toDataUrl(Path imagePath) throws Exception {
        String extension = resolveExtension(imagePath);
        byte[] bytes = Files.readAllBytes(imagePath);
        return "data:image/" + extension + ";base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private String resolveExtension(Path imagePath) {
        String fileName = imagePath.getFileName() == null ? "" : imagePath.getFileName().toString().toLowerCase(Locale.ROOT);
        int index = fileName.lastIndexOf('.');
        String extension = index >= 0 && index < fileName.length() - 1 ? fileName.substring(index + 1) : "png";
        return switch (extension) {
            case "jpg" -> "jpeg";
            case "jpeg", "png", "webp", "bmp" -> extension;
            default -> "png";
        };
    }

    private void markFailed(KnowledgeDocumentImage image, String message) {
        image.setVectorStatus(VectorStatus.FAILED);
        image.setErrorMessage(truncate(message == null || message.isBlank() ? "Image vector indexing failed" : message));
        imageMapper.updateById(image);
    }

    private String buildVectorId(Long imageId) {
        if (imageId == null) {
            throw new BusinessException("Image id is required");
        }
        return "img-" + imageId;
    }

    private String buildVisualVectorId(Long imageId) {
        if (imageId == null) {
            throw new BusinessException("Image id is required");
        }
        return VISUAL_VECTOR_ID_PREFIX + imageId;
    }

    private String messageOf(Exception exception) {
        return exception == null || exception.getMessage() == null
                ? (exception == null ? "unknown" : exception.getClass().getSimpleName())
                : exception.getMessage();
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= ERROR_MESSAGE_MAX_LENGTH ? value : value.substring(0, ERROR_MESSAGE_MAX_LENGTH);
    }
}
