package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.entity.VectorIndexTask;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.VectorIndexTaskMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class DocumentIndexTaskService {

    public static final String TYPE_DOCUMENT_PARSE = "DOCUMENT_PARSE";
    public static final String TYPE_TEXT_CHUNK_INDEX = "TEXT_CHUNK_INDEX";
    public static final String TYPE_IMAGE_EXTRACT = "IMAGE_EXTRACT";
    public static final String TYPE_IMAGE_DESCRIBE = "IMAGE_DESCRIBE";
    public static final String TYPE_IMAGE_INDEX = "IMAGE_INDEX";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_RETRYING = "RETRYING";

    private static final Logger log = LoggerFactory.getLogger(DocumentIndexTaskService.class);
    private static final int DEFAULT_MAX_RETRY = 3;
    private static final int TASK_BATCH_SIZE = 10;

    private final VectorIndexTaskMapper taskMapper;
    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentImageMapper imageMapper;
    private final DocumentIndexingService documentIndexingService;
    private final AtomicBoolean processing = new AtomicBoolean(false);

    public DocumentIndexTaskService(
            VectorIndexTaskMapper taskMapper,
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentImageMapper imageMapper,
            DocumentIndexingService documentIndexingService
    ) {
        this.taskMapper = taskMapper;
        this.documentMapper = documentMapper;
        this.imageMapper = imageMapper;
        this.documentIndexingService = documentIndexingService;
    }

    @Transactional
    public VectorIndexTask createDocumentParseTask(Long documentId) {
        return createTask(documentId, null, TYPE_DOCUMENT_PARSE);
    }

    @Transactional
    public VectorIndexTask createTask(Long documentId, Long imageId, String taskType) {
        VectorIndexTask task = new VectorIndexTask();
        task.setDocumentId(documentId);
        task.setImageId(imageId);
        task.setTaskType(taskType);
        task.setTaskStatus(STATUS_PENDING);
        task.setRetryCount(0);
        task.setMaxRetry(DEFAULT_MAX_RETRY);
        taskMapper.insert(task);
        return task;
    }

    public List<VectorIndexTask> list(Long documentId, String status) {
        LambdaQueryWrapper<VectorIndexTask> wrapper = new LambdaQueryWrapper<VectorIndexTask>()
                .eq(documentId != null, VectorIndexTask::getDocumentId, documentId)
                .eq(status != null && !status.isBlank(), VectorIndexTask::getTaskStatus, status)
                .orderByDesc(VectorIndexTask::getId);
        return taskMapper.selectList(wrapper);
    }

    @Transactional
    public VectorIndexTask retryTask(Long taskId) {
        VectorIndexTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw BusinessException.badRequest("Vector index task does not exist");
        }
        if (!STATUS_FAILED.equals(task.getTaskStatus())) {
            throw BusinessException.badRequest("Only FAILED tasks can be retried manually");
        }
        int retryCount = valueOrZero(task.getRetryCount());
        int maxRetry = valueOrDefault(task.getMaxRetry(), DEFAULT_MAX_RETRY);
        if (retryCount >= maxRetry) {
            throw BusinessException.badRequest("Task retry count has reached max_retry");
        }
        task.setTaskStatus(STATUS_RETRYING);
        task.setErrorMessage(null);
        task.setStartedAt(null);
        task.setFinishedAt(null);
        taskMapper.updateById(task);
        return task;
    }

    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void dispatchOnStartup() {
        dispatchPendingTasks();
    }

    @Scheduled(initialDelay = 10_000L, fixedDelay = 15_000L)
    public void dispatchPendingTasks() {
        if (!processing.compareAndSet(false, true)) {
            return;
        }
        try {
            List<VectorIndexTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<VectorIndexTask>()
                    .in(VectorIndexTask::getTaskStatus, List.of(STATUS_PENDING, STATUS_RETRYING))
                    .orderByAsc(VectorIndexTask::getId)
                    .last("LIMIT " + TASK_BATCH_SIZE));
            for (VectorIndexTask task : tasks) {
                processOne(task.getId());
            }
        } finally {
            processing.set(false);
        }
    }

    public void processOne(Long taskId) {
        if (!claimTask(taskId)) {
            return;
        }
        VectorIndexTask task = taskMapper.selectById(taskId);
        try {
            runTask(task);
            markSuccess(task);
        } catch (Exception exception) {
            log.warn("Document index task {} failed", taskId, exception);
            markFailed(task, exception);
        }
    }

    private void runTask(VectorIndexTask task) throws Exception {
        String taskType = normalizeTaskType(task.getTaskType());
        switch (taskType) {
            case TYPE_DOCUMENT_PARSE -> {
                documentIndexingService.parseDocument(task.getDocumentId());
                createTask(task.getDocumentId(), null, TYPE_TEXT_CHUNK_INDEX);
                createTask(task.getDocumentId(), null, TYPE_IMAGE_EXTRACT);
            }
            case TYPE_TEXT_CHUNK_INDEX -> documentIndexingService.indexTextChunks(task.getDocumentId());
            case TYPE_IMAGE_EXTRACT -> {
                List<Long> imageIds = documentIndexingService.extractImages(task.getDocumentId());
                for (Long imageId : imageIds) {
                    createTask(task.getDocumentId(), imageId, TYPE_IMAGE_DESCRIBE);
                }
            }
            case TYPE_IMAGE_DESCRIBE -> {
                documentIndexingService.describeImage(task.getImageId());
                createTask(task.getDocumentId(), task.getImageId(), TYPE_IMAGE_INDEX);
            }
            case TYPE_IMAGE_INDEX -> documentIndexingService.indexImage(task.getImageId());
            default -> throw new BusinessException("Unsupported document index task type: " + task.getTaskType());
        }
    }

    private boolean claimTask(Long taskId) {
        VectorIndexTask task = taskMapper.selectById(taskId);
        if (task == null || (!STATUS_PENDING.equals(task.getTaskStatus()) && !STATUS_RETRYING.equals(task.getTaskStatus()))) {
            return false;
        }
        int retryCount = valueOrZero(task.getRetryCount());
        int maxRetry = valueOrDefault(task.getMaxRetry(), DEFAULT_MAX_RETRY);
        if (retryCount >= maxRetry) {
            task.setTaskStatus(STATUS_FAILED);
            task.setErrorMessage("Task retry count has reached max_retry");
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
            return false;
        }

        UpdateWrapper<VectorIndexTask> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", taskId)
                .in("task_status", List.of(STATUS_PENDING, STATUS_RETRYING))
                .set("task_status", STATUS_RUNNING)
                .set("started_at", LocalDateTime.now())
                .set("finished_at", null)
                .set("error_message", null)
                .setSql("retry_count = retry_count + 1");
        return taskMapper.update(null, wrapper) == 1;
    }

    private void markSuccess(VectorIndexTask task) {
        task.setTaskStatus(STATUS_SUCCESS);
        task.setErrorMessage(null);
        task.setFinishedAt(LocalDateTime.now());
        taskMapper.updateById(task);
    }

    private void markFailed(VectorIndexTask task, Exception exception) {
        task.setTaskStatus(STATUS_FAILED);
        task.setErrorMessage(truncate(exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage(), 1000));
        task.setFinishedAt(LocalDateTime.now());
        taskMapper.updateById(task);

        String taskType = normalizeTaskType(task.getTaskType());
        if (TYPE_DOCUMENT_PARSE.equals(taskType)) {
            KnowledgeDocument document = documentMapper.selectById(task.getDocumentId());
            if (document != null) {
                document.setParseStatus("PARSE_FAILED");
                document.setVectorStatus(VectorStatus.FAILED);
                documentMapper.updateById(document);
            }
        } else if (TYPE_TEXT_CHUNK_INDEX.equals(taskType)) {
            KnowledgeDocument document = documentMapper.selectById(task.getDocumentId());
            if (document != null) {
                document.setVectorStatus(VectorStatus.FAILED);
                documentMapper.updateById(document);
            }
        } else if (TYPE_IMAGE_DESCRIBE.equals(taskType) || TYPE_IMAGE_INDEX.equals(taskType)) {
            KnowledgeDocumentImage image = imageMapper.selectById(task.getImageId());
            if (image != null) {
                image.setErrorMessage(task.getErrorMessage());
                imageMapper.updateById(image);
            }
        }
    }

    private String normalizeTaskType(String taskType) {
        if ("INDEX".equals(taskType) || "REINDEX".equals(taskType)) {
            return TYPE_DOCUMENT_PARSE;
        }
        return taskType;
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private int valueOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
