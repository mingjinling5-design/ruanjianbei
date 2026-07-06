package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.dto.response.KnowledgeListItemResponse;
import com.it.g.aifix.dto.response.AuditListItemResponse;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.AuditRecord;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.mapper.AuditRecordMapper;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class KnowledgeDocumentService {

    private static final DateTimeFormatter AUDIT_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final KnowledgeDocumentMapper documentMapper;
    private final AuditRecordMapper auditRecordMapper;
    private final DeviceMapper deviceMapper;
    private final UserMapper userMapper;
    private final StorageProperties storageProperties;
    private final MilvusProperties milvusProperties;
    private final DocumentIndexTaskService documentIndexTaskService;

    public KnowledgeDocumentService(
            KnowledgeDocumentMapper documentMapper,
            AuditRecordMapper auditRecordMapper,
            DeviceMapper deviceMapper,
            UserMapper userMapper,
            StorageProperties storageProperties,
            MilvusProperties milvusProperties,
            DocumentIndexTaskService documentIndexTaskService
    ) {
        this.documentMapper = documentMapper;
        this.auditRecordMapper = auditRecordMapper;
        this.deviceMapper = deviceMapper;
        this.userMapper = userMapper;
        this.storageProperties = storageProperties;
        this.milvusProperties = milvusProperties;
        this.documentIndexTaskService = documentIndexTaskService;
    }

    @Transactional
    public KnowledgeDocument upload(String title, String sourceType, Long deviceId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        try {
            byte[] content = file.getBytes();
            String contentHash = sha256(content);
            KnowledgeDocument duplicate = findReadableDuplicate(contentHash, deviceId);
            if (duplicate != null) {
                return duplicate;
            }
            String originalName = file.getOriginalFilename() == null ? "unknown" : file.getOriginalFilename();
            String extension = resolveExtension(originalName);
            String storedName = UUID.randomUUID() + extension;
            String normalizedSourceType = sourceType == null || sourceType.isBlank() ? "UPLOAD" : sourceType.strip();
            Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
            Files.createDirectories(uploadDir);
            Path target = uploadDir.resolve(storedName);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target);
            }

            KnowledgeDocument document = new KnowledgeDocument();
            document.setTitle(title);
            document.setSourceType(normalizedSourceType);
            document.setFileType(resolveFileType(extension));
            document.setFileName(originalName);
            document.setFileUrl(storageProperties.publicPrefix() + "/" + storedName);
            document.setFileSize(file.getSize());
            document.setContentHash(contentHash);
            document.setUploaderId(UserContextHolder.get().userId());
            document.setDeviceId(deviceId);
            document.setReviewStatus(ReviewStatus.PENDING);
            document.setParseStatus("UPLOADED");
            document.setVectorStatus(VectorStatus.NOT_INDEXED);
            document.setVectorCollection(milvusProperties.collection());
            document.setChunkCount(0);
            document.setDeleted(0);
            documentMapper.insert(document);
            return document;
        } catch (Exception exception) {
            throw new BusinessException(500, "文件上传失败");
        }
    }

    public List<KnowledgeDocument> list(String reviewStatus) {
        LambdaQueryWrapper<KnowledgeDocument> wrapper = new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .orderByDesc(KnowledgeDocument::getId);
        if (!isAdmin()) {
            if (reviewStatus != null && !reviewStatus.isBlank() && !ReviewStatus.APPROVED.equalsIgnoreCase(reviewStatus.strip())) {
                throw BusinessException.forbidden("Permission denied");
            }
            wrapper.eq(KnowledgeDocument::getReviewStatus, ReviewStatus.APPROVED);
        } else if (reviewStatus != null && !reviewStatus.isBlank()) {
            wrapper.eq(KnowledgeDocument::getReviewStatus, reviewStatus);
        }
        return documentMapper.selectList(wrapper);
    }

    public KnowledgeDocument detail(Long documentId) {
        KnowledgeDocument document = getDocument(documentId);
        assertCanRead(document);
        return document;
    }

    public List<KnowledgeListItemResponse> listForMvp(String keyword) {
        LambdaQueryWrapper<KnowledgeDocument> wrapper = new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getReviewStatus, ReviewStatus.APPROVED)
                .orderByDesc(KnowledgeDocument::getId);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(condition -> condition
                    .like(KnowledgeDocument::getTitle, keyword)
                    .or()
                    .like(KnowledgeDocument::getFileName, keyword)
                    .or()
                    .like(KnowledgeDocument::getSourceType, keyword));
        }

        List<KnowledgeDocument> documents = documentMapper.selectList(wrapper);
        Map<Long, String> deviceModelMap = buildDeviceModelMap(documents);
        return documents.stream()
                .map(document -> {
                    String deviceModel = document.getDeviceId() != null
                            ? deviceModelMap.getOrDefault(document.getDeviceId(), "通用设备")
                            : "通用设备";
                    return new KnowledgeListItemResponse(
                            document.getId(),
                            document.getTitle(),
                            deviceModel,
                            document.getFileType(),
                            document.getReviewStatus(),
                            document.getParseStatus(),
                            document.getVectorStatus(),
                            document.getFileUrl(),
                            document.getCreatedAt()
                    );
                })
                .toList();
    }

    public void assertCanRead(KnowledgeDocument document) {
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            throw new BusinessException("知识文档不存在");
        }
        if (isAdmin() || ReviewStatus.APPROVED.equals(document.getReviewStatus())) {
            return;
        }
        throw BusinessException.forbidden("Permission denied");
    }

    private boolean isAdmin() {
        return UserContextHolder.get().isAdministrator();
    }

    public List<AuditListItemResponse> listPendingForAudit(String type) {
        LambdaQueryWrapper<KnowledgeDocument> wrapper = new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getReviewStatus, ReviewStatus.PENDING)
                .orderByAsc(KnowledgeDocument::getCreatedAt);
        if (type != null && !type.isBlank()) {
            if ("文档".equals(type)) {
                wrapper.ne(KnowledgeDocument::getSourceType, "AI_FEEDBACK");
            } else if ("案例".equals(type)) {
                wrapper.eq(KnowledgeDocument::getSourceType, "AI_FEEDBACK");
            }
        }

        List<KnowledgeDocument> documents = documentMapper.selectList(wrapper);
        Map<Long, String> uploaderNameMap = buildUploaderNameMap(documents);
        return documents.stream()
                .map(document -> new AuditListItemResponse(
                        document.getId(),
                        document.getTitle(),
                        resolveAuditType(document.getSourceType()),
                        uploaderNameMap.getOrDefault(document.getUploaderId(), "未知用户"),
                        formatAuditTime(document.getCreatedAt()),
                        resolveAuditStatus(document.getReviewStatus())
                ))
                .toList();
    }

    @Transactional
    public KnowledgeDocument createApprovedTextDocument(
            String title,
            String sourceType,
            Long uploaderId,
            Long deviceId,
            String content,
            String originalFileName
    ) {
        if (content == null || content.isBlank()) {
            throw new BusinessException("入库文本内容不能为空");
        }
        try {
            byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
            String contentHash = sha256(bytes);
            KnowledgeDocument duplicate = findActiveDuplicate(contentHash, deviceId);
            if (duplicate != null) {
                return duplicate;
            }
            String storedName = UUID.randomUUID() + ".txt";
            Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
            Files.createDirectories(uploadDir);
            Files.write(uploadDir.resolve(storedName), bytes);

            KnowledgeDocument document = new KnowledgeDocument();
            document.setTitle(trimTitle(title));
            document.setSourceType(sourceType == null || sourceType.isBlank() ? "TEXT" : sourceType);
            document.setFileType("TXT");
            document.setFileName(originalFileName == null || originalFileName.isBlank() ? storedName : originalFileName);
            document.setFileUrl(storageProperties.publicPrefix() + "/" + storedName);
            document.setFileSize((long) bytes.length);
            document.setContentHash(contentHash);
            document.setUploaderId(uploaderId);
            document.setDeviceId(deviceId);
            document.setReviewStatus(ReviewStatus.APPROVED);
            document.setParseStatus("UPLOADED");
            document.setVectorStatus(VectorStatus.NOT_INDEXED);
            document.setVectorCollection(milvusProperties.collection());
            document.setChunkCount(0);
            document.setRejectReason(null);
            document.setApprovedAt(LocalDateTime.now());
            document.setDeleted(0);
            documentMapper.insert(document);

            documentIndexTaskService.createDocumentParseTask(document.getId());
            return document;
        } catch (Exception exception) {
            throw new BusinessException(500, "文本知识入库失败");
        }
    }

    @Transactional
    public KnowledgeDocument createPendingTextDocument(
            String title,
            String sourceType,
            Long uploaderId,
            Long deviceId,
            String content,
            String originalFileName
    ) {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setTitle(trimTitle(title));
        document.setSourceType(sourceType == null || sourceType.isBlank() ? "TEXT" : sourceType);
        document.setFileType("TXT");
        document.setUploaderId(uploaderId);
        document.setDeviceId(deviceId);
        document.setReviewStatus(ReviewStatus.PENDING);
        document.setParseStatus("UPLOADED");
        document.setVectorStatus(VectorStatus.NOT_INDEXED);
        document.setVectorCollection(milvusProperties.collection());
        document.setChunkCount(0);
        document.setRejectReason(null);
        document.setDeleted(0);

        if (content != null && !content.isBlank()) {
            try {
                byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
                String storedName = UUID.randomUUID() + ".txt";
                Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
                Files.createDirectories(uploadDir);
                Files.write(uploadDir.resolve(storedName), bytes);
                document.setFileName(originalFileName == null || originalFileName.isBlank() ? storedName : originalFileName);
                document.setFileUrl(storageProperties.publicPrefix() + "/" + storedName);
                document.setFileSize((long) bytes.length);
                document.setContentHash(sha256(bytes));
            } catch (Exception e) {
                throw new BusinessException(500, "文本知识入库失败");
            }
        } else {
            document.setFileName(originalFileName != null ? originalFileName : "pending.txt");
            document.setFileUrl("");
            document.setFileSize(0L);
        }

        documentMapper.insert(document);
        return document;
    }

    @Transactional
    public KnowledgeDocument approve(Long documentId, String remark) {
        KnowledgeDocument document = getDocument(documentId);
        String fromStatus = document.getReviewStatus();
        assertPendingAuditStatus(fromStatus);

        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setRejectReason(null);
        document.setApprovedAt(LocalDateTime.now());
        document.setVectorStatus(VectorStatus.NOT_INDEXED);
        documentMapper.updateById(document);

        insertAuditRecord(documentId, "APPROVE", fromStatus, ReviewStatus.APPROVED, null, remark);
        documentIndexTaskService.createDocumentParseTask(documentId);
        return document;
    }

    @Transactional
    public KnowledgeDocument reject(Long documentId, String reason, String remark) {
        KnowledgeDocument document = getDocument(documentId);
        String fromStatus = document.getReviewStatus();
        assertPendingAuditStatus(fromStatus);
        document.setReviewStatus(ReviewStatus.REJECTED);
        document.setRejectReason(reason);
        document.setVectorStatus(VectorStatus.NOT_INDEXED);
        documentMapper.updateById(document);

        insertAuditRecord(documentId, "REJECT", fromStatus, ReviewStatus.REJECTED, reason, remark);
        return document;
    }

    private void assertPendingAuditStatus(String reviewStatus) {
        if (!ReviewStatus.PENDING.equals(reviewStatus)) {
            throw BusinessException.badRequest("Only pending knowledge documents can be audited");
        }
    }

    private KnowledgeDocument getDocument(Long documentId) {
        KnowledgeDocument document = documentMapper.selectById(documentId);
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            throw new BusinessException("知识库文档不存在");
        }
        return document;
    }

    private KnowledgeDocument findActiveDuplicate(String contentHash, Long deviceId) {
        return findActiveDuplicates(contentHash, deviceId)
                .stream()
                .findFirst()
                .orElse(null);
    }

    private KnowledgeDocument findReadableDuplicate(String contentHash, Long deviceId) {
        return findActiveDuplicates(contentHash, deviceId)
                .stream()
                .filter(this::canRead)
                .findFirst()
                .orElse(null);
    }

    private List<KnowledgeDocument> findActiveDuplicates(String contentHash, Long deviceId) {
        if (contentHash == null || contentHash.isBlank()) {
            return List.of();
        }
        LambdaQueryWrapper<KnowledgeDocument> wrapper = new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getContentHash, contentHash);
        if (deviceId == null) {
            wrapper.isNull(KnowledgeDocument::getDeviceId);
        } else {
            wrapper.and(condition -> condition
                    .eq(KnowledgeDocument::getDeviceId, deviceId)
                    .or()
                    .isNull(KnowledgeDocument::getDeviceId));
        }
        return documentMapper.selectList(wrapper.orderByAsc(KnowledgeDocument::getId));
    }

    private boolean canRead(KnowledgeDocument document) {
        return document != null
                && !Integer.valueOf(1).equals(document.getDeleted())
                && (isAdmin() || ReviewStatus.APPROVED.equals(document.getReviewStatus()));
    }

    private void insertAuditRecord(Long documentId, String action, String fromStatus, String toStatus, String reason, String remark) {
        AuditRecord auditRecord = new AuditRecord();
        auditRecord.setDocumentId(documentId);
        auditRecord.setReviewerId(UserContextHolder.get().userId());
        auditRecord.setAction(action);
        auditRecord.setFromStatus(fromStatus);
        auditRecord.setToStatus(toStatus);
        auditRecord.setReason(reason);
        auditRecord.setRemark(remark);
        auditRecordMapper.insert(auditRecord);
    }

    private String resolveExtension(String fileName) {
        int index = fileName.lastIndexOf(".");
        return index >= 0 ? fileName.substring(index).toLowerCase() : "";
    }

    private String resolveFileType(String extension) {
        return switch (extension) {
            case ".pdf" -> "PDF";
            case ".doc", ".docx" -> "WORD";
            case ".txt" -> "TXT";
            case ".jpg", ".jpeg", ".png", ".bmp", ".webp" -> "IMAGE";
            default -> "UNKNOWN";
        };
    }

    private String sha256(byte[] content) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(content));
    }

    private String trimTitle(String title) {
        String normalized = title == null || title.isBlank() ? "文本知识" : title.strip();
        return normalized.length() <= 255 ? normalized : normalized.substring(0, 255);
    }

    private Map<Long, String> buildDeviceModelMap(List<KnowledgeDocument> documents) {
        List<Long> deviceIds = documents.stream()
                .map(KnowledgeDocument::getDeviceId)
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        if (deviceIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, String> deviceModelMap = new HashMap<>();
        deviceMapper.selectBatchIds(deviceIds).forEach(device ->
                deviceModelMap.put(device.getId(), device.getDeviceModel()));
        return deviceModelMap;
    }

    private Map<Long, String> buildUploaderNameMap(List<KnowledgeDocument> documents) {
        List<Long> uploaderIds = documents.stream()
                .map(KnowledgeDocument::getUploaderId)
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        if (uploaderIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, String> uploaderNameMap = new HashMap<>();
        userMapper.selectBatchIds(uploaderIds).forEach(user ->
                uploaderNameMap.put(user.getId(), user.getRealName() == null || user.getRealName().isBlank()
                        ? user.getUsername()
                        : user.getRealName()));
        return uploaderNameMap;
    }

    private String resolveAuditType(String sourceType) {
        return "AI_FEEDBACK".equalsIgnoreCase(sourceType) ? "案例" : "文档";
    }

    private String resolveAuditStatus(String reviewStatus) {
        return switch (reviewStatus) {
            case ReviewStatus.APPROVED -> "已通过";
            case ReviewStatus.REJECTED -> "已驳回";
            default -> "待审核";
        };
    }

    private String formatAuditTime(LocalDateTime createdAt) {
        return createdAt == null ? "" : createdAt.format(AUDIT_TIME_FORMATTER);
    }
}
