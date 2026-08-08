package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.ImageVectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ImageVectorIndexService {

    private static final Logger log = LoggerFactory.getLogger(ImageVectorIndexService.class);
    private static final int ERROR_MESSAGE_MAX_LENGTH = 500;

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentImageMapper imageMapper;
    private final EmbeddingModelService embeddingModelService;
    private final ImageVectorStoreService imageVectorStoreService;

    public ImageVectorIndexService(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentImageMapper imageMapper,
            EmbeddingModelService embeddingModelService,
            ImageVectorStoreService imageVectorStoreService
    ) {
        this.documentMapper = documentMapper;
        this.imageMapper = imageMapper;
        this.embeddingModelService = embeddingModelService;
        this.imageVectorStoreService = imageVectorStoreService;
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
     * 批量索引图片向量：一次批量 embedding（失败时逐条回退），逐条写入图片向量集合，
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

        List<String> texts = candidates.stream().map(this::vectorText).toList();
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
                    embedding = embeddingModelService.embedText(vectorText(image));
                } catch (Exception embeddingException) {
                    log.warn("Failed to embed image {}: {}", image.getId(), messageOf(embeddingException));
                    markFailed(image, embeddingException.getMessage());
                    continue;
                }
            }
            if (embedding == null || embedding.isEmpty()) {
                markFailed(image, "Empty image embedding");
                continue;
            }

            KnowledgeDocument document = documentMapper.selectById(image.getDocumentId());
            if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
                markFailed(image, "Knowledge document does not exist");
                continue;
            }
            try {
                String vectorId = buildVectorId(image.getId());
                imageVectorStoreService.upsertImage(document, image, embedding, vectorText(image), vectorId);
                image.setVectorId(vectorId);
                image.setVectorStatus(VectorStatus.INDEXED);
                image.setErrorMessage(null);
                imageMapper.updateById(image);
            } catch (Exception exception) {
                log.warn("Failed to index image vector for image {}", image.getId(), exception);
                markFailed(image, exception.getMessage());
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
            return;
        }

        KnowledgeDocument document = documentMapper.selectById(image.getDocumentId());
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            markFailed(image, "Knowledge document does not exist");
            return;
        }

        String vectorId = buildVectorId(image.getId());
        try {
            image.setVectorStatus(VectorStatus.INDEXING);
            image.setErrorMessage(null);
            imageMapper.updateById(image);

            List<Double> embedding = embeddingModelService.embedText(vectorText);
            imageVectorStoreService.upsertImage(document, image, embedding, vectorText, vectorId);

            image.setVectorId(vectorId);
            image.setVectorStatus(VectorStatus.INDEXED);
            image.setErrorMessage(null);
            imageMapper.updateById(image);
        } catch (Exception exception) {
            log.warn("Failed to index image vector for image {}", image.getId(), exception);
            markFailed(image, exception.getMessage());
        }
    }

    public void deleteByDocumentId(Long documentId) {
        if (documentId == null) {
            return;
        }
        imageVectorStoreService.deleteByDocumentId(documentId);
        List<KnowledgeDocumentImage> images = imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDocumentId, documentId));
        for (KnowledgeDocumentImage image : images) {
            image.setVectorId(null);
            image.setVectorStatus(VectorStatus.NOT_INDEXED);
            imageMapper.updateById(image);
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
