package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.document.DocumentImageExtractor;
import com.it.g.aifix.service.document.DocumentTextExtractor;
import com.it.g.aifix.service.document.ExtractedDocumentImage;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class DocumentIndexingService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIndexingService.class);
    private static final int CHUNK_SIZE = 800;
    private static final int CHUNK_OVERLAP = 120;
    private static final String IMAGE_PARSE_STATUS_EXTRACTED = "EXTRACTED";

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;
    private final KnowledgeDocumentImageMapper imageMapper;
    private final VectorStoreService vectorStoreService;
    private final ImageVectorIndexService imageVectorIndexService;
    private final KnowledgeDocumentImageService knowledgeDocumentImageService;
    private final StorageProperties storageProperties;
    private final List<DocumentTextExtractor> textExtractors;
    private final List<DocumentImageExtractor> imageExtractors;
    private final ObjectMapper objectMapper;

    public DocumentIndexingService(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper,
            VectorStoreService vectorStoreService,
            ImageVectorIndexService imageVectorIndexService,
            KnowledgeDocumentImageService knowledgeDocumentImageService,
            StorageProperties storageProperties,
            List<DocumentTextExtractor> textExtractors,
            List<DocumentImageExtractor> imageExtractors,
            ObjectMapper objectMapper
    ) {
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.imageMapper = imageMapper;
        this.vectorStoreService = vectorStoreService;
        this.imageVectorIndexService = imageVectorIndexService;
        this.knowledgeDocumentImageService = knowledgeDocumentImageService;
        this.storageProperties = storageProperties;
        this.textExtractors = textExtractors == null ? List.of() : textExtractors;
        this.imageExtractors = imageExtractors == null ? List.of() : imageExtractors;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void parseDocument(Long documentId) throws Exception {
        KnowledgeDocument document = approvedDocument(documentId);
        document.setParseStatus("PARSING");
        document.setVectorStatus(VectorStatus.INDEXING);
        documentMapper.updateById(document);

        chunkMapper.delete(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId));
        imageMapper.delete(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDocumentId, documentId));

        List<String> chunks = splitText(extractText(document));
        for (int index = 0; index < chunks.size(); index++) {
            KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
            chunk.setDocumentId(documentId);
            chunk.setChunkIndex(index);
            chunk.setChunkText(chunks.get(index));
            chunk.setTokenCount(roughTokenCount(chunks.get(index)));
            chunk.setVectorStatus(VectorStatus.NOT_INDEXED);
            chunkMapper.insert(chunk);
        }

        document.setParseStatus("PARSED");
        document.setChunkCount(chunks.size());
        documentMapper.updateById(document);
    }

    @Transactional
    public List<Long> extractImages(Long documentId) throws Exception {
        KnowledgeDocument document = approvedDocument(documentId);
        imageVectorIndexService.deleteByDocumentId(documentId);
        return extractImageAssets(document).stream()
                .map(KnowledgeDocumentImage::getId)
                .toList();
    }

    @Transactional
    public void describeImage(Long imageId) throws Exception {
        existingImage(imageId);
        knowledgeDocumentImageService.regenerateDescription(imageId);
    }

    @Transactional
    public void indexTextChunks(Long documentId) {
        approvedDocument(documentId);
        vectorStoreService.deleteByDocumentId(documentId);
        vectorStoreService.upsertChunks(documentId);
    }

    @Transactional
    public void indexImage(Long imageId) {
        KnowledgeDocumentImage image = existingImage(imageId);
        imageVectorIndexService.indexImage(image);
        KnowledgeDocumentImage refreshed = imageMapper.selectById(imageId);
        if (refreshed != null && VectorStatus.FAILED.equals(refreshed.getVectorStatus())) {
            throw new BusinessException(refreshed.getErrorMessage() == null
                    ? "Image vector indexing failed"
                    : refreshed.getErrorMessage());
        }
    }

    private KnowledgeDocument approvedDocument(Long documentId) {
        KnowledgeDocument document = documentMapper.selectById(documentId);
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            throw new BusinessException("Knowledge document does not exist");
        }
        if (!ReviewStatus.APPROVED.equals(document.getReviewStatus())) {
            throw new BusinessException("Unapproved knowledge document cannot be indexed");
        }
        return document;
    }

    private KnowledgeDocumentImage existingImage(Long imageId) {
        KnowledgeDocumentImage image = imageMapper.selectById(imageId);
        if (image == null || Integer.valueOf(1).equals(image.getDeleted())) {
            throw new BusinessException("Knowledge document image does not exist");
        }
        return image;
    }

    private String extractText(KnowledgeDocument document) throws Exception {
        Path path = resolveStoredPath(document.getFileUrl());
        if (!Files.exists(path)) {
            throw new BusinessException("Document source file does not exist for text extraction: " + path);
        }
        DocumentTextExtractor extractor = textExtractors.stream()
                .filter(candidate -> candidate.supports(document, path))
                .findFirst()
                .orElse(null);
        if (extractor != null) {
            return extractor.extractText(document, path);
        }
        throw new BusinessException("Unsupported document file type for text extraction: " + document.getFileType());
    }

    private Path resolveStoredPath(String fileUrl) {
        String publicPrefix = storageProperties.publicPrefix();
        String fileName = fileUrl == null ? "" : fileUrl.replaceFirst("^" + publicPrefix + "/?", "");
        return Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize().resolve(fileName).normalize();
    }

    private List<KnowledgeDocumentImage> extractImageAssets(KnowledgeDocument document) throws Exception {
        DocumentImageExtractor extractor = imageExtractors.stream()
                .filter(candidate -> candidate.supports(document))
                .findFirst()
                .orElse(null);
        if (extractor == null) {
            return List.of();
        }

        Path sourcePath = resolveStoredPath(document.getFileUrl());
        if (!Files.exists(sourcePath)) {
            throw new BusinessException("Document source file does not exist for image extraction: " + sourcePath);
        }
        List<KnowledgeDocumentImage> images = new ArrayList<>();
        List<ExtractedDocumentImage> extractedImages = extractor.extractImages(document, sourcePath);
        for (ExtractedDocumentImage extractedImage : extractedImages) {
            images.add(insertExtractedImage(document, extractedImage));
        }
        log.info("Extracted {} image assets from knowledge document {}", extractedImages.size(), document.getId());
        return images;
    }

    private KnowledgeDocumentImage insertExtractedImage(KnowledgeDocument document, ExtractedDocumentImage extractedImage) {
        KnowledgeDocumentImage image = new KnowledgeDocumentImage();
        image.setDocumentId(document.getId());
        image.setImageKey(extractedImage.imageKey());
        image.setImageUrl(extractedImage.imageUrl());
        image.setFileName(extractedImage.fileName());
        image.setPageNo(extractedImage.pageNo());
        image.setImageIndex(extractedImage.imageIndex());
        image.setImageType("OTHER");
        image.setVectorStatus(VectorStatus.NOT_INDEXED);
        image.setParseStatus(IMAGE_PARSE_STATUS_EXTRACTED);
        image.setMetadataJson(metadataJson(document, extractedImage));
        image.setDeleted(0);
        return knowledgeDocumentImageService.save(image);
    }

    private String metadataJson(KnowledgeDocument document, ExtractedDocumentImage extractedImage) {
        try {
            return objectMapper.writeValueAsString(Map.of(
                    "source", "pdf",
                    "documentId", document.getId(),
                    "sourceFileName", nullToEmpty(document.getFileName()),
                    "pageNo", nullToEmpty(extractedImage.pageNo()),
                    "imageIndex", nullToEmpty(extractedImage.imageIndex()),
                    "width", nullToEmpty(extractedImage.width()),
                    "height", nullToEmpty(extractedImage.height())
            ));
        } catch (Exception exception) {
            return "{}";
        }
    }

    private List<String> splitText(String text) {
        String normalized = text == null ? "" : text.strip();
        if (normalized.isBlank()) {
            throw new BusinessException("Document content is empty and cannot be chunked");
        }
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(normalized.length(), start + CHUNK_SIZE);
            chunks.add(normalized.substring(start, end));
            if (end == normalized.length()) {
                break;
            }
            start = Math.max(0, end - CHUNK_OVERLAP);
        }
        return chunks;
    }

    private int roughTokenCount(String text) {
        return Math.max(1, text.length() / 2);
    }

    private String nullToEmpty(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
