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
        for (KnowledgeDocumentImage image : images) {
            indexImage(image);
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

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= ERROR_MESSAGE_MAX_LENGTH ? value : value.substring(0, ERROR_MESSAGE_MAX_LENGTH);
    }
}
