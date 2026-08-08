package com.it.g.aifix.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.entity.TaskAlert;
import com.it.g.aifix.entity.VectorIndexTask;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.mapper.VectorIndexTaskMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentIndexTaskServiceTest {

    @Test
    void processOneCreatesAlertWhenFailureReachesMaxRetryAndSanitizesMessage() {
        Fixture fixture = new Fixture();
        VectorIndexTask pendingTask = task(DocumentIndexTaskService.STATUS_PENDING, 2, 3);
        VectorIndexTask runningTask = task(DocumentIndexTaskService.STATUS_RUNNING, 3, 3);
        when(fixture.taskMapper.selectById(1L)).thenReturn(pendingTask, runningTask);
        when(fixture.taskMapper.update(isNull(), any())).thenReturn(1);
        when(fixture.alertMapper.selectOne(any())).thenReturn(null);
        fixture.indexingService.failureMessage = "Authorization: Bearer abc.def token=raw-token api_key=sk-1234567890abcdef";

        Logger logger = (Logger) LoggerFactory.getLogger(DocumentIndexTaskService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            fixture.service.processOne(1L);
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }

        assertThat(runningTask.getTaskStatus()).isEqualTo(DocumentIndexTaskService.STATUS_FAILED);
        assertThat(runningTask.getErrorMessage()).contains("Authorization=***");
        assertThat(runningTask.getErrorMessage()).contains("token=***");
        assertThat(runningTask.getErrorMessage()).doesNotContain("raw-token");
        assertThat(runningTask.getErrorMessage()).doesNotContain("sk-1234567890abcdef");

        ArgumentCaptor<TaskAlert> alertCaptor = ArgumentCaptor.forClass(TaskAlert.class);
        verify(fixture.alertMapper).insert(alertCaptor.capture());
        TaskAlert alert = alertCaptor.getValue();
        assertThat(alert.getTaskId()).isEqualTo(1L);
        assertThat(alert.getTaskStatus()).isEqualTo(DocumentIndexTaskService.STATUS_FAILED);
        assertThat(alert.getAlertType()).isEqualTo(DocumentIndexTaskService.ALERT_TYPE_MAX_RETRY_EXHAUSTED);
        assertThat(alert.getSeverity()).isEqualTo(DocumentIndexTaskService.ALERT_SEVERITY_HIGH);
        assertThat(alert.getStatus()).isEqualTo(DocumentIndexTaskService.ALERT_STATUS_OPEN);
        assertThat(alert.getMessage()).contains("max_retry=3");
        assertThat(alert.getMessage()).doesNotContain("raw-token");
        assertThat(alert.getMessage().length()).isLessThanOrEqualTo(500);

        String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (left, right) -> left + "\n" + right);
        assertThat(logs).contains("Authorization=***");
        assertThat(logs).contains("token=***");
        assertThat(logs).doesNotContain("raw-token");
        assertThat(logs).doesNotContain("sk-1234567890abcdef");
    }

    @Test
    void processOneDoesNotInsertDuplicateMaxRetryAlert() {
        Fixture fixture = new Fixture();
        VectorIndexTask pendingTask = task(DocumentIndexTaskService.STATUS_PENDING, 2, 3);
        VectorIndexTask runningTask = task(DocumentIndexTaskService.STATUS_RUNNING, 3, 3);
        TaskAlert existing = new TaskAlert();
        existing.setId(99L);
        existing.setTaskId(1L);
        existing.setAlertType(DocumentIndexTaskService.ALERT_TYPE_MAX_RETRY_EXHAUSTED);
        when(fixture.taskMapper.selectById(1L)).thenReturn(pendingTask, runningTask);
        when(fixture.taskMapper.update(isNull(), any())).thenReturn(1);
        when(fixture.alertMapper.selectOne(any())).thenReturn(existing);
        fixture.indexingService.failureMessage = "failed again";

        fixture.service.processOne(1L);

        verify(fixture.alertMapper, never()).insert(any(TaskAlert.class));
    }

    @Test
    void dispatchPendingTasksSubmitsOnlyConcurrentTypesToExecutor() {
        AtomicInteger submitted = new AtomicInteger();
        Executor executor = runnable -> {
            submitted.incrementAndGet();
            runnable.run();
        };
        Fixture fixture = new Fixture(executor);
        VectorIndexTask describePending = task(1L, DocumentIndexTaskService.TYPE_IMAGE_DESCRIBE,
                DocumentIndexTaskService.STATUS_PENDING, 0, 3);
        VectorIndexTask parsePending = task(2L, DocumentIndexTaskService.TYPE_DOCUMENT_PARSE,
                DocumentIndexTaskService.STATUS_PENDING, 0, 3);
        when(fixture.taskMapper.selectList(any())).thenReturn(List.of(describePending, parsePending));
        when(fixture.taskMapper.selectById(1L)).thenReturn(
                task(1L, DocumentIndexTaskService.TYPE_IMAGE_DESCRIBE, DocumentIndexTaskService.STATUS_PENDING, 0, 3),
                task(1L, DocumentIndexTaskService.TYPE_IMAGE_DESCRIBE, DocumentIndexTaskService.STATUS_RUNNING, 1, 3));
        when(fixture.taskMapper.selectById(2L)).thenReturn(
                task(2L, DocumentIndexTaskService.TYPE_DOCUMENT_PARSE, DocumentIndexTaskService.STATUS_PENDING, 0, 3),
                task(2L, DocumentIndexTaskService.TYPE_DOCUMENT_PARSE, DocumentIndexTaskService.STATUS_RUNNING, 1, 3));
        when(fixture.taskMapper.update(isNull(), any())).thenReturn(1);

        fixture.service.dispatchPendingTasks();

        assertThat(submitted.get()).isEqualTo(1);
        verify(fixture.taskMapper, times(2)).update(isNull(), any());
        verify(fixture.taskMapper, times(2)).updateById(any(VectorIndexTask.class));
    }

    @Test
    void processOneAsyncSkipsExecutionWhenClaimFails() {
        AtomicInteger submitted = new AtomicInteger();
        Executor executor = runnable -> {
            submitted.incrementAndGet();
            runnable.run();
        };
        Fixture fixture = new Fixture(executor);
        when(fixture.taskMapper.selectById(1L)).thenReturn(task(DocumentIndexTaskService.STATUS_PENDING, 0, 3));
        when(fixture.taskMapper.update(isNull(), any())).thenReturn(0);

        fixture.service.processOneAsync(1L);

        assertThat(submitted.get()).isZero();
        verify(fixture.taskMapper, never()).updateById(any(VectorIndexTask.class));
    }

    private VectorIndexTask task(String status, int retryCount, int maxRetry) {
        return task(1L, DocumentIndexTaskService.TYPE_TEXT_CHUNK_INDEX, status, retryCount, maxRetry);
    }

    private VectorIndexTask task(Long id, String type, String status, int retryCount, int maxRetry) {
        VectorIndexTask task = new VectorIndexTask();
        task.setId(id);
        task.setDocumentId(10L);
        task.setTaskType(type);
        task.setTaskStatus(status);
        task.setRetryCount(retryCount);
        task.setMaxRetry(maxRetry);
        return task;
    }

    private static class Fixture {
        private final VectorIndexTaskMapper taskMapper = mock(VectorIndexTaskMapper.class);
        private final TaskAlertMapper alertMapper = mock(TaskAlertMapper.class);
        private final KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        private final KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        private final FailingDocumentIndexingService indexingService = new FailingDocumentIndexingService();
        private final DocumentIndexTaskService service;

        private Fixture() {
            this(Runnable::run);
        }

        private Fixture(Executor executor) {
            this.service = new DocumentIndexTaskService(
                    taskMapper,
                    alertMapper,
                    documentMapper,
                    imageMapper,
                    indexingService,
                    executor
            );
        }
    }

    private static class FailingDocumentIndexingService extends DocumentIndexingService {
        private String failureMessage = "failed";

        private FailingDocumentIndexingService() {
            super(
                    mock(KnowledgeDocumentMapper.class),
                    mock(KnowledgeDocumentChunkMapper.class),
                    mock(KnowledgeDocumentImageMapper.class),
                    null,
                    null,
                    null,
                    new StorageProperties("target/test-uploads", "/files"),
                    List.of(),
                    List.of(),
                    new ObjectMapper()
            );
        }

        @Override
        public void indexTextChunks(Long documentId) {
            throw new RuntimeException(failureMessage);
        }
    }
}