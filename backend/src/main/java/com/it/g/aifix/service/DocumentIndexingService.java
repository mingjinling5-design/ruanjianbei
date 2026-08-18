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
import com.it.g.aifix.service.document.ExtractedDocumentText;
import com.it.g.aifix.service.document.ParsedDocumentSegment;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DocumentIndexingService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIndexingService.class);
    /** 分块大小需适配 bge-m3 等 embedding 服务的单条 token 上限（512），中文约 0.71 token/字。 */
    private static final int CHUNK_SIZE = 620;
    private static final int CHUNK_OVERLAP = 100;
    /**
     * PDF 页面内的章节标题。页面级抽取容易把“检查/安装/测量”多个小节合并成一个大证据，
     * 让模型只能反复引用同一个编号；优先按小节边界切分，未识别到标题时仍使用原来的滑窗。
     */
    private static final Pattern PDF_SECTION_HEADING_PATTERN = Pattern.compile(
            "(?m)^[ \\t]*(?:(?:\\d+\\.){1,3}\\d+|[一二三四五六七八九十百千]+[、.])[ \\t]+[^\\r\\n]{2,100}$"
    );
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
    private KnowledgeGraphService knowledgeGraphService;
    private DocumentIndexingAsyncService documentIndexingAsyncService;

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

    @Autowired(required = false)
    void setKnowledgeGraphService(KnowledgeGraphService knowledgeGraphService) {
        this.knowledgeGraphService = knowledgeGraphService;
    }

    @Autowired(required = false)
    void setDocumentIndexingAsyncService(DocumentIndexingAsyncService documentIndexingAsyncService) {
        this.documentIndexingAsyncService = documentIndexingAsyncService;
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

        List<ChunkDraft> chunks = splitText(extractStructuredText(document), document);
        for (int index = 0; index < chunks.size(); index++) {
            ChunkDraft draft = chunks.get(index);
            KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
            chunk.setDocumentId(documentId);
            chunk.setChunkIndex(index);
            chunk.setChunkText(draft.text());
            chunk.setTokenCount(roughTokenCount(draft.text()));
            chunk.setVectorStatus(VectorStatus.NOT_INDEXED);
            chunk.setSourceType(draft.sourceType());
            chunk.setPageNumber(draft.pageNumber());
            chunk.setSectionTitle(draft.sectionTitle());
            chunk.setTextStartOffset(draft.textStartOffset());
            chunk.setTextEndOffset(draft.textEndOffset());
            chunk.setPageTextStartOffset(draft.pageTextStartOffset());
            chunk.setPageTextEndOffset(draft.pageTextEndOffset());
            chunk.setBboxJson(draft.bboxJson());
            chunk.setSourceUrl(document.getFileUrl());
            chunk.setAnchor(draft.anchor());
            chunk.setSourceLocation(draft.sourceLocation());
            chunk.setParserName(draft.parserName());
            chunk.setOcrProvider(draft.ocrProvider());
            chunk.setOcrConfidence(draft.ocrConfidence());
            chunk.setMetadataJson(draft.metadataJson());
            chunkMapper.insert(chunk);
        }

        document.setParseStatus("PARSED");
        document.setChunkCount(chunks.size());
        documentMapper.updateById(document);
        scheduleKnowledgeGraphRebuild(documentId);
    }

    private void scheduleKnowledgeGraphRebuild(Long documentId) {
        if (knowledgeGraphService == null) {
            return;
        }
        if (documentIndexingAsyncService != null) {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        documentIndexingAsyncService.rebuildKnowledgeGraph(documentId);
                    }
                });
            } else {
                documentIndexingAsyncService.rebuildKnowledgeGraph(documentId);
            }
            return;
        }
        try {
            Map<String, Object> graph = knowledgeGraphService.rebuildDocument(documentId);
            log.info("Rebuilt knowledge graph for document {}: {} entities, {} relations",
                    documentId, graph.get("entityCount"), graph.get("relationCount"));
        } catch (Exception exception) {
            log.warn("Knowledge graph rebuild failed for document {}: {}", documentId, exception.getMessage());
        }
    }

    @Transactional
    public List<Long> extractImages(Long documentId) throws Exception {
        KnowledgeDocument document = approvedDocument(documentId);
        imageVectorIndexService.deleteByDocumentId(documentId);
        return extractImageAssets(document).stream()
                .map(KnowledgeDocumentImage::getId)
                .toList();
    }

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

    /**
     * 单图索引进度每个子步骤（描述向量/视觉向量）独立提交：描述向量失败抛出异常
     * 不应回滚已写入的视觉向量状态（视觉向量与描述向量相互独立，生命周期由任务编排保证）。
     */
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

    @Transactional
    public void deleteDocumentIndexes(Long documentId) {
        vectorStoreService.deleteByDocumentId(documentId);
        imageVectorIndexService.deleteByDocumentId(documentId);
        if (knowledgeGraphService != null) {
            knowledgeGraphService.deleteByDocumentId(documentId);
        }
        imageMapper.delete(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDocumentId, documentId));
        chunkMapper.delete(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId));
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

    private ExtractedDocumentText extractStructuredText(KnowledgeDocument document) throws Exception {
        Path path = resolveStoredPath(document.getFileUrl());
        if (!Files.exists(path)) {
            throw new BusinessException("Document source file does not exist for text extraction: " + path);
        }
        DocumentTextExtractor extractor = textExtractors.stream()
                .filter(candidate -> candidate.supports(document, path))
                .findFirst()
                .orElse(null);
        if (extractor != null) {
            return extractor.extractDocumentText(document, path);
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

    private List<ChunkDraft> splitText(ExtractedDocumentText extractedText, KnowledgeDocument document) {
        ParsedDocumentText parsedText = parseSegments(extractedText);
        String normalized = parsedText.text();
        if (normalized.isBlank()) {
            throw new BusinessException("Document content is empty and cannot be chunked");
        }
        List<ChunkDraft> chunks = new ArrayList<>();
        if (isPdfDocument(document)) {
            splitByPage(chunks, parsedText, document);
        } else if (isWordDocument(document)) {
            splitByParagraph(chunks, parsedText, document);
        } else {
            addSlidingChunks(chunks, parsedText, document, 0, normalized.length());
        }
        return chunks;
    }

    private void splitByPage(List<ChunkDraft> chunks, ParsedDocumentText parsedText, KnowledgeDocument document) {
        List<ParsedTextSegment> segments = parsedText.segments();
        if (segments.isEmpty()) {
            addSlidingChunks(chunks, parsedText, document, 0, parsedText.text().length());
            return;
        }
        int index = 0;
        while (index < segments.size()) {
            ParsedTextSegment first = segments.get(index);
            Integer pageNumber = first.segment().pageNumber();
            long start = first.startOffset();
            long end = first.endOffset();
            index++;
            while (index < segments.size() && samePage(pageNumber, segments.get(index).segment().pageNumber())) {
                end = segments.get(index).endOffset();
                index++;
            }
            addPageChunks(chunks, parsedText, document, start, end);
        }
    }

    /**
     * 页面内优先按章节/小节切分。这样同一页的“检查火花塞”和“安装火花塞”会成为不同的可引用证据，
     * 同时保留原始页码和文本偏移，页面预览定位契约不变。
     */
    private void addPageChunks(
            List<ChunkDraft> chunks,
            ParsedDocumentText parsedText,
            KnowledgeDocument document,
            long rangeStart,
            long rangeEnd
    ) {
        List<SectionBoundary> boundaries = sectionBoundaries(parsedText.text(), rangeStart, rangeEnd);
        if (boundaries.isEmpty()) {
            addSlidingChunks(chunks, parsedText, document, rangeStart, rangeEnd);
            return;
        }
        for (int index = 0; index < boundaries.size(); index++) {
            SectionBoundary boundary = boundaries.get(index);
            long sectionStart = index == 0 ? rangeStart : boundary.start();
            long sectionEnd = index + 1 < boundaries.size() ? boundaries.get(index + 1).start() : rangeEnd;
            if (sectionStart < sectionEnd) {
                addSlidingChunks(chunks, parsedText, document, sectionStart, sectionEnd, boundary.title());
            }
        }
    }

    private List<SectionBoundary> sectionBoundaries(String text, long rangeStart, long rangeEnd) {
        if (text == null || text.isBlank() || rangeStart >= rangeEnd) {
            return List.of();
        }
        int start = (int) Math.max(0L, rangeStart);
        int end = (int) Math.min((long) text.length(), rangeEnd);
        if (start >= end) {
            return List.of();
        }
        Matcher matcher = PDF_SECTION_HEADING_PATTERN.matcher(text.substring(start, end));
        List<SectionBoundary> boundaries = new ArrayList<>();
        while (matcher.find()) {
            String title = matcher.group().strip();
            if (!title.isBlank()) {
                boundaries.add(new SectionBoundary(start + matcher.start(), title));
            }
        }
        return boundaries;
    }

    private void splitByParagraph(List<ChunkDraft> chunks, ParsedDocumentText parsedText, KnowledgeDocument document) {
        List<ParsedTextSegment> segments = parsedText.segments();
        if (segments.isEmpty()) {
            addSlidingChunks(chunks, parsedText, document, 0, parsedText.text().length());
            return;
        }

        int startIndex = 0;
        while (startIndex < segments.size()) {
            ParsedTextSegment first = segments.get(startIndex);
            if (first.endOffset() - first.startOffset() > CHUNK_SIZE) {
                addSlidingChunks(chunks, parsedText, document, first.startOffset(), first.endOffset());
                startIndex++;
                continue;
            }

            long scopeStart = first.startOffset();
            long scopeEnd = first.endOffset();
            int endIndex = startIndex;
            while (endIndex + 1 < segments.size()
                    && segments.get(endIndex + 1).endOffset() - scopeStart <= CHUNK_SIZE) {
                endIndex++;
                scopeEnd = segments.get(endIndex).endOffset();
            }

            addSlidingChunks(chunks, parsedText, document, scopeStart, scopeEnd);
            if (endIndex >= segments.size() - 1) {
                break;
            }

            long overlapStart = Math.max(scopeStart, scopeEnd - CHUNK_OVERLAP);
            int nextStartIndex = endIndex + 1;
            for (int index = endIndex; index >= startIndex; index--) {
                if (segments.get(index).endOffset() > overlapStart) {
                    nextStartIndex = index;
                }
            }
            if (nextStartIndex <= startIndex) {
                nextStartIndex = endIndex + 1;
            }
            startIndex = nextStartIndex;
        }
    }

    private void addSlidingChunks(
            List<ChunkDraft> chunks,
            ParsedDocumentText parsedText,
            KnowledgeDocument document,
            long rangeStart,
            long rangeEnd
    ) {
        addSlidingChunks(chunks, parsedText, document, rangeStart, rangeEnd, null);
    }

    private void addSlidingChunks(
            List<ChunkDraft> chunks,
            ParsedDocumentText parsedText,
            KnowledgeDocument document,
            long rangeStart,
            long rangeEnd,
            String sectionTitleOverride
    ) {
        int normalizedStart = (int) Math.max(0L, rangeStart);
        int normalizedEnd = (int) Math.min(parsedText.text().length(), rangeEnd);
        if (normalizedStart >= normalizedEnd) {
            // 纯图片页（水印过滤后为空文本）：保留页码 chunk 锚点，文本留空，内容由该页图片证据承担。
            boolean hasPageAnchor = parsedText.segments().stream()
                    .anyMatch(segment -> segment.startOffset() == normalizedStart
                            && segment.endOffset() == normalizedEnd);
            if (hasPageAnchor) {
                chunks.add(toChunkDraft("", normalizedStart, normalizedEnd, parsedText, document, sectionTitleOverride));
            }
            return;
        }
        int start = normalizedStart;
        while (start < normalizedEnd) {
            int end = Math.min(normalizedEnd, start + CHUNK_SIZE);
            chunks.add(toChunkDraft(
                    parsedText.text().substring(start, end), start, end, parsedText, document, sectionTitleOverride));
            if (end >= normalizedEnd) {
                break;
            }
            int nextStart = Math.max(normalizedStart, end - CHUNK_OVERLAP);
            start = nextStart <= start ? end : nextStart;
        }
    }

    private ParsedDocumentText parseSegments(ExtractedDocumentText extractedText) {
        List<ParsedDocumentSegment> segments = extractedText == null ? List.of() : extractedText.segments();
        // 识别多页文档中重复出现的页眉/页脚/水印行（如论坛域名、运行标题），解析时统一剔除，
        // 避免其污染向量与关键词检索；纯图片页（扫描电路图等）仍保留页码 chunk，内容由图片证据承担。
        Set<String> chromeLines = detectChromeLines(segments);
        StringBuilder fullText = new StringBuilder();
        List<ParsedTextSegment> parsedSegments = new ArrayList<>();
        for (ParsedDocumentSegment segment : segments) {
            String text = segment.text() == null ? "" : segment.text().replace("\u0000", "");
            String cleaned = stripChromeLines(text, chromeLines);
            boolean keepBlankPage = cleaned.isBlank() && segment.pageNumber() != null;
            if (cleaned.isBlank() && !keepBlankPage) {
                continue;
            }
            if (!fullText.isEmpty()) {
                fullText.append("\n\n");
            }
            long start = fullText.length();
            fullText.append(cleaned);
            long end = fullText.length();
            parsedSegments.add(new ParsedTextSegment(segment, start, end));
        }
        return new ParsedDocumentText(fullText.toString(), parsedSegments);
    }

    /**
     * 页眉/页脚/水印行检测：同一行（忽略空白）在多页中重复出现达到阈值即视为 chrome。
     * 仅对带页码的多页文档生效；行过短/过长、以及中文章节标题不参与统计。
     */
    private Set<String> detectChromeLines(List<ParsedDocumentSegment> segments) {
        int pageCount = 0;
        Map<String, Integer> lineCounts = new java.util.HashMap<>();
        for (ParsedDocumentSegment segment : segments) {
            if (segment == null || segment.text() == null) {
                continue;
            }
            if (segment.pageNumber() != null) {
                pageCount++;
            }
            for (String rawLine : segment.text().split("\\R+")) {
                String key = normalizeChromeKey(rawLine);
                if (key.length() >= 2 && key.length() <= 60 && !looksLikeChapterHeading(key)) {
                    lineCounts.merge(key, 1, Integer::sum);
                }
            }
        }
        if (pageCount < 3) {
            return Set.of();
        }
        int threshold = Math.max(3, (int) Math.ceil(pageCount * 0.3));
        Set<String> chromeLines = new java.util.HashSet<>();
        for (Map.Entry<String, Integer> entry : lineCounts.entrySet()) {
            if (entry.getValue() >= threshold) {
                chromeLines.add(entry.getKey());
            }
        }
        return chromeLines;
    }

    private String stripChromeLines(String text, Set<String> chromeLines) {
        if (chromeLines.isEmpty() || text == null || text.isBlank()) {
            return text == null ? "" : text;
        }
        List<String> kept = new ArrayList<>();
        for (String rawLine : text.split("\\R+")) {
            if (!chromeLines.contains(normalizeChromeKey(rawLine))) {
                kept.add(rawLine);
            }
        }
        return String.join("\n", kept).replaceAll("\n{3,}", "\n\n").strip();
    }

    private String normalizeChromeKey(String line) {
        return line == null ? "" : line.replace("\u0000", "").replaceAll("\\s+", "").strip();
    }

    private boolean looksLikeChapterHeading(String key) {
        return key.matches("^\\d+[.、)）].*")
                || key.matches("^第[一二三四五六七八九十百千0-9]+[章节篇].*")
                || key.matches("^[一二三四五六七八九十]+[、.].*");
    }

    private ChunkDraft toChunkDraft(
            String chunkText,
            int start,
            int end,
            ParsedDocumentText parsedText,
            KnowledgeDocument document
    ) {
        return toChunkDraft(chunkText, start, end, parsedText, document, null);
    }

    private ChunkDraft toChunkDraft(
            String chunkText,
            int start,
            int end,
            ParsedDocumentText parsedText,
            KnowledgeDocument document,
            String sectionTitleOverride
    ) {
        ParsedTextSegment segment = findPrimarySegment(parsedText.segments(), start, end);
        List<ParsedTextSegment> overlappingSegments = overlappingSegments(parsedText.segments(), start, end);
        if (segment == null && !overlappingSegments.isEmpty()) {
            segment = overlappingSegments.get(0);
        }
        Long pageStart = null;
        Long pageEnd = null;
        Integer pageNumber = null;
        String sourceType = "DOCUMENT_TEXT";
        String parserName = null;
        String sectionTitle = sectionTitleOverride;
        String ocrProvider = null;
        String bboxJson = null;
        java.math.BigDecimal ocrConfidence = null;
        Map<String, Object> segmentMetadata = Map.of();

        if (segment != null) {
            ParsedDocumentSegment source = segment.segment();
            pageNumber = commonPageNumber(overlappingSegments, source.pageNumber());
            sourceType = firstNonBlank(source.sourceType(), sourceType);
            parserName = source.parserName();
            sectionTitle = firstNonBlank(sectionTitle, source.sectionTitle());
            ocrProvider = source.ocrProvider();
            ocrConfidence = source.ocrConfidence();
            bboxJson = source.bboxJson();
            pageStart = minPageOffset(overlappingSegments, start, end);
            pageEnd = maxPageOffset(overlappingSegments, start, end);
            segmentMetadata = source.metadata();
        }

        String anchor = buildAnchor(segment, pageNumber, pageStart, pageEnd, start, end);
        String sourceLocation = buildSourceLocation(document.getFileUrl(), anchor);
        return new ChunkDraft(
                chunkText,
                sourceType,
                pageNumber,
                sectionTitle,
                (long) start,
                (long) end,
                pageStart,
                pageEnd,
                bboxJson,
                anchor,
                sourceLocation,
                parserName,
                ocrProvider,
                ocrConfidence,
                metadataJson(document, start, end, segment, overlappingSegments, segmentMetadata, sourceLocation, sectionTitle)
        );
    }

    private ParsedTextSegment findPrimarySegment(List<ParsedTextSegment> segments, int start, int end) {
        for (ParsedTextSegment segment : segments) {
            if (start >= segment.startOffset() && start < segment.endOffset()) {
                return segment;
            }
        }
        // 零长区间（水印过滤后的纯图片页）：精确命中同位置的空页 segment，保留页码归属。
        for (ParsedTextSegment segment : segments) {
            if (start == segment.startOffset() && end == segment.endOffset()) {
                return segment;
            }
        }
        for (ParsedTextSegment segment : segments) {
            if (end > segment.startOffset() && start < segment.endOffset()) {
                return segment;
            }
        }
        return null;
    }

    private List<ParsedTextSegment> overlappingSegments(List<ParsedTextSegment> segments, int start, int end) {
        return segments.stream()
                .filter(segment -> end > segment.startOffset() && start < segment.endOffset())
                .toList();
    }

    private String metadataJson(
            KnowledgeDocument document,
            int start,
            int end,
            ParsedTextSegment segment,
            List<ParsedTextSegment> overlappingSegments,
            Map<String, Object> segmentMetadata,
            String sourceLocation,
            String sectionTitle
    ) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "document_text");
        metadata.put("documentId", document.getId());
        metadata.put("sourceFileName", nullToEmpty(document.getFileName()));
        metadata.put("chunkStrategy", "fixed-window");
        metadata.put("chunkSize", CHUNK_SIZE);
        metadata.put("chunkOverlap", CHUNK_OVERLAP);
        metadata.put("textRange", Map.of("start", start, "end", end));
        metadata.put("sourceLocation", sourceLocation);
        metadata.put("chunkUnit", chunkUnit(document));
        if (sectionTitle != null && !sectionTitle.isBlank()) {
            metadata.put("sectionTitle", sectionTitle);
        }
        if (segment != null && segment.segment().pageNumber() != null) {
            metadata.put("pageNumber", segment.segment().pageNumber());
            metadata.put("pageRange", Map.of(
                    "start", Math.max(0L, (long) start - segment.startOffset()),
                    "end", Math.max(0L, Math.min((long) end, segment.endOffset()) - segment.startOffset())
            ));
        }
        if (segment != null && segment.segment().paragraphIndex() != null) {
            metadata.put("paragraphIndex", segment.segment().paragraphIndex());
        }
        if (segment != null && segment.segment().anchor() != null) {
            metadata.put("segmentAnchor", segment.segment().anchor());
        }
        if (segment != null && segment.segment().ocrProvider() != null) {
            Map<String, Object> ocr = new LinkedHashMap<>();
            ocr.put("provider", segment.segment().ocrProvider());
            if (segment.segment().ocrConfidence() != null) {
                ocr.put("confidence", segment.segment().ocrConfidence());
            }
            metadata.put("ocr", ocr);
        }
        if (segment != null && segment.segment().bboxJson() != null) {
            metadata.put("bboxJson", segment.segment().bboxJson());
        }
        if (segmentMetadata != null && !segmentMetadata.isEmpty()) {
            metadata.put("parserMetadata", segmentMetadata);
        }
        List<Map<String, Object>> segmentRanges = segmentRanges(overlappingSegments, start, end);
        if (!segmentRanges.isEmpty()) {
            metadata.put("segmentRanges", segmentRanges);
        }
        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (Exception exception) {
            return "{}";
        }
    }

    private List<Map<String, Object>> segmentRanges(List<ParsedTextSegment> overlappingSegments, int start, int end) {
        if (overlappingSegments == null || overlappingSegments.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> ranges = new ArrayList<>();
        for (ParsedTextSegment parsedSegment : overlappingSegments) {
            ParsedDocumentSegment source = parsedSegment.segment();
            Map<String, Object> range = new LinkedHashMap<>();
            putIfNotNull(range, "sourceType", source.sourceType());
            putIfNotNull(range, "pageNumber", source.pageNumber());
            putIfNotNull(range, "paragraphIndex", source.paragraphIndex());
            putIfNotNull(range, "sectionTitle", source.sectionTitle());
            putIfNotNull(range, "anchor", source.anchor());
            putIfNotNull(range, "parserName", source.parserName());
            putIfNotNull(range, "ocrProvider", source.ocrProvider());
            putIfNotNull(range, "ocrConfidence", source.ocrConfidence());
            putIfNotNull(range, "bboxJson", source.bboxJson());
            long overlapStart = Math.max(start, parsedSegment.startOffset());
            long overlapEnd = Math.min(end, parsedSegment.endOffset());
            range.put("textRange", Map.of("start", overlapStart, "end", overlapEnd));
            Long pageStart = pageOffset(parsedSegment, overlapStart);
            Long pageEnd = pageOffset(parsedSegment, overlapEnd);
            if (pageStart != null && pageEnd != null) {
                range.put("pageRange", Map.of("start", pageStart, "end", pageEnd));
            }
            ranges.add(range);
        }
        return ranges;
    }

    private int roughTokenCount(String text) {
        return Math.max(1, text.length() / 2);
    }

    private String nullToEmpty(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private long nullToZero(Long value) {
        return value == null ? 0L : value;
    }

    private String firstNonBlank(String first, String fallback) {
        return first == null || first.isBlank() ? fallback : first;
    }

    private String buildAnchor(ParsedTextSegment segment, Integer pageNumber, Long pageStart, Long pageEnd, int start, int end) {
        if (pageNumber != null) {
            return "page-" + pageNumber + ":text-" + nullToZero(pageStart) + "-" + nullToZero(pageEnd);
        }
        if (segment != null && segment.segment().paragraphIndex() != null) {
            return "paragraph-" + segment.segment().paragraphIndex() + ":text-" + start + "-" + end;
        }
        return "text-" + start + "-" + end;
    }

    private String buildSourceLocation(String sourceUrl, String anchor) {
        if (sourceUrl == null || sourceUrl.isBlank()) {
            return anchor;
        }
        if (anchor == null || anchor.isBlank()) {
            return sourceUrl;
        }
        return sourceUrl + "#" + anchor;
    }

    private boolean isPdfDocument(KnowledgeDocument document) {
        return document != null && "PDF".equalsIgnoreCase(document.getFileType());
    }

    private boolean isWordDocument(KnowledgeDocument document) {
        return document != null && "WORD".equalsIgnoreCase(document.getFileType());
    }

    private boolean samePage(Integer left, Integer right) {
        return left == null ? right == null : left.equals(right);
    }

    private Integer commonPageNumber(List<ParsedTextSegment> segments, Integer fallback) {
        Integer pageNumber = fallback;
        if (segments == null || segments.isEmpty()) {
            return pageNumber;
        }
        for (ParsedTextSegment segment : segments) {
            Integer current = segment.segment().pageNumber();
            if (current == null) {
                continue;
            }
            if (pageNumber == null) {
                pageNumber = current;
            } else if (!pageNumber.equals(current)) {
                return fallback;
            }
        }
        return pageNumber;
    }

    private Long minPageOffset(List<ParsedTextSegment> segments, int start, int end) {
        Long min = null;
        for (ParsedTextSegment segment : segments) {
            long overlapStart = Math.max(start, segment.startOffset());
            if (overlapStart >= Math.min(end, segment.endOffset())) {
                continue;
            }
            Long offset = pageOffset(segment, overlapStart);
            if (offset != null && (min == null || offset < min)) {
                min = offset;
            }
        }
        return min;
    }

    private Long maxPageOffset(List<ParsedTextSegment> segments, int start, int end) {
        Long max = null;
        for (ParsedTextSegment segment : segments) {
            long overlapStart = Math.max(start, segment.startOffset());
            long overlapEnd = Math.min(end, segment.endOffset());
            if (overlapStart >= overlapEnd) {
                continue;
            }
            Long offset = pageOffset(segment, overlapEnd);
            if (offset != null && (max == null || offset > max)) {
                max = offset;
            }
        }
        return max;
    }

    private Long pageOffset(ParsedTextSegment segment, long globalOffset) {
        if (segment == null || segment.segment().pageTextStartOffset() == null) {
            return null;
        }
        long pageBase = segment.segment().pageTextStartOffset();
        return pageBase + Math.max(0L, globalOffset - segment.startOffset());
    }

    private String chunkUnit(KnowledgeDocument document) {
        if (isPdfDocument(document)) {
            return "page";
        }
        if (isWordDocument(document)) {
            return "paragraph";
        }
        return "document";
    }

    private void putIfNotNull(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private record ParsedDocumentText(String text, List<ParsedTextSegment> segments) {
    }

    private record ParsedTextSegment(ParsedDocumentSegment segment, long startOffset, long endOffset) {
    }

    private record SectionBoundary(int start, String title) {
    }

    private record ChunkDraft(
            String text,
            String sourceType,
            Integer pageNumber,
            String sectionTitle,
            Long textStartOffset,
            Long textEndOffset,
            Long pageTextStartOffset,
            Long pageTextEndOffset,
            String bboxJson,
            String anchor,
            String sourceLocation,
            String parserName,
            String ocrProvider,
            java.math.BigDecimal ocrConfidence,
            String metadataJson
    ) {
    }
}
