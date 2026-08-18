package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.RagSourceLocation;
import com.it.g.aifix.dto.response.KnowledgeChunkContextResponse;
import com.it.g.aifix.dto.response.KnowledgeDocumentImageResponse;
import com.it.g.aifix.dto.response.KnowledgeDocumentOutlineResponse;
import com.it.g.aifix.dto.response.KnowledgePageOcrResponse;
import com.it.g.aifix.dto.response.KnowledgeViewerResponse;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class KnowledgeViewerService {

    private static final int DEFAULT_CONTEXT_WINDOW = 1;
    private static final int MAX_CONTEXT_WINDOW = 5;
    private static final int MAX_OUTLINE_ITEMS = 500;

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;
    private final KnowledgeDocumentImageMapper imageMapper;
    private final StorageProperties storageProperties;
    private final RagSourceLocationFactory sourceLocationFactory;
    private final ObjectMapper objectMapper;

    public KnowledgeViewerService(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper,
            StorageProperties storageProperties,
            RagSourceLocationFactory sourceLocationFactory,
            ObjectMapper objectMapper
    ) {
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.imageMapper = imageMapper;
        this.storageProperties = storageProperties;
        this.sourceLocationFactory = sourceLocationFactory;
        this.objectMapper = objectMapper;
    }

    public KnowledgeViewerResponse viewer(Long documentId) {
        KnowledgeDocument document = requireDocument(documentId);
        KnowledgeDocumentChunk firstChunk = firstChunk(documentId);
        Integer defaultPage = firstChunk == null ? firstImagePage(documentId) : firstChunk.getPageNumber();
        Long defaultChunkId = firstChunk == null ? null : firstChunk.getId();
        return new KnowledgeViewerResponse(
                document.getId(),
                document.getTitle(),
                document.getFileName(),
                document.getFileType(),
                document.getParseStatus(),
                document.getVectorStatus(),
                documentSourceUrl(document.getId()),
                documentSourceUrl(document.getId()),
                viewerUrl(document.getId(), defaultPage, defaultChunkId, null, firstChunk == null ? null : firstChunk.getAnchor()),
                defaultPage,
                defaultChunkId,
                capabilities(document)
        );
    }

    public DocumentFilePayload documentFile(Long documentId) {
        KnowledgeDocument document = requireDocument(documentId);
        Path path = resolveStoredPath(document.getFileUrl());
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(
                    new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                            .eq(KnowledgeDocumentChunk::getDocumentId, documentId)
                            .orderByAsc(KnowledgeDocumentChunk::getChunkIndex)
                            .orderByAsc(KnowledgeDocumentChunk::getId)
            );
            String extractedText = chunks.stream()
                    .map(KnowledgeDocumentChunk::getChunkText)
                    .filter(this::hasText)
                    .reduce((left, right) -> left + System.lineSeparator() + System.lineSeparator() + right)
                    .orElse("");
            if (extractedText.isBlank()) {
                throw BusinessException.badRequest("知识库原文件不存在，且没有可用的解析内容");
            }
            String fallbackName = firstNonBlank(document.getTitle(), "knowledge-document-" + documentId) + ".txt";
            return new DocumentFilePayload(
                    fallbackName,
                    "text/plain; charset=UTF-8",
                    new ByteArrayResource(extractedText.getBytes(StandardCharsets.UTF_8))
            );
        }
        return new DocumentFilePayload(
                document.getFileName() == null || document.getFileName().isBlank()
                        ? path.getFileName().toString()
                        : document.getFileName(),
                contentType(document),
                new PathResource(path)
        );
    }

    public String documentText(Long documentId) {
        KnowledgeDocument document = requireDocument(documentId);
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(
                new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                        .eq(KnowledgeDocumentChunk::getDocumentId, documentId)
                        .orderByAsc(KnowledgeDocumentChunk::getChunkIndex)
                        .orderByAsc(KnowledgeDocumentChunk::getId)
        );
        return chunks.stream()
                .filter(chunk -> !"IMAGE_DESCRIPTION".equalsIgnoreCase(chunk.getSourceType()))
                .map(chunk -> {
                    String text = chunk.getChunkText();
                    if (!hasText(text)) return "";
                    String section = firstNonBlank(chunk.getSectionTitle(), "");
                    String page = chunk.getPageNumber() == null ? "" : "第" + chunk.getPageNumber() + "页";
                    String prefix = List.of(section, page).stream().filter(this::hasText).reduce((left, right) -> left + " · " + right).orElse("");
                    return prefix.isBlank() ? text : "[" + prefix + "] " + text;
                })
                .filter(this::hasText)
                .reduce((left, right) -> left + System.lineSeparator() + System.lineSeparator() + right)
                .orElse("");
    }

    public KnowledgeChunkContextResponse chunkContext(Long documentId, Long chunkId, Integer before, Integer after) {
        KnowledgeDocument document = requireDocument(documentId);
        KnowledgeDocumentChunk target = requireChunk(documentId, chunkId);
        int beforeWindow = normalizeContextWindow(before);
        int afterWindow = normalizeContextWindow(after);
        List<KnowledgeDocumentChunk> contextChunks = contextChunks(documentId, target, beforeWindow, afterWindow);
        List<KnowledgeDocumentImageResponse> relatedImages = relatedImages(target).stream()
                .map(this::toImageResponse)
                .toList();
        return new KnowledgeChunkContextResponse(
                document.getId(),
                document.getTitle(),
                document.getFileType(),
                toChunkContextItem(document, target),
                contextChunks.stream().map(chunk -> toChunkContextItem(document, chunk)).toList(),
                relatedImages
        );
    }

    public KnowledgePageOcrResponse pageOcr(Long documentId, Integer pageNumber) {
        if (pageNumber == null || pageNumber <= 0) {
            throw BusinessException.badRequest("页码必须大于 0");
        }
        KnowledgeDocument document = requireDocument(documentId);
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId)
                .eq(KnowledgeDocumentChunk::getPageNumber, pageNumber)
                .orderByAsc(KnowledgeDocumentChunk::getChunkIndex)
                .orderByAsc(KnowledgeDocumentChunk::getId));
        List<KnowledgeDocumentImage> images = imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDeleted, 0)
                .eq(KnowledgeDocumentImage::getDocumentId, documentId)
                .eq(KnowledgeDocumentImage::getPageNo, pageNumber)
                .orderByAsc(KnowledgeDocumentImage::getImageIndex)
                .orderByAsc(KnowledgeDocumentImage::getId));
        List<KnowledgePageOcrResponse.PageTextBlock> textBlocks = chunks.stream()
                .map(chunk -> toPageTextBlock(document, chunk))
                .toList();
        List<KnowledgePageOcrResponse.PageHighlight> highlights = new ArrayList<>();
        for (KnowledgeDocumentChunk chunk : chunks) {
            Object bbox = bbox(chunk);
            if (bbox != null) {
                highlights.add(new KnowledgePageOcrResponse.PageHighlight(
                        chunk.getId(),
                        null,
                        chunk.getChunkText(),
                        bbox,
                        chunk.getSourceType(),
                        chunk.getOcrProvider(),
                        chunk.getOcrConfidence()
                ));
            }
        }
        for (KnowledgeDocumentImage image : images) {
            Object bbox = metadataValue(image.getMetadataJson(), "bbox");
            if (bbox != null) {
                highlights.add(new KnowledgePageOcrResponse.PageHighlight(
                        image.getChunkId(),
                        image.getId(),
                        firstNonBlank(image.getSearchableText(), image.getDescription()),
                        bbox,
                        "IMAGE_DESCRIPTION",
                        null,
                        null
                ));
            }
        }
        return new KnowledgePageOcrResponse(
                document.getId(),
                document.getTitle(),
                document.getFileType(),
                pageNumber,
                documentSourceUrl(document.getId()),
                viewerUrl(document.getId(), pageNumber, null, null, "page-" + pageNumber),
                textBlocks,
                highlights,
                images.stream().map(this::toImageResponse).toList()
        );
    }

    public KnowledgeDocumentOutlineResponse outline(Long documentId) {
        KnowledgeDocument document = requireDocument(documentId);
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId)
                .orderByAsc(KnowledgeDocumentChunk::getChunkIndex)
                .orderByAsc(KnowledgeDocumentChunk::getId));
        List<KnowledgeDocumentOutlineResponse.OutlineItem> items = buildOutlineItems(document, chunks);
        if (items.isEmpty()) {
            items = List.of(new KnowledgeDocumentOutlineResponse.OutlineItem(
                    "DOCUMENT",
                    firstNonBlank(document.getTitle(), document.getFileName(), "文档"),
                    null,
                    null,
                    null,
                    null,
                    viewerUrl(document.getId(), null, null, null, null)
            ));
        }
        return new KnowledgeDocumentOutlineResponse(document.getId(), document.getTitle(), document.getFileType(), items);
    }

    private KnowledgeDocument requireDocument(Long documentId) {
        if (documentId == null) {
            throw BusinessException.badRequest("文档 ID 不能为空");
        }
        KnowledgeDocument document = documentMapper.selectById(documentId);
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            throw BusinessException.badRequest("知识库文档不存在");
        }
        if (!UserContextHolder.get().roles().contains(RoleCodes.ADMINISTRATOR)
                && !ReviewStatus.APPROVED.equalsIgnoreCase(document.getReviewStatus())) {
            throw BusinessException.forbidden("知识文档尚未通过审核");
        }
        return document;
    }

    private KnowledgeDocumentChunk requireChunk(Long documentId, Long chunkId) {
        if (chunkId == null) {
            throw BusinessException.badRequest("chunkId 不能为空");
        }
        KnowledgeDocumentChunk chunk = chunkMapper.selectById(chunkId);
        if (chunk == null || !documentId.equals(chunk.getDocumentId())) {
            throw BusinessException.badRequest("文档分块不存在");
        }
        return chunk;
    }

    private KnowledgeDocumentChunk firstChunk(Long documentId) {
        return chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                        .eq(KnowledgeDocumentChunk::getDocumentId, documentId)
                        .orderByAsc(KnowledgeDocumentChunk::getChunkIndex)
                        .orderByAsc(KnowledgeDocumentChunk::getId)
                        .last("LIMIT 1"))
                .stream()
                .findFirst()
                .orElse(null);
    }

    private Integer firstImagePage(Long documentId) {
        return imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                        .eq(KnowledgeDocumentImage::getDeleted, 0)
                        .eq(KnowledgeDocumentImage::getDocumentId, documentId)
                        .isNotNull(KnowledgeDocumentImage::getPageNo)
                        .orderByAsc(KnowledgeDocumentImage::getPageNo)
                        .orderByAsc(KnowledgeDocumentImage::getImageIndex)
                        .last("LIMIT 1"))
                .stream()
                .map(KnowledgeDocumentImage::getPageNo)
                .findFirst()
                .orElse(null);
    }

    private List<KnowledgeDocumentChunk> contextChunks(
            Long documentId,
            KnowledgeDocumentChunk target,
            int before,
            int after
    ) {
        Integer chunkIndex = target.getChunkIndex();
        if (chunkIndex == null) {
            return List.of(target);
        }
        return chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId)
                .ge(KnowledgeDocumentChunk::getChunkIndex, Math.max(0, chunkIndex - before))
                .le(KnowledgeDocumentChunk::getChunkIndex, chunkIndex + after)
                .orderByAsc(KnowledgeDocumentChunk::getChunkIndex)
                .orderByAsc(KnowledgeDocumentChunk::getId))
                .stream()
                .filter(chunk -> !"IMAGE_DESCRIPTION".equalsIgnoreCase(chunk.getSourceType()))
                .toList();
    }

    private List<KnowledgeDocumentImage> relatedImages(KnowledgeDocumentChunk chunk) {
        if (chunk == null || chunk.getId() == null) {
            return List.of();
        }
        return imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDeleted, 0)
                .eq(KnowledgeDocumentImage::getDocumentId, chunk.getDocumentId())
                .and(wrapper -> wrapper.eq(KnowledgeDocumentImage::getChunkId, chunk.getId())
                        .or()
                        .like(KnowledgeDocumentImage::getRelatedChunkIdsJson, String.valueOf(chunk.getId())))
                .orderByAsc(KnowledgeDocumentImage::getPageNo)
                .orderByAsc(KnowledgeDocumentImage::getImageIndex)
                .orderByAsc(KnowledgeDocumentImage::getId));
    }

    private KnowledgeChunkContextResponse.ChunkContextItem toChunkContextItem(
            KnowledgeDocument document,
            KnowledgeDocumentChunk chunk
    ) {
        RagSourceLocation sourceLocation = sourceLocationFactory.fromChunk(document, chunk);
        String text = "IMAGE_DESCRIPTION".equalsIgnoreCase(chunk.getSourceType()) ? null : chunk.getChunkText();
        return new KnowledgeChunkContextResponse.ChunkContextItem(
                chunk.getId(),
                chunk.getChunkIndex(),
                chunk.getSourceType(),
                chunk.getPageNumber(),
                chunk.getSectionTitle(),
                text,
                chunk.getTextStartOffset(),
                chunk.getTextEndOffset(),
                chunk.getPageTextStartOffset(),
                chunk.getPageTextEndOffset(),
                bbox(chunk),
                sourceLocation == null ? documentSourceUrl(document.getId()) : sourceLocation.sourceUrl(),
                sourceLocation == null ? viewerUrl(document.getId(), chunk.getPageNumber(), chunk.getId(), null, chunk.getAnchor()) : sourceLocation.viewerUrl(),
                chunk.getAnchor()
        );
    }

    private KnowledgePageOcrResponse.PageTextBlock toPageTextBlock(KnowledgeDocument document, KnowledgeDocumentChunk chunk) {
        RagSourceLocation sourceLocation = sourceLocationFactory.fromChunk(document, chunk);
        return new KnowledgePageOcrResponse.PageTextBlock(
                chunk.getId(),
                chunk.getChunkIndex(),
                chunk.getSourceType(),
                chunk.getChunkText(),
                chunk.getSectionTitle(),
                chunk.getPageTextStartOffset(),
                chunk.getPageTextEndOffset(),
                bbox(chunk),
                chunk.getAnchor(),
                sourceLocation == null ? viewerUrl(document.getId(), chunk.getPageNumber(), chunk.getId(), null, chunk.getAnchor()) : sourceLocation.viewerUrl(),
                chunk.getOcrProvider(),
                chunk.getOcrConfidence()
        );
    }

    private KnowledgeDocumentImageResponse toImageResponse(KnowledgeDocumentImage image) {
        return new KnowledgeDocumentImageResponse(
                image.getId(),
                image.getDocumentId(),
                image.getChunkId(),
                image.getImageKey(),
                image.getImageUrl(),
                image.getFileName(),
                image.getPageNo(),
                image.getImageIndex(),
                image.getChapterTitle(),
                image.getSectionTitle(),
                image.getImageType(),
                null,
                null,
                null,
                null,
                image.getMetadataJson(),
                image.getVectorId(),
                image.getVectorStatus(),
                image.getParseStatus(),
                image.getErrorMessage(),
                image.getCreatedAt(),
                image.getUpdatedAt()
        );
    }

    private List<KnowledgeDocumentOutlineResponse.OutlineItem> buildOutlineItems(
            KnowledgeDocument document,
            List<KnowledgeDocumentChunk> chunks
    ) {
        List<KnowledgeDocumentOutlineResponse.OutlineItem> items = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (KnowledgeDocumentChunk chunk : chunks) {
            if (items.size() >= MAX_OUTLINE_ITEMS) {
                break;
            }
            String type;
            String title;
            if (hasText(chunk.getSectionTitle())) {
                type = "SECTION";
                title = chunk.getSectionTitle();
            } else if (chunk.getPageNumber() != null) {
                type = "PAGE";
                title = "第 " + chunk.getPageNumber() + " 页";
            } else if (hasText(chunk.getAnchor()) && chunk.getAnchor().startsWith("paragraph-")) {
                type = "PARAGRAPH";
                title = "段落 " + paragraphIndex(chunk.getAnchor(), chunk.getChunkIndex());
            } else {
                continue;
            }
            String key = type + ":" + title + ":" + nullToString(chunk.getPageNumber());
            if (!seen.add(key)) {
                continue;
            }
            items.add(new KnowledgeDocumentOutlineResponse.OutlineItem(
                    type,
                    title,
                    chunk.getPageNumber(),
                    chunk.getId(),
                    chunk.getChunkIndex(),
                    chunk.getAnchor(),
                    viewerUrl(document.getId(), chunk.getPageNumber(), chunk.getId(), null, chunk.getAnchor())
            ));
        }
        return items;
    }

    private Map<String, Boolean> capabilities(KnowledgeDocument document) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        String fileType = document.getFileType() == null ? "" : document.getFileType().toUpperCase(Locale.ROOT);
        result.put("rawFile", hasText(document.getFileUrl()));
        result.put("pdfPreview", "PDF".equals(fileType));
        result.put("textPreview", List.of("TXT", "PDF", "WORD", "SPREADSHEET", "PRESENTATION", "IMAGE").contains(fileType));
        result.put("imagePreview", "IMAGE".equals(fileType));
        result.put("bboxHighlight", hasBbox(document.getId()));
        return result;
    }

    private boolean hasBbox(Long documentId) {
        return chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                        .eq(KnowledgeDocumentChunk::getDocumentId, documentId)
                        .isNotNull(KnowledgeDocumentChunk::getBboxJson)
                        .last("LIMIT 1"))
                .stream()
                .anyMatch(chunk -> chunk.getBboxJson() != null && !chunk.getBboxJson().isBlank());
    }

    private Object bbox(KnowledgeDocumentChunk chunk) {
        Object direct = parseJsonOrText(chunk.getBboxJson());
        if (direct != null) {
            return direct;
        }
        Object metadataBbox = metadataValue(chunk.getMetadataJson(), "bbox");
        if (metadataBbox != null) {
            return metadataBbox;
        }
        return metadataValue(chunk.getMetadataJson(), "bboxJson");
    }

    private Object metadataValue(String metadataJson, String key) {
        Map<String, Object> metadata = parseMap(metadataJson);
        Object value = metadata.get(key);
        if (value instanceof String text) {
            Object parsed = parseJsonOrText(text);
            return parsed == null ? text : parsed;
        }
        return value;
    }

    private Map<String, Object> parseMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception exception) {
            return Map.of();
        }
    }

    private Object parseJsonOrText(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception exception) {
            return json;
        }
    }

    private Path resolveStoredPath(String fileUrl) {
        if (fileUrl == null || fileUrl.isBlank()) {
            throw BusinessException.badRequest("知识库原文件地址为空");
        }
        String normalized = fileUrl.strip();
        if (isRemoteUrl(normalized)) {
            throw BusinessException.badRequest("远程文件暂不支持后端流式预览");
        }
        String publicPrefix = storageProperties.publicPrefix() == null ? "" : storageProperties.publicPrefix().strip();
        if (!publicPrefix.isBlank() && normalized.startsWith(publicPrefix)) {
            normalized = normalized.substring(publicPrefix.length());
        }
        normalized = normalized.replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
        Path path = uploadDir.resolve(normalized).normalize();
        if (!path.startsWith(uploadDir)) {
            throw BusinessException.badRequest("非法文件路径");
        }
        return path;
    }

    private String contentType(KnowledgeDocument document) {
        String fileType = document.getFileType() == null ? "" : document.getFileType().toUpperCase(Locale.ROOT);
        String fileName = document.getFileName() == null ? "" : document.getFileName().toLowerCase(Locale.ROOT);
        if ("PDF".equals(fileType) || fileName.endsWith(".pdf")) {
            return "application/pdf";
        }
        if ("WORD".equals(fileType) && fileName.endsWith(".docx")) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        if ("WORD".equals(fileType) || fileName.endsWith(".doc")) {
            return "application/msword";
        }
        if ("SPREADSHEET".equals(fileType) && fileName.endsWith(".xlsx")) {
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        if ("SPREADSHEET".equals(fileType) || fileName.endsWith(".xls")) {
            return "application/vnd.ms-excel";
        }
        if ("PRESENTATION".equals(fileType) && fileName.endsWith(".pptx")) {
            return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
        }
        if ("PRESENTATION".equals(fileType) || fileName.endsWith(".ppt")) {
            return "application/vnd.ms-powerpoint";
        }
        if ("TXT".equals(fileType) || fileName.endsWith(".txt") || fileName.endsWith(".md") || fileName.endsWith(".csv")) {
            return "text/plain; charset=UTF-8";
        }
        if ("IMAGE".equals(fileType)) {
            return imageContentType(fileName);
        }
        return "application/octet-stream";
    }

    private String imageContentType(String fileName) {
        if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (fileName.endsWith(".webp")) {
            return "image/webp";
        }
        if (fileName.endsWith(".bmp")) {
            return "image/bmp";
        }
        return "image/png";
    }

    private int normalizeContextWindow(Integer value) {
        if (value == null) {
            return DEFAULT_CONTEXT_WINDOW;
        }
        if (value < 0) {
            return 0;
        }
        return Math.min(value, MAX_CONTEXT_WINDOW);
    }

    private boolean isRemoteUrl(String value) {
        String lower = value == null ? "" : value.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    private String documentSourceUrl(Long documentId) {
        return "/api/knowledge/documents/" + documentId + "/file";
    }

    private String viewerUrl(Long documentId, Integer pageNumber, Long chunkId, Long imageId, String anchor) {
        StringBuilder builder = new StringBuilder("/knowledge/viewer?documentId=").append(documentId);
        if (pageNumber != null) {
            builder.append("&page=").append(pageNumber);
        }
        if (chunkId != null) {
            builder.append("&chunkId=").append(chunkId);
        }
        if (imageId != null) {
            builder.append("&imageId=").append(imageId);
        }
        if (anchor != null && !anchor.isBlank()) {
            builder.append("&anchor=").append(encode(anchor));
        }
        return builder.toString();
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String paragraphIndex(String anchor, Integer fallback) {
        if (anchor == null) {
            return fallback == null ? "" : String.valueOf(fallback);
        }
        int prefixLength = "paragraph-".length();
        int end = anchor.indexOf(':', prefixLength);
        String value = end < 0 ? anchor.substring(prefixLength) : anchor.substring(prefixLength, end);
        return value.isBlank() ? nullToString(fallback) : value;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String nullToString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    public record DocumentFilePayload(
            String fileName,
            String contentType,
            Resource resource
    ) {
    }
}
