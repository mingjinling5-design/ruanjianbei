package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.VectorIndexTask;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.VectorIndexTaskMapper;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class DocumentIndexingService {

    private static final int CHUNK_SIZE = 800;
    private static final int CHUNK_OVERLAP = 120;

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;
    private final VectorIndexTaskMapper vectorIndexTaskMapper;
    private final VectorStoreService vectorStoreService;
    private final StorageProperties storageProperties;

    public DocumentIndexingService(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            VectorIndexTaskMapper vectorIndexTaskMapper,
            VectorStoreService vectorStoreService,
            StorageProperties storageProperties
    ) {
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.vectorIndexTaskMapper = vectorIndexTaskMapper;
        this.vectorStoreService = vectorStoreService;
        this.storageProperties = storageProperties;
    }

    @Transactional
    public void processDocument(Long documentId) {
        VectorIndexTask task = latestTask(documentId);
        try {
            if (task != null) {
                task.setTaskStatus("RUNNING");
                task.setStartedAt(LocalDateTime.now());
                vectorIndexTaskMapper.updateById(task);
            }

            KnowledgeDocument document = documentMapper.selectById(documentId);
            if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
                throw new BusinessException("知识库文档不存在");
            }
            if (!ReviewStatus.APPROVED.equals(document.getReviewStatus())) {
                throw new BusinessException("未审核通过的文档不能入库检索");
            }

            document.setParseStatus("PARSING");
            document.setVectorStatus(VectorStatus.INDEXING);
            documentMapper.updateById(document);

            chunkMapper.delete(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                    .eq(KnowledgeDocumentChunk::getDocumentId, documentId));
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
            vectorStoreService.upsertChunks(documentId);

            if (task != null) {
                task.setTaskStatus("SUCCESS");
                task.setFinishedAt(LocalDateTime.now());
                vectorIndexTaskMapper.updateById(task);
            }
        } catch (Exception exception) {
            markFailed(documentId, task, exception.getMessage());
        }
    }

    private VectorIndexTask latestTask(Long documentId) {
        return vectorIndexTaskMapper.selectList(new LambdaQueryWrapper<VectorIndexTask>()
                        .eq(VectorIndexTask::getDocumentId, documentId)
                        .orderByDesc(VectorIndexTask::getId))
                .stream()
                .findFirst()
                .orElse(null);
    }

    private String extractText(KnowledgeDocument document) throws Exception {
        if ("TXT".equals(document.getFileType())) {
            Path path = resolveStoredPath(document.getFileUrl());
            if (Files.exists(path)) {
                return Files.readString(path, StandardCharsets.UTF_8);
            }
        }
        return "标题：" + document.getTitle()
                + "\n文件名：" + document.getFileName()
                + "\n文件类型：" + document.getFileType()
                + "\n说明：当前已建立元数据索引，PDF/Word/图片全文解析待接入专用解析器或OCR服务。";
    }

    private Path resolveStoredPath(String fileUrl) {
        String publicPrefix = storageProperties.publicPrefix();
        String fileName = fileUrl == null ? "" : fileUrl.replaceFirst("^" + publicPrefix + "/?", "");
        return Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize().resolve(fileName).normalize();
    }

    private List<String> splitText(String text) {
        String normalized = text == null ? "" : text.strip();
        if (normalized.isBlank()) {
            throw new BusinessException("文档内容为空，无法分块");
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

    private void markFailed(Long documentId, VectorIndexTask task, String message) {
        KnowledgeDocument document = documentMapper.selectById(documentId);
        if (document != null) {
            document.setParseStatus("PARSE_FAILED");
            document.setVectorStatus(VectorStatus.FAILED);
            documentMapper.updateById(document);
        }
        if (task != null) {
            task.setTaskStatus("FAILED");
            task.setErrorMessage(message == null ? "文档入库失败" : message);
            task.setFinishedAt(LocalDateTime.now());
            vectorIndexTaskMapper.updateById(task);
        }
    }
}
