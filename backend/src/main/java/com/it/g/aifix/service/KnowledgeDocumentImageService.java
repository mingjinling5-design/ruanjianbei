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

    private static final String PARSE_STATUS_UPLOADED = "UPLOADED";
    private static final String PARSE_STATUS_DESCRIBING = "DESCRIBING";
    private static final String PARSE_STATUS_PARSED = "PARSED";
    private static final String PARSE_STATUS_DESCRIPTION_FAILED = "DESCRIPTION_FAILED";
    private static final int ERROR_MESSAGE_MAX_LENGTH = 1000;
    private static final int TEXT_COLUMN_SAFE_BYTES = 60_000;
    private static final String IMAGE_DESCRIPTION_PROMPT = """
            Generate a detailed, structured, searchable maintenance-manual image description in Chinese.
            Include image type, visible parts, labels, arrows, marks, direction, relative position,
            assembly/removal sequence, torque or clearance values, warning text, and searchable keywords.
            If a detail is uncertain, explicitly mark it as uncertain and do not fabricate.
            """;

    private final KnowledgeDocumentImageMapper imageMapper;
    private final ImageDescriptionService imageDescriptionService;
    private final ImageVectorIndexService imageVectorIndexService;
    private final StorageProperties storageProperties;
    private final TransactionTemplate transactionTemplate;

    public KnowledgeDocumentImageService(
            KnowledgeDocumentImageMapper imageMapper,
            ImageDescriptionService imageDescriptionService,
            ImageVectorIndexService imageVectorIndexService,
            StorageProperties storageProperties,
            PlatformTransactionManager transactionManager
    ) {
        this.imageMapper = imageMapper;
        this.imageDescriptionService = imageDescriptionService;
        this.imageVectorIndexService = imageVectorIndexService;
        this.storageProperties = storageProperties;
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(Propagation.REQUIRES_NEW.value());
        this.transactionTemplate = template;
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
            String description = imageDescriptionService.describe(imageInput, IMAGE_DESCRIPTION_PROMPT);
            String normalizedDescription = truncateUtf8(description == null ? "" : description.strip(), TEXT_COLUMN_SAFE_BYTES);
            completeDescription(imageId, normalizedDescription, resolveImageType(normalizedDescription));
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

    private KnowledgeDocumentImage completeDescription(Long imageId, String description, String imageType) {
        return transactionTemplate.execute(status -> {
            KnowledgeDocumentImage image = imageMapper.selectById(imageId);
            if (image == null) {
                return null;
            }
            String normalizedDescription = truncateUtf8(description == null ? "" : description.strip(), TEXT_COLUMN_SAFE_BYTES);
            image.setDescription(normalizedDescription);
            image.setImageType(imageType);
            image.setSearchableText(truncateUtf8(buildSearchableText(image, normalizedDescription), TEXT_COLUMN_SAFE_BYTES));
            image.setVectorStatus(VectorStatus.NOT_INDEXED);
            image.setParseStatus(PARSE_STATUS_PARSED);
            image.setErrorMessage(null);
            imageMapper.updateById(image);
            return image;
        });
    }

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

    private String buildSearchableText(KnowledgeDocumentImage image, String description) {
        return String.join("\n",
                "imageType: " + nullToEmpty(image.getImageType()),
                "pageNo: " + nullToEmpty(image.getPageNo()),
                "imageIndex: " + nullToEmpty(image.getImageIndex()),
                "imageUrl: " + nullToEmpty(image.getImageUrl()),
                "description:",
                nullToEmpty(description)
        );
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
