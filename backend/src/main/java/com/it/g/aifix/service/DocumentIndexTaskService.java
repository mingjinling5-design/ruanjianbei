package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.entity.TaskAlert;
import com.it.g.aifix.entity.VectorIndexTask;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.mapper.VectorIndexTaskMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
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
    public static final String ALERT_TYPE_MAX_RETRY_EXHAUSTED = "MAX_RETRY_EXHAUSTED";
    public static final String ALERT_SEVERITY_HIGH = "HIGH";
    public static final String ALERT_STATUS_OPEN = "OPEN";
    public static final String ALERT_STATUS_HANDLED = "HANDLED";

    private static final Set<String> CONCURRENT_TASK_TYPES = Set.of(
            TYPE_TEXT_CHUNK_INDEX,
            TYPE_IMAGE_DESCRIBE,
            TYPE_IMAGE_INDEX
    );

    private static final Logger log = LoggerFactory.getLogger(DocumentIndexTaskService.class);
    private static final int DEFAULT_MAX_RETRY = 3;
    private static final int TASK_BATCH_SIZE = 10;
    private static final int MAX_TASK_ERROR_LENGTH = 1000;
    private static final int MAX_ALERT_MESSAGE_LENGTH = 500;

    private final VectorIndexTaskMapper taskMapper;
    private final TaskAlertMapper alertMapper;
    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentImageMapper imageMapper;
    private final DocumentIndexingService documentIndexingService;
    private final Executor taskExecutor;
    private final AtomicBoolean processing = new AtomicBoolean(false);

    public DocumentIndexTaskService(
            VectorIndexTaskMapper taskMapper,
            TaskAlertMapper alertMapper,
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentImageMapper imageMapper,
            DocumentIndexingService documentIndexingService,
            @Qualifier("aifixTaskExecutor") Executor aifixTaskExecutor
    ) {
        this.taskMapper = taskMapper;
        this.alertMapper = alertMapper;
        this.documentMapper = documentMapper;
        this.imageMapper = imageMapper;
        this.documentIndexingService = documentIndexingService;
        this.taskExecutor = aifixTaskExecutor == null ? Runnable::run : aifixTaskExecutor;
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

    public List<TaskAlert> listAlerts(String taskStatus, String severity, String status, LocalDateTime createdAtStart, LocalDateTime createdAtEnd) {
        LambdaQueryWrapper<TaskAlert> wrapper = new LambdaQueryWrapper<TaskAlert>()
                .eq(TaskAlert::getDeleted, 0)
                .eq(taskStatus != null && !taskStatus.isBlank(), TaskAlert::getTaskStatus, taskStatus)
                .eq(severity != null && !severity.isBlank(), TaskAlert::getSeverity, severity)
                .eq(status != null && !status.isBlank(), TaskAlert::getStatus, status)
                .ge(createdAtStart != null, TaskAlert::getCreatedAt, createdAtStart)
                .le(createdAtEnd != null, TaskAlert::getCreatedAt, createdAtEnd)
                .orderByDesc(TaskAlert::getCreatedAt)
                .orderByDesc(TaskAlert::getId);
        return alertMapper.selectList(wrapper);
    }

    @Transactional
    public TaskAlert markAlertHandled(Long alertId) {
        TaskAlert alert = alertMapper.selectById(alertId);
        if (alert == null || valueOrZero(alert.getDeleted()) == 1) {
            throw BusinessException.badRequest("Task alert does not exist");
        }
        if (ALERT_STATUS_HANDLED.equals(alert.getStatus())) {
            return alert;
        }
        alert.setStatus(ALERT_STATUS_HANDLED);
        alert.setHandledAt(LocalDateTime.now());
        alertMapper.updateById(alert);
        return alert;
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
                String taskType = normalizeTaskType(task.getTaskType());
                if (CONCURRENT_TASK_TYPES.contains(taskType)) {
                    processOneAsync(task.getId());
                } else {
                    processOne(task.getId());
                }
            }
        } finally {
            processing.set(false);
        }
    }

    public void processOne(Long taskId) {
        if (!claimTask(taskId)) {
            return;
        }
        executeClaimed(taskId);
    }

    /**
     * 异步认领并执行任务：先原子认领（PENDING/RETRYING -> RUNNING），认领成功后
     * 提交到 aifixTaskExecutor 线程池执行，避免同任务被并发重复执行。
     */
    public void processOneAsync(Long taskId) {
        if (!claimTask(taskId)) {
            return;
        }
        taskExecutor.execute(() -> executeClaimed(taskId));
    }

    private void executeClaimed(Long taskId) {
        VectorIndexTask task = taskMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        try {
            runTask(task);
            markSuccess(task);
        } catch (Exception exception) {
            log.warn(
                    "Document index task {} failed: {}: {}",
                    taskId,
                    exception.getClass().getSimpleName(),
                    formatErrorMessage(exception, MAX_TASK_ERROR_LENGTH)
            );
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
            createMaxRetryAlertIfNeeded(task);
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
        task.setErrorMessage(formatErrorMessage(exception, MAX_TASK_ERROR_LENGTH));
        task.setFinishedAt(LocalDateTime.now());
        taskMapper.updateById(task);
        createMaxRetryAlertIfNeeded(task);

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

    private void createMaxRetryAlertIfNeeded(VectorIndexTask task) {
        if (task == null || task.getId() == null) {
            return;
        }
        int retryCount = valueOrZero(task.getRetryCount());
        int maxRetry = valueOrDefault(task.getMaxRetry(), DEFAULT_MAX_RETRY);
        if (retryCount < maxRetry) {
            return;
        }
        try {
            TaskAlert existing = alertMapper.selectOne(new LambdaQueryWrapper<TaskAlert>()
                    .eq(TaskAlert::getTaskId, task.getId())
                    .eq(TaskAlert::getAlertType, ALERT_TYPE_MAX_RETRY_EXHAUSTED)
                    .last("LIMIT 1"));
            if (existing != null) {
                return;
            }

            TaskAlert alert = new TaskAlert();
            alert.setTaskId(task.getId());
            alert.setTaskStatus(task.getTaskStatus());
            alert.setAlertType(ALERT_TYPE_MAX_RETRY_EXHAUSTED);
            alert.setSeverity(ALERT_SEVERITY_HIGH);
            alert.setStatus(ALERT_STATUS_OPEN);
            alert.setMessage(buildMaxRetryAlertMessage(task));
            alert.setDeleted(0);
            alertMapper.insert(alert);
        } catch (DuplicateKeyException ignored) {
            log.debug("Document index task {} already has max retry alert", task.getId());
        } catch (Exception alertException) {
            log.warn(
                    "Create document index task alert failed for task {}: {}: {}",
                    task.getId(),
                    alertException.getClass().getSimpleName(),
                    formatErrorMessage(alertException, MAX_ALERT_MESSAGE_LENGTH)
            );
        }
    }

    private String buildMaxRetryAlertMessage(VectorIndexTask task) {
        String message = "Task " + task.getId()
                + " reached max_retry=" + valueOrDefault(task.getMaxRetry(), DEFAULT_MAX_RETRY)
                + ", task_type=" + normalizeTaskType(task.getTaskType())
                + ", error=" + nullToFallback(task.getErrorMessage(), "UNKNOWN");
        return truncate(message, MAX_ALERT_MESSAGE_LENGTH);
    }

    private String formatErrorMessage(Exception exception, int maxLength) {
        String raw = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        return truncate(sanitize(raw), maxLength);
    }

    private String sanitize(String value) {
        if (value == null) {
            return null;
        }
        String sanitized = value
                .replaceAll("(?i)bearer\\s+[A-Za-z0-9._\\-]+", "Bearer ***")
                .replaceAll("(?i)(api[-_ ]?key|token|authorization|password|secret)\\s*[:=]\\s*[^\\s,;]+", "$1=***")
                .replaceAll("sk-[A-Za-z0-9._\\-]{8,}", "sk-***")
                .replaceAll("dashscope_[A-Za-z0-9._\\-]{8,}", "dashscope_***");
        return sanitized.strip();
    }

    private String nullToFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
