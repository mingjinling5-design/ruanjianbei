package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.AuditRecord;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.VectorIndexTask;
import com.it.g.aifix.mapper.AuditRecordMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.VectorIndexTaskMapper;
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
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class KnowledgeDocumentService {

    private final KnowledgeDocumentMapper documentMapper;
    private final AuditRecordMapper auditRecordMapper;
    private final VectorIndexTaskMapper vectorIndexTaskMapper;
    private final StorageProperties storageProperties;
    private final MilvusProperties milvusProperties;
    private final DocumentIndexingService documentIndexingService;

    public KnowledgeDocumentService(
            KnowledgeDocumentMapper documentMapper,
            AuditRecordMapper auditRecordMapper,
            VectorIndexTaskMapper vectorIndexTaskMapper,
            StorageProperties storageProperties,
            MilvusProperties milvusProperties,
            DocumentIndexingService documentIndexingService
    ) {
        this.documentMapper = documentMapper;
        this.auditRecordMapper = auditRecordMapper;
        this.vectorIndexTaskMapper = vectorIndexTaskMapper;
        this.storageProperties = storageProperties;
        this.milvusProperties = milvusProperties;
        this.documentIndexingService = documentIndexingService;
    }

    @Transactional
    public KnowledgeDocument upload(String title, String sourceType, Long deviceId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        try {
            byte[] content = file.getBytes();
            String originalName = file.getOriginalFilename() == null ? "unknown" : file.getOriginalFilename();
            String extension = resolveExtension(originalName);
            String storedName = UUID.randomUUID() + extension;
            Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
            Files.createDirectories(uploadDir);
            Path target = uploadDir.resolve(storedName);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target);
            }

            KnowledgeDocument document = new KnowledgeDocument();
            document.setTitle(title);
            document.setSourceType(sourceType == null || sourceType.isBlank() ? "UPLOAD" : sourceType);
            document.setFileType(resolveFileType(extension));
            document.setFileName(originalName);
            document.setFileUrl(storageProperties.publicPrefix() + "/" + storedName);
            document.setFileSize(file.getSize());
            document.setContentHash(sha256(content));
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
        if (reviewStatus != null && !reviewStatus.isBlank()) {
            wrapper.eq(KnowledgeDocument::getReviewStatus, reviewStatus);
        }
        return documentMapper.selectList(wrapper);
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
            document.setContentHash(sha256(bytes));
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

            insertVectorIndexTask(document.getId(), "INDEX");
            documentIndexingService.processDocument(document.getId());
            return document;
        } catch (Exception exception) {
            throw new BusinessException(500, "文本知识入库失败");
        }
    }

    @Transactional
    public KnowledgeDocument approve(Long documentId, String remark) {
        KnowledgeDocument document = getDocument(documentId);
        String fromStatus = document.getReviewStatus();
        if (ReviewStatus.APPROVED.equals(fromStatus)) {
            return document;
        }

        // 审核通过后才创建向量化任务，保证未审核内容不会进入可检索知识库。
        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setRejectReason(null);
        document.setApprovedAt(LocalDateTime.now());
        document.setVectorStatus(VectorStatus.NOT_INDEXED);
        documentMapper.updateById(document);

        insertAuditRecord(documentId, "APPROVE", fromStatus, ReviewStatus.APPROVED, null, remark);
        insertVectorIndexTask(documentId, "INDEX");
        documentIndexingService.processDocument(documentId);
        return document;
    }

    @Transactional
    public KnowledgeDocument reject(Long documentId, String reason, String remark) {
        KnowledgeDocument document = getDocument(documentId);
        String fromStatus = document.getReviewStatus();
        document.setReviewStatus(ReviewStatus.REJECTED);
        document.setRejectReason(reason);
        document.setVectorStatus(VectorStatus.NOT_INDEXED);
        documentMapper.updateById(document);

        insertAuditRecord(documentId, "REJECT", fromStatus, ReviewStatus.REJECTED, reason, remark);
        return document;
    }

    private KnowledgeDocument getDocument(Long documentId) {
        KnowledgeDocument document = documentMapper.selectById(documentId);
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            throw new BusinessException("知识库文档不存在");
        }
        return document;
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

    private void insertVectorIndexTask(Long documentId, String taskType) {
        VectorIndexTask task = new VectorIndexTask();
        task.setDocumentId(documentId);
        task.setTaskType(taskType);
        task.setTaskStatus("PENDING");
        task.setRetryCount(0);
        vectorIndexTaskMapper.insert(task);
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
}
