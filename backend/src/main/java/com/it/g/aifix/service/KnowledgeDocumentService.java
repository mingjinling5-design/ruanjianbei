package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.dto.response.KnowledgeListItemResponse;
import com.it.g.aifix.dto.response.AuditListItemResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.AuditRecord;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.mapper.AuditRecordMapper;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.document.DocumentTextExtractor;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class KnowledgeDocumentService {

    private static final DateTimeFormatter AUDIT_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String SOURCE_FRONTEND_UPLOAD = "FRONTEND_UPLOAD";
    private static final String SOURCE_LOCAL_FILE = "local_file";
    private static final long LOCAL_FILE_MAX_BYTES = 20L * 1024L * 1024L;
    private static final int MAX_BATCH_SIZE = 500;
    private static final List<String> LOCAL_FILE_EXTENSIONS = List.of(
            ".txt", ".md", ".csv", ".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx"
    );

    private final KnowledgeDocumentMapper documentMapper;
    private final AuditRecordMapper auditRecordMapper;
    private final DeviceMapper deviceMapper;
    private final UserMapper userMapper;
    private final StorageProperties storageProperties;
    private final MilvusProperties milvusProperties;
    private final DocumentIndexTaskService documentIndexTaskService;
    private final DocumentIndexingService documentIndexingService;
    private final List<DocumentTextExtractor> textExtractors;

    public KnowledgeDocumentService(
            KnowledgeDocumentMapper documentMapper,
            AuditRecordMapper auditRecordMapper,
            DeviceMapper deviceMapper,
            UserMapper userMapper,
            StorageProperties storageProperties,
            MilvusProperties milvusProperties,
            DocumentIndexTaskService documentIndexTaskService,
            DocumentIndexingService documentIndexingService,
            List<DocumentTextExtractor> textExtractors
    ) {
        this.documentMapper = documentMapper;
        this.auditRecordMapper = auditRecordMapper;
        this.deviceMapper = deviceMapper;
        this.userMapper = userMapper;
        this.storageProperties = storageProperties;
        this.milvusProperties = milvusProperties;
        this.documentIndexTaskService = documentIndexTaskService;
        this.documentIndexingService = documentIndexingService;
        this.textExtractors = textExtractors == null ? List.of() : List.copyOf(textExtractors);
    }

    @Transactional
    public KnowledgeDocument upload(String title, String sourceType, Long deviceId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        try {
            byte[] content = file.getBytes();
            String contentHash = sha256(content);
            KnowledgeDocument duplicate = findActiveDuplicate(contentHash, deviceId);
            if (duplicate != null) {
                return duplicate;
            }
            String originalName = file.getOriginalFilename() == null ? "unknown" : file.getOriginalFilename();
            String extension = resolveExtension(originalName);
            String storedName = UUID.randomUUID() + extension;
            String normalizedSourceType = sourceType == null || sourceType.isBlank() ? "UPLOAD" : sourceType.strip();
            var principal = UserContextHolder.get();
            boolean autoApprove = SOURCE_FRONTEND_UPLOAD.equalsIgnoreCase(normalizedSourceType)
                    && principal.roles().contains(RoleCodes.ADMINISTRATOR);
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
            document.setUploaderId(principal.userId());
            document.setDeviceId(deviceId);
            document.setReviewStatus(autoApprove ? ReviewStatus.APPROVED : ReviewStatus.PENDING);
            document.setParseStatus("UPLOADED");
            document.setVectorStatus(VectorStatus.NOT_INDEXED);
            document.setVectorCollection(milvusProperties.collection());
            document.setChunkCount(0);
            if (autoApprove) {
                document.setApprovedAt(LocalDateTime.now());
            }
            document.setDeleted(0);
            documentMapper.insert(document);
            if (autoApprove) {
                documentIndexTaskService.createDocumentParseTask(document.getId());
            }
            return document;
        } catch (Exception exception) {
            throw new BusinessException(500, "文件上传失败");
        }
    }

    public List<KnowledgeDocument> list(String reviewStatus) {
        LambdaQueryWrapper<KnowledgeDocument> wrapper = new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .orderByDesc(KnowledgeDocument::getId);
        String effectiveReviewStatus = currentUserIsAdministrator()
                ? reviewStatus
                : ReviewStatus.APPROVED;
        if (effectiveReviewStatus != null && !effectiveReviewStatus.isBlank()) {
            wrapper.eq(KnowledgeDocument::getReviewStatus, effectiveReviewStatus.strip().toUpperCase(Locale.ROOT));
        }
        return documentMapper.selectList(wrapper);
    }

    public KnowledgeDocument detail(Long documentId) {
        KnowledgeDocument document = getDocument(documentId);
        if (!currentUserIsAdministrator() && !ReviewStatus.APPROVED.equalsIgnoreCase(document.getReviewStatus())) {
            throw BusinessException.forbidden("知识文档尚未通过审核");
        }
        return document;
    }

    @Transactional
    public KnowledgeDocument reindex(Long documentId) {
        KnowledgeDocument document = getDocument(documentId);
        if (!ReviewStatus.APPROVED.equals(document.getReviewStatus())) {
            throw BusinessException.badRequest("Only approved knowledge documents can be reindexed");
        }

        document.setVectorStatus(VectorStatus.NOT_INDEXED);
        document.setVectorCollection(milvusProperties.collection());
        document.setUpdatedAt(LocalDateTime.now());
        documentMapper.updateById(document);

        if ("PARSED".equalsIgnoreCase(document.getParseStatus())
                && document.getChunkCount() != null
                && document.getChunkCount() > 0) {
            documentIndexTaskService.createTask(
                    documentId,
                    null,
                    DocumentIndexTaskService.TYPE_TEXT_CHUNK_INDEX
            );
        } else {
            document.setParseStatus("UPLOADED");
            documentMapper.updateById(document);
            documentIndexTaskService.createDocumentParseTask(documentId);
        }
        return document;
    }

    @Transactional
    public Map<String, Object> batch(Map<String, Object> body) {
        Map<String, Object> request = body == null ? Map.of() : body;
        String action = text(request, "action", "").toLowerCase(Locale.ROOT);
        if (action.isBlank()) {
            throw new BusinessException("Batch action is required");
        }
        List<Long> ids = sanitizeLongIds(request.get("ids"));
        if (ids.isEmpty()) {
            throw new BusinessException("Please select knowledge documents first");
        }
        if (ids.size() > MAX_BATCH_SIZE) {
            throw new BusinessException("Batch size cannot exceed " + MAX_BATCH_SIZE);
        }

        Map<String, Object> payload = mapValue(request.get("payload"));
        int affected = 0;
        List<Long> handledIds = new ArrayList<>();
        for (Long id : ids) {
            if ("delete".equals(action)) {
                KnowledgeDocument document = getDocument(id);
                documentIndexingService.deleteDocumentIndexes(id);
                document.setDeleted(1);
                document.setVectorStatus(VectorStatus.NOT_INDEXED);
                document.setChunkCount(0);
                document.setUpdatedAt(LocalDateTime.now());
                documentMapper.updateById(document);
            } else if ("approve".equals(action)) {
                approve(id, text(payload, "remark", "Admin batch approved"));
            } else if ("reject".equals(action)) {
                reject(id, text(payload, "reason", "Admin batch rejected"), text(payload, "remark", "Admin batch rejected"));
            } else if ("status".equals(action) || "review_status".equals(action) || "update_status".equals(action)) {
                applyReviewStatus(id, payload);
            } else {
                throw new BusinessException("Unsupported knowledge batch action: " + action);
            }
            affected++;
            handledIds.add(id);
        }
        return Map.of("action", action, "affected", affected, "ids", handledIds);
    }

    public List<KnowledgeListItemResponse> listForMvp(String keyword) {
        return listForMvp(keyword, null);
    }

    public List<KnowledgeListItemResponse> listForMvp(String keyword, String reviewStatus) {
        LambdaQueryWrapper<KnowledgeDocument> wrapper = new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .orderByDesc(KnowledgeDocument::getId);
        String effectiveReviewStatus = currentUserIsAdministrator()
                ? reviewStatus
                : ReviewStatus.APPROVED;
        if (effectiveReviewStatus != null && !effectiveReviewStatus.isBlank()) {
            wrapper.eq(KnowledgeDocument::getReviewStatus, effectiveReviewStatus.strip().toUpperCase(Locale.ROOT));
        }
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

    @Transactional
    public KnowledgeDocument uploadLocalFile(MultipartFile file, String title, Long deviceId) {
        validateLocalFile(file);
        String originalName = normalizeOriginalName(file.getOriginalFilename());
        String extension = resolveExtension(originalName);
        String parsedText = extractLocalFileText(file, originalName, extension);
        if (parsedText.isBlank()) {
            throw new BusinessException("文件未解析出有效文本内容");
        }
        String documentTitle = title == null || title.isBlank() ? stripExtension(originalName) : title.strip();
        return createPendingTextDocument(
                documentTitle,
                SOURCE_LOCAL_FILE,
                UserContextHolder.get().userId(),
                deviceId,
                parsedText,
                originalName
        );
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

    public void replaceTextContent(KnowledgeDocument document, String content, String originalFileName) {
        if (document == null || document.getId() == null) {
            throw new BusinessException("知识文档不存在");
        }
        if (content == null || content.isBlank()) {
            throw new BusinessException("知识正文不能为空");
        }
        try {
            byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
            String storedName = UUID.randomUUID() + ".txt";
            Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
            Files.createDirectories(uploadDir);
            Files.write(uploadDir.resolve(storedName), bytes);
            document.setFileType("TXT");
            document.setFileName(originalFileName == null || originalFileName.isBlank() ? storedName : originalFileName);
            document.setFileUrl(storageProperties.publicPrefix() + "/" + storedName);
            document.setFileSize((long) bytes.length);
            document.setContentHash(sha256(bytes));
            document.setParseStatus("UPLOADED");
            document.setVectorStatus(VectorStatus.NOT_INDEXED);
            document.setChunkCount(0);
        } catch (Exception exception) {
            throw new BusinessException(500, "知识正文保存失败");
        }
    }

    @Transactional
    public KnowledgeDocument approve(Long documentId, String remark) {
        KnowledgeDocument document = getDocument(documentId);
        String fromStatus = document.getReviewStatus();
        if (ReviewStatus.APPROVED.equals(fromStatus)) {
            return document;
        }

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
        // 状态守卫：已通过文档不能直接驳回（避免审核中心/知识库管理重复审核互相覆盖）；如需纠正走修订或重新编辑。
        if (ReviewStatus.APPROVED.equals(fromStatus)) {
            throw new BusinessException("已通过审核的文档不能直接驳回，请先撤回或编辑修正");
        }
        document.setReviewStatus(ReviewStatus.REJECTED);
        document.setRejectReason(reason);
        document.setVectorStatus(VectorStatus.NOT_INDEXED);
        documentMapper.updateById(document);

        insertAuditRecord(documentId, "REJECT", fromStatus, ReviewStatus.REJECTED, reason, remark);
        return document;
    }

    private void applyReviewStatus(Long documentId, Map<String, Object> payload) {
        String status = normalizeReviewStatus(text(payload, "reviewStatus", text(payload, "status", "")));
        if (ReviewStatus.APPROVED.equals(status)) {
            approve(documentId, text(payload, "remark", "Admin batch approved"));
            return;
        }
        if (ReviewStatus.REJECTED.equals(status)) {
            reject(documentId, text(payload, "reason", "Admin batch rejected"), text(payload, "remark", "Admin batch rejected"));
            return;
        }
        if (ReviewStatus.PENDING.equals(status)) {
            KnowledgeDocument document = getDocument(documentId);
            String fromStatus = document.getReviewStatus();
            document.setReviewStatus(ReviewStatus.PENDING);
            document.setRejectReason(null);
            document.setApprovedAt(null);
            document.setVectorStatus(VectorStatus.NOT_INDEXED);
            document.setUpdatedAt(LocalDateTime.now());
            documentMapper.updateById(document);
            insertAuditRecord(documentId, "RESET", fromStatus, ReviewStatus.PENDING, null, text(payload, "remark", "Admin batch reset"));
            return;
        }
        throw new BusinessException("Unsupported review status: " + status);
    }

    private String normalizeReviewStatus(String value) {
        String text = value == null ? "" : value.strip();
        String upper = text.toUpperCase(Locale.ROOT);
        if (ReviewStatus.APPROVED.equals(upper) || text.contains("通过")) {
            return ReviewStatus.APPROVED;
        }
        if (ReviewStatus.REJECTED.equals(upper) || text.contains("驳回") || text.contains("拒绝")) {
            return ReviewStatus.REJECTED;
        }
        if (ReviewStatus.PENDING.equals(upper) || text.contains("待审核")) {
            return ReviewStatus.PENDING;
        }
        return upper;
    }

    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> rawMap)) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        rawMap.forEach((key, item) -> {
            if (key != null) {
                result.put(String.valueOf(key), item);
            }
        });
        return result;
    }

    private List<Long> sanitizeLongIds(Object value) {
        if (!(value instanceof List<?> rawIds)) {
            return List.of();
        }
        List<Long> result = new ArrayList<>();
        for (Object item : rawIds) {
            Long id = longValue(item);
            if (id != null && id > 0 && !result.contains(id)) {
                result.add(id);
            }
        }
        return result;
    }

    private Long longValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            String text = String.valueOf(value).strip();
            return text.isBlank() ? null : Long.valueOf(text);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String text(Map<String, Object> body, String key, String defaultValue) {
        Object value = body == null ? null : body.get(key);
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value).strip();
        return text.isBlank() ? defaultValue : text;
    }

    private KnowledgeDocument getDocument(Long documentId) {
        KnowledgeDocument document = documentMapper.selectById(documentId);
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            throw new BusinessException("知识库文档不存在");
        }
        return document;
    }

    private boolean currentUserIsAdministrator() {
        return UserContextHolder.get().roles().contains(RoleCodes.ADMINISTRATOR);
    }

    private KnowledgeDocument findActiveDuplicate(String contentHash, Long deviceId) {
        if (contentHash == null || contentHash.isBlank()) {
            return null;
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
        List<KnowledgeDocument> matches = documentMapper.selectList(wrapper
                        .orderByAsc(KnowledgeDocument::getId)
                        .last("LIMIT 1"));
        if (matches == null) {
            return null;
        }
        return matches.stream()
                .findFirst()
                .orElse(null);
    }

    private void validateLocalFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        if (file.getSize() > LOCAL_FILE_MAX_BYTES) {
            throw new BusinessException("上传文件不能超过 20MB");
        }
        String originalName = normalizeOriginalName(file.getOriginalFilename());
        String extension = resolveExtension(originalName);
        if (!LOCAL_FILE_EXTENSIONS.contains(extension)) {
            throw new BusinessException("仅支持上传 TXT、CSV、PDF、Word、Excel、PowerPoint 文件");
        }
    }

    private String extractLocalFileText(MultipartFile file, String originalName, String extension) {
        if (".txt".equals(extension) || ".md".equals(extension) || ".csv".equals(extension)) {
            try {
                return new String(file.getBytes(), StandardCharsets.UTF_8).strip();
            } catch (Exception exception) {
                throw new BusinessException("文本文件读取失败，请确认文件为 UTF-8 编码");
            }
        }

        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("aifix-knowledge-upload-", extension);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, tempFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            KnowledgeDocument probe = new KnowledgeDocument();
            probe.setFileName(originalName);
            probe.setFileType(resolveFileType(extension));
            List<String> errors = new ArrayList<>();
            for (DocumentTextExtractor extractor : textExtractors) {
                if (!extractor.supports(probe, tempFile)) {
                    continue;
                }
                try {
                    return extractor.extractDocumentText(probe, tempFile).fullText().strip();
                } catch (Exception exception) {
                    errors.add(exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
                }
            }
            if (errors.isEmpty()) {
                throw new BusinessException("当前文件类型暂无可用解析器");
            }
            throw new BusinessException("文件解析失败：" + String.join("；", errors));
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException("文件解析失败");
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (Exception ignored) {
                    // Temporary parse files are best-effort cleanup.
                }
            }
        }
    }

    private String normalizeOriginalName(String originalName) {
        String value = originalName == null ? "" : Path.of(originalName).getFileName().toString().strip();
        return value.isBlank() ? "local-file.txt" : value;
    }

    private String stripExtension(String fileName) {
        int index = fileName.lastIndexOf(".");
        String title = index > 0 ? fileName.substring(0, index) : fileName;
        return trimTitle(title);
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
            case ".xls", ".xlsx" -> "SPREADSHEET";
            case ".ppt", ".pptx" -> "PRESENTATION";
            case ".txt", ".md", ".csv" -> "TXT";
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
