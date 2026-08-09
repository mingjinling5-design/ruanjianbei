package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionTemplate;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.dto.response.KnowledgeDocumentImageResponse;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.ai.ocr.NoopOcrService;
import com.it.g.aifix.service.ai.ocr.OcrResult;
import com.it.g.aifix.service.ai.ocr.OcrService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.core.io.UrlResource;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

@Service
public class KnowledgeDocumentImageService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeDocumentImageService.class);

    private static final String PARSE_STATUS_UPLOADED = "UPLOADED";
    private static final String PARSE_STATUS_DESCRIBING = "DESCRIBING";
    private static final String PARSE_STATUS_PARSED = "PARSED";
    private static final String PARSE_STATUS_DESCRIPTION_FAILED = "DESCRIPTION_FAILED";
    private static final int ERROR_MESSAGE_MAX_LENGTH = 1000;
    private static final int TEXT_COLUMN_SAFE_BYTES = 60_000;
    /** OCR 结果作为数据表转录依据注入视觉提示词时截断的最大长度。 */
    private static final int OCR_CONTEXT_MAX_CHARS = 6000;
    private static final String IMAGE_OCR_PROMPT = """
            提取图片中的全部文字与表格内容，逐行逐单元格完整输出，不要省略、不要概括、不要添加解释。
            """;
    private static final String IMAGE_DESCRIPTION_PROMPT = """
            Generate a detailed, structured, searchable maintenance-manual image description in Chinese.
            Include image type, visible parts, labels, arrows, marks, direction, relative position,
            assembly/removal sequence, torque or clearance values, warning text, and searchable keywords.
            If a detail is uncertain, explicitly mark it as uncertain and do not fabricate.
            HARD RULE for DATA TABLES: if the image is a data table (temperature-resistance, torque,
            fault-code, parameter, wiring pin etc.), you MUST transcribe EVERY row and EVERY cell value
            completely in pipe-markdown format (| column1 | column2 | column3 |) inside the description.
            Never summarize rows, never skip rows, never replace rows with examples such as "60度时4.6、
            120度时0.75" — the complete table data must be searchable by downstream systems.
            """;

    private final KnowledgeDocumentImageMapper imageMapper;
    private final ImageDescriptionService imageDescriptionService;
    private final ImageVectorIndexService imageVectorIndexService;
    private final StorageProperties storageProperties;
    private final TransactionTemplate transactionTemplate;
    private final OcrService ocrService;

    public KnowledgeDocumentImageService(
            KnowledgeDocumentImageMapper imageMapper,
            ImageDescriptionService imageDescriptionService,
            ImageVectorIndexService imageVectorIndexService,
            StorageProperties storageProperties,
            PlatformTransactionManager transactionManager,
            OcrService ocrService
    ) {
        this.imageMapper = imageMapper;
        this.imageDescriptionService = imageDescriptionService;
        this.imageVectorIndexService = imageVectorIndexService;
        this.storageProperties = storageProperties;
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(Propagation.REQUIRES_NEW.value());
        this.transactionTemplate = template;
        this.ocrService = ocrService;
    }

    @Transactional
    public KnowledgeDocumentImage save(KnowledgeDocumentImage image) {
        validateRequiredFields(image);
        if (image.getVectorStatus() == null || image.getVectorStatus().isBlank()) {
            image.setVectorStatus(VectorStatus.NOT_INDEXED);
        }
        if (image.getParseStatus() == null || image.getParseStatus().isBlank()) {
            image.setParseStatus(PARSE_STATUS_UPLOADED);
        }
        if (image.getDeleted() == null) {
            image.setDeleted(0);
        }
        imageMapper.insert(image);
        return image;
    }

    public KnowledgeDocumentImage getById(Long id) {
        KnowledgeDocumentImage image = imageMapper.selectById(id);
        if (image == null || Integer.valueOf(1).equals(image.getDeleted())) {
            throw BusinessException.badRequest("Knowledge document image does not exist");
        }
        return image;
    }

    public KnowledgeDocumentImage getByImageKey(String imageKey) {
        if (imageKey == null || imageKey.isBlank()) {
            throw BusinessException.badRequest("Image key must not be blank");
        }
        KnowledgeDocumentImage image = imageMapper.selectOne(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDeleted, 0)
                .eq(KnowledgeDocumentImage::getImageKey, imageKey.strip())
                .last("LIMIT 1"));
        if (image == null) {
            throw BusinessException.badRequest("Knowledge document image does not exist");
        }
        return image;
    }

    public List<KnowledgeDocumentImage> listByDocumentId(Long documentId) {
        if (documentId == null) {
            throw BusinessException.badRequest("Document id must not be null");
        }
        return imageMapper.selectList(baseActiveQuery()
                .eq(KnowledgeDocumentImage::getDocumentId, documentId)
                .orderByAsc(KnowledgeDocumentImage::getPageNo)
                .orderByAsc(KnowledgeDocumentImage::getImageIndex)
                .orderByAsc(KnowledgeDocumentImage::getId));
    }

    public List<KnowledgeDocumentImageResponse> listResponsesByDocumentId(Long documentId) {
        return listByDocumentId(documentId).stream()
                .map(this::toResponse)
                .toList();
    }

    public KnowledgeDocumentImageResponse getResponseById(Long imageId) {
        return toResponse(getById(imageId));
    }

    public FileStorageService.StoredFile loadImage(Long imageId) {
        KnowledgeDocumentImage image = getById(imageId);
        Path path = resolveStoredPath(image.getImageUrl());
        try {
            Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
            if (!path.startsWith(uploadDir)) {
                throw BusinessException.badRequest("Illegal image file path");
            }
            if (!Files.isRegularFile(path)) {
                throw BusinessException.badRequest("Image file does not exist");
            }
            String contentType = Files.probeContentType(path);
            return new FileStorageService.StoredFile(
                    new UrlResource(path.toUri()),
                    contentType == null ? "application/octet-stream" : contentType
            );
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw BusinessException.badRequest("Image file does not exist");
        }
    }

    public KnowledgeDocumentImageResponse regenerateDescription(Long imageId) {
        KnowledgeDocumentImage image = claimDescribing(imageId);
        if (image == null) {
            // Another invocation is already describing this image (or the image was deleted):
            // keep the current state and do not start a duplicate vision call.
            return getResponseById(imageId);
        }

        try {
            String imageInput = toModelImageInput(image);
            // OCR 先行：数据表/文字类图片先用本地/远程 OCR 拿到精确原文，
            // 再交给视觉模型做结构化描述（以 OCR 为事实依据逐行转录），最后把 OCR 原文并入描述与检索文本。
            OcrResult ocrResult = safeOcr(imageInput);
            String description = imageDescriptionService.describe(imageInput, buildDescriptionPrompt(ocrResult));
            String normalizedDescription = truncateUtf8(description == null ? "" : description.strip(), TEXT_COLUMN_SAFE_BYTES);
            completeDescription(imageId, normalizedDescription, resolveImageType(normalizedDescription), ocrResult);
            return getResponseById(imageId);
        } catch (Exception exception) {
            failDescription(imageId, exception);
            String message = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            throw BusinessException.internalError("Image description generation failed: " + truncate(message, 300));
        }
    }

    private KnowledgeDocumentImage claimDescribing(Long imageId) {
        return transactionTemplate.execute(status -> {
            UpdateWrapper<KnowledgeDocumentImage> wrapper = new UpdateWrapper<>();
            wrapper.eq("id", imageId)
                    .eq("deleted", 0)
                    .and(condition -> condition.ne("parse_status", PARSE_STATUS_DESCRIBING).or().isNull("parse_status"))
                    .set("parse_status", PARSE_STATUS_DESCRIBING)
                    .set("error_message", null);
            int updated = imageMapper.update(null, wrapper);
            if (updated != 1) {
                return null;
            }
            return imageMapper.selectById(imageId);
        });
    }

    private KnowledgeDocumentImage completeDescription(Long imageId, String description, String imageType, OcrResult ocrResult) {
        return transactionTemplate.execute(status -> {
            KnowledgeDocumentImage image = imageMapper.selectById(imageId);
            if (image == null) {
                return null;
            }
            String normalizedDescription = truncateUtf8(description == null ? "" : description.strip(), TEXT_COLUMN_SAFE_BYTES);
            // 质量自评块必须在追加 OCR 原文之前解析，避免 OCR 尾部文本污染【质量自评】解析。
            String quality = parseDescriptionQuality(normalizedDescription).quality();
            String finalDescription = appendOcrSection(normalizedDescription, ocrResult);
            image.setDescription(truncateUtf8(finalDescription, TEXT_COLUMN_SAFE_BYTES));
            image.setImageType(imageType);
            image.setDescriptionQuality(quality);
            image.setSearchableText(truncateUtf8(buildSearchableText(image, finalDescription, ocrResult), TEXT_COLUMN_SAFE_BYTES));
            image.setVectorStatus(VectorStatus.NOT_INDEXED);
            image.setParseStatus(PARSE_STATUS_PARSED);
            image.setErrorMessage(null);
            imageMapper.updateById(image);
            return image;
        });
    }

    /** OCR 前置：失败或未配置时静默降级为纯视觉描述，不阻断描述管线。 */
    private OcrResult safeOcr(String imageInput) {
        if (ocrService == null || ocrService instanceof NoopOcrService) {
            return null;
        }
        try {
            OcrResult result = ocrService.extractResult(imageInput, IMAGE_OCR_PROMPT);
            if (result == null || result.content() == null || result.content().isBlank()) {
                return null;
            }
            return result;
        } catch (Exception exception) {
            log.warn("图片 OCR 前置失败，降级为纯视觉描述: {}", exception.getMessage());
            return null;
        }
    }

    /** 视觉描述提示词：数据表必须以 OCR 结果为事实依据逐行完整转录，OCR 个别识别错误可结合图片修正。 */
    private String buildDescriptionPrompt(OcrResult ocrResult) {
        if (ocrResult == null || ocrResult.content() == null || ocrResult.content().isBlank()) {
            return IMAGE_DESCRIPTION_PROMPT;
        }
        String ocrText = truncateChars(ocrResult.content().strip(), OCR_CONTEXT_MAX_CHARS);
        return IMAGE_DESCRIPTION_PROMPT
                + "\n\n图片 OCR 结果如下。若图片是数据表，必须以该 OCR 为事实依据逐行完整转录所有单元格，"
                + "OCR 个别识别错误可结合图片修正，但不得省略、概括或跳行：\n"
                + ocrText;
    }

    /** 描述末尾追加 OCR 原文转录，保证精确数值进入 RAG 证据文本。 */
    private String appendOcrSection(String description, OcrResult ocrResult) {
        if (ocrResult == null || ocrResult.content() == null || ocrResult.content().isBlank()) {
            return description;
        }
        return description + "\n\n【OCR 原文转录】\n" + truncateChars(ocrResult.content().strip(), OCR_CONTEXT_MAX_CHARS);
    }

    private static String truncateChars(String text, int maxChars) {
        return text == null || text.length() <= maxChars ? text : text.substring(0, maxChars);
    }

    /**
     * 解析提示词末尾【质量自评】块：置信度、不确定项数、缺失关键信息。
     * 模型未按格式输出自评块时，按占位话术密度兜底推导质量；兼容旧描述（无自评块）同样走兜底。
     */
    static DescriptionQuality parseDescriptionQuality(String description) {
        if (description == null || description.isBlank()) {
            return new DescriptionQuality(QUALITY_UNKNOWN, 0, false);
        }
        String qualityBlock = extractQualityBlock(description);
        if (qualityBlock == null) {
            return deriveQualityFromPlaceholderPhrases(description);
        }
        String confidence = QUALITY_UNKNOWN;
        int uncertainCount = 0;
        boolean missingCriticalInfo = false;
        String confidenceLine = firstLineContaining(qualityBlock, "置信度");
        if (confidenceLine != null) {
            String normalized = confidenceLine.toLowerCase(java.util.Locale.ROOT);
            if (normalized.contains("高")) {
                confidence = QUALITY_HIGH;
            } else if (normalized.contains("中")) {
                confidence = QUALITY_MEDIUM;
            } else if (normalized.contains("低")) {
                confidence = QUALITY_LOW;
            }
        }
        String uncertainLine = firstLineContaining(qualityBlock, "不确定项数");
        if (uncertainLine != null) {
            java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\d+").matcher(uncertainLine);
            if (matcher.find()) {
                uncertainCount = Integer.parseInt(matcher.group());
            }
        }
        String missingLine = firstLineContaining(qualityBlock, "缺失关键信息");
        if (missingLine != null) {
            int lineIndex = qualityBlock.indexOf(missingLine);
            String tail = qualityBlock.substring(lineIndex + missingLine.length());
            String content = tail.lines()
                    .map(String::strip)
                    .filter(line -> !line.isBlank())
                    .filter(line -> !"无".equals(line))
                    .collect(java.util.stream.Collectors.joining(" "));
            missingCriticalInfo = !content.isBlank();
        }
        if (QUALITY_UNKNOWN.equals(confidence)) {
            // 自评块存在但模型未给出有效置信度 → 用占位话术密度兜底。
            return deriveQualityFromPlaceholderPhrases(description);
        }
        return new DescriptionQuality(confidence, uncertainCount, missingCriticalInfo);
    }

    /** 模型未输出【质量自评】时的兜底：按“不确定/无法确认/推测”等占位话术密度推导质量。 */
    private static DescriptionQuality deriveQualityFromPlaceholderPhrases(String description) {
        String text = description == null ? "" : description;
        int placeholderCount = 0;
        for (String phrase : PLACEHOLDER_PHRASES) {
            int index = 0;
            while (index < text.length()) {
                int found = text.indexOf(phrase, index);
                if (found < 0) {
                    break;
                }
                placeholderCount++;
                index = found + phrase.length();
            }
        }
        String quality;
        if (placeholderCount >= 3) {
            quality = QUALITY_LOW;
        } else if (placeholderCount >= 1) {
            quality = QUALITY_MEDIUM;
        } else {
            quality = QUALITY_HIGH;
        }
        return new DescriptionQuality(quality, placeholderCount, false);
    }

    private static final String[] PLACEHOLDER_PHRASES = {
            "不确定", "无法确认", "无法识别", "无法判断", "未标注", "推测", "疑似", "可能为", "未能识别"
    };

    private static String extractQualityBlock(String description) {
        int start = description.lastIndexOf("【质量自评】");
        if (start < 0) {
            return null;
        }
        return description.substring(start);
    }

    private static String firstLineContaining(String text, String keyword) {
        for (String line : text.split("\\R+")) {
            if (line.contains(keyword)) {
                return line.strip();
            }
        }
        return null;
    }

    /** 描述质量自评结果。 */
    record DescriptionQuality(String quality, int uncertainCount, boolean missingCriticalInfo) {

        boolean isLowConfidence() {
            return QUALITY_LOW.equals(quality)
                    || uncertainCount >= 3
                    || missingCriticalInfo && QUALITY_MEDIUM.equals(quality);
        }
    }

    private static final String QUALITY_HIGH = "HIGH";
    private static final String QUALITY_MEDIUM = "MEDIUM";
    private static final String QUALITY_LOW = "LOW";
    private static final String QUALITY_UNKNOWN = "UNKNOWN";

    private void failDescription(Long imageId, Exception exception) {
        transactionTemplate.executeWithoutResult(status -> {
            KnowledgeDocumentImage image = imageMapper.selectById(imageId);
            if (image == null) {
                return;
            }
            image.setParseStatus(PARSE_STATUS_DESCRIPTION_FAILED);
            image.setErrorMessage(truncate(exception.getMessage(), ERROR_MESSAGE_MAX_LENGTH));
            imageMapper.updateById(image);
        });
    }

    @Transactional
    public KnowledgeDocumentImageResponse reindex(Long imageId) {
        KnowledgeDocumentImage image = getById(imageId);
        imageVectorIndexService.indexImage(image);
        return toResponse(getById(imageId));
    }

    public List<KnowledgeDocumentImage> listByChunkId(Long chunkId) {
        if (chunkId == null) {
            throw BusinessException.badRequest("Chunk id must not be null");
        }
        return imageMapper.selectList(baseActiveQuery()
                .eq(KnowledgeDocumentImage::getChunkId, chunkId)
                .orderByAsc(KnowledgeDocumentImage::getImageIndex)
                .orderByAsc(KnowledgeDocumentImage::getId));
    }

    public List<KnowledgeDocumentImage> listByVectorStatus(String vectorStatus) {
        LambdaQueryWrapper<KnowledgeDocumentImage> wrapper = baseActiveQuery()
                .orderByAsc(KnowledgeDocumentImage::getId);
        if (vectorStatus != null && !vectorStatus.isBlank()) {
            wrapper.eq(KnowledgeDocumentImage::getVectorStatus, vectorStatus.strip());
        }
        return imageMapper.selectList(wrapper);
    }

    @Transactional
    public void softDeleteById(Long id) {
        KnowledgeDocumentImage image = getById(id);
        image.setDeleted(1);
        imageMapper.updateById(image);
    }

    @Transactional
    public int softDeleteByDocumentId(Long documentId) {
        List<KnowledgeDocumentImage> images = listByDocumentId(documentId);
        images.forEach(image -> image.setDeleted(1));
        images.forEach(imageMapper::updateById);
        return images.size();
    }

    private LambdaQueryWrapper<KnowledgeDocumentImage> baseActiveQuery() {
        return new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDeleted, 0);
    }

    private void validateRequiredFields(KnowledgeDocumentImage image) {
        if (image == null) {
            throw BusinessException.badRequest("Image asset must not be null");
        }
        if (image.getDocumentId() == null) {
            throw BusinessException.badRequest("Document id must not be null");
        }
        if (image.getImageKey() == null || image.getImageKey().isBlank()) {
            throw BusinessException.badRequest("Image key must not be blank");
        }
        if (image.getImageUrl() == null || image.getImageUrl().isBlank()) {
            throw BusinessException.badRequest("Image url must not be blank");
        }
        if (image.getFileName() == null || image.getFileName().isBlank()) {
            throw BusinessException.badRequest("Image file name must not be blank");
        }
        if (image.getImageIndex() == null) {
            throw BusinessException.badRequest("Image index must not be null");
        }
    }

    private KnowledgeDocumentImageResponse toResponse(KnowledgeDocumentImage image) {
        return new KnowledgeDocumentImageResponse(
                image.getId(),
                image.getDocumentId(),
                image.getChunkId(),
                image.getImageKey(),
                "/api/knowledge/images/" + image.getId() + "/file",
                image.getFileName(),
                image.getPageNo(),
                image.getImageIndex(),
                image.getChapterTitle(),
                image.getSectionTitle(),
                image.getImageType(),
                image.getDescription(),
                image.getDescriptionQuality(),
                image.getSearchableText(),
                image.getRelatedChunkIdsJson(),
                image.getMetadataJson(),
                image.getVectorId(),
                image.getVectorStatus(),
                image.getParseStatus(),
                image.getErrorMessage(),
                image.getCreatedAt(),
                image.getUpdatedAt()
        );
    }

    private String toModelImageInput(KnowledgeDocumentImage image) throws Exception {
        if (image.getImageUrl() == null || image.getImageUrl().isBlank()) {
            throw BusinessException.badRequest("Image url must not be blank");
        }
        String normalizedUrl = image.getImageUrl().strip();
        if (isRemoteUrl(normalizedUrl)) {
            return normalizedUrl;
        }
        Path imagePath = resolveStoredPath(normalizedUrl);
        if (Files.exists(imagePath)) {
            return toDataUrl(imagePath);
        }
        return image.getImageUrl();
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

    private String buildSearchableText(KnowledgeDocumentImage image, String description, OcrResult ocrResult) {
        StringBuilder builder = new StringBuilder(String.join("\n",
                "imageType: " + nullToEmpty(image.getImageType()),
                "pageNo: " + nullToEmpty(image.getPageNo()),
                "imageIndex: " + nullToEmpty(image.getImageIndex()),
                "imageUrl: " + nullToEmpty(image.getImageUrl()),
                "description:",
                nullToEmpty(description)
        ));
        if (ocrResult != null && ocrResult.content() != null && !ocrResult.content().isBlank()) {
            builder.append("\nocrText:\n").append(truncateChars(ocrResult.content().strip(), OCR_CONTEXT_MAX_CHARS));
        }
        return builder.toString();
    }

    private String resolveImageType(String description) {
        if (description == null || description.isBlank()) {
            return "OTHER";
        }
        for (String line : description.split("\\R")) {
            String normalized = line.strip();
            String lower = normalized.toLowerCase(Locale.ROOT);
            if (lower.startsWith("image type") || normalized.startsWith("图片类型")) {
                int colonIndex = Math.max(normalized.indexOf(':'), normalized.indexOf('：'));
                if (colonIndex >= 0 && colonIndex < normalized.length() - 1) {
                    return truncate(normalized.substring(colonIndex + 1).strip(), 64);
                }
            }
        }
        String lowerDescription = description.toLowerCase(Locale.ROOT);
        if (lowerDescription.contains("torque") || description.contains("扭矩")) {
            return "TORQUE_DIAGRAM";
        }
        if (lowerDescription.contains("mark") || description.contains("标记")) {
            return "MARKING_DIAGRAM";
        }
        if (lowerDescription.contains("wiring") || description.contains("接线")) {
            return "WIRING_DIAGRAM";
        }
        if (lowerDescription.contains("warning") || description.contains("警告")) {
            return "WARNING_DIAGRAM";
        }
        return "OTHER";
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private String truncateUtf8(String text, int maxBytes) {
        if (text == null || maxBytes <= 0) {
            return "";
        }
        int bytes = 0;
        int end = 0;
        while (end < text.length()) {
            int codePoint = text.codePointAt(end);
            int charCount = Character.charCount(codePoint);
            int codePointBytes = new String(Character.toChars(codePoint)).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            if (bytes + codePointBytes > maxBytes) {
                break;
            }
            bytes += codePointBytes;
            end += charCount;
        }
        return text.substring(0, end);
    }

    private String nullToEmpty(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
