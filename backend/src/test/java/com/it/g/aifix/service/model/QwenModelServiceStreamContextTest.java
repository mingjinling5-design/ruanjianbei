package com.it.g.aifix.service.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.QwenProperties;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.entity.ChatMessage;
import com.it.g.aifix.entity.ChatSession;
import com.it.g.aifix.mapper.ChatMessageMapper;
import com.it.g.aifix.mapper.ChatSessionMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.PromptTemplateService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class QwenModelServiceStreamContextTest {

    private static final String CONVERSATION_ID = "conv-stream-context";
    private static final String MODEL_NAME = "qwen-test";

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void streamChatPropagatesPrincipalToAsyncStartAndCompleteTurn() throws Exception {
        AtomicReference<Throwable> uncaught = new AtomicReference<>();
        ExecutorService executor = newExecutor(uncaught);
        CopyOnWriteArrayList<ChatMessage> insertedMessages = new CopyOnWriteArrayList<>();

        try {
            assertWorkerThreadHasNoPrincipal(executor);
            ConversationContextService contextService = contextService(42L, insertedMessages);
            TestableQwenModelService service = new TestableQwenModelService(contextService, executor, false);

            UserContextHolder.set(new AuthPrincipal(42L, "stream-user", List.of("user")));
            service.streamChat(CONVERSATION_ID, "诊断电机过热");
            UserContextHolder.clear();

            assertThat(service.awaitCompletion()).isTrue();
            assertThat(service.failure()).isNull();
            assertThat(service.workerThreadId()).isNotNull();
            assertThat(service.workerThreadId()).isNotEqualTo(Thread.currentThread().getId());
            assertThat(insertedMessages)
                    .extracting(ChatMessage::getUserId)
                    .containsExactly(42L, 42L);
            assertThat(insertedMessages)
                    .extracting(ChatMessage::getRole)
                    .containsExactly("user", "assistant");
            assertWorkerThreadHasNoPrincipal(executor);
            assertThat(uncaught.get()).isNull();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void streamChatClearsPrincipalWhenAsyncWorkThrows() throws Exception {
        AtomicReference<Throwable> uncaught = new AtomicReference<>();
        ExecutorService executor = newExecutor(uncaught);
        CopyOnWriteArrayList<ChatMessage> insertedMessages = new CopyOnWriteArrayList<>();

        try {
            assertWorkerThreadHasNoPrincipal(executor);
            ConversationContextService contextService = contextService(77L, insertedMessages);
            TestableQwenModelService service = new TestableQwenModelService(contextService, executor, true);

            UserContextHolder.set(new AuthPrincipal(77L, "stream-error-user", List.of("user")));
            service.streamChat(CONVERSATION_ID, "触发异常路径");
            UserContextHolder.clear();

            assertThat(service.awaitCompletion()).isTrue();
            assertThat(service.failure())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("boom after startTurn");
            assertThat(insertedMessages)
                    .extracting(ChatMessage::getUserId)
                    .containsExactly(77L);
            assertWorkerThreadHasNoPrincipal(executor);
            assertThat(uncaught.get()).isNull();
        } finally {
            executor.shutdownNow();
        }
    }

    private ConversationContextService contextService(Long userId, List<ChatMessage> insertedMessages) {
        ChatSession session = new ChatSession();
        session.setId(1L);
        session.setConversationId(CONVERSATION_ID);
        session.setUserId(userId);
        session.setDeleted(0);

        ChatSessionMapper sessionMapper = mock(ChatSessionMapper.class);
        when(sessionMapper.selectOne(any())).thenReturn(session);
        when(sessionMapper.updateById(any(ChatSession.class))).thenReturn(1);

        ChatMessageMapper messageMapper = mock(ChatMessageMapper.class);
        when(messageMapper.selectList(any())).thenReturn(List.of());
        doAnswer(invocation -> {
            insertedMessages.add(invocation.getArgument(0));
            return 1;
        }).when(messageMapper).insert(any(ChatMessage.class));

        // 模板不存在时 renderOrDefault 会回退到 fallback，这里模拟同样行为。
        PromptTemplateService promptTemplateService = mock(PromptTemplateService.class);
        when(promptTemplateService.renderOrDefault(any(), any(), any()))
                .thenAnswer(invocation -> invocation.getArgument(2));
        return new ConversationContextService(sessionMapper, messageMapper, new ObjectMapper(), promptTemplateService);
    }

    private ExecutorService newExecutor(AtomicReference<Throwable> uncaught) {
        return Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "qwen-stream-context-test");
            thread.setUncaughtExceptionHandler((ignored, throwable) -> uncaught.set(throwable));
            return thread;
        });
    }

    private void assertWorkerThreadHasNoPrincipal(ExecutorService executor) throws Exception {
        Future<Boolean> future = executor.submit(() -> {
            try {
                UserContextHolder.get();
                return false;
            } catch (BusinessException exception) {
                return Integer.valueOf(401).equals(exception.getCode())
                        && "用户未登录".equals(exception.getMessage());
            }
        });
        assertThat(future.get(2, TimeUnit.SECONDS)).isTrue();
    }

    private static class TestableQwenModelService extends QwenModelService {

        private final ConversationContextService contextService;
        private final boolean failAfterStart;
        private final CountDownLatch completed = new CountDownLatch(1);
        private final AtomicReference<Throwable> failure = new AtomicReference<>();
        private final AtomicReference<Long> workerThreadId = new AtomicReference<>();

        TestableQwenModelService(ConversationContextService contextService, Executor streamExecutor, boolean failAfterStart) {
            super(null, qwenProperties(), contextService, new ObjectMapper(), streamExecutor);
            this.contextService = contextService;
            this.failAfterStart = failAfterStart;
        }

        @Override
        protected void doStreamChat(SseEmitter emitter, String conversationId, String prompt, ChatGenerationOptions options) {
            workerThreadId.set(Thread.currentThread().getId());
            try {
                ConversationContextService.ChatTurnContext context = contextService.startTurn(
                        conversationId,
                        prompt,
                        MODEL_NAME,
                        options.effectivePrompt(prompt)
                );
                if (failAfterStart) {
                    throw new IllegalStateException("boom after startTurn");
                }
                contextService.completeTurn(context, "诊断完成", MODEL_NAME, true);
                emitter.complete();
            } catch (Throwable throwable) {
                failure.set(throwable);
                throw throwable;
            } finally {
                completed.countDown();
            }
        }

        boolean awaitCompletion() throws InterruptedException {
            return completed.await(2, TimeUnit.SECONDS);
        }

        Throwable failure() {
            return failure.get();
        }

        Long workerThreadId() {
            return workerThreadId.get();
        }

        private static QwenProperties qwenProperties() {
            return new QwenProperties(
                    "test-api-key",
                    null,
                    MODEL_NAME,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    5,
                    0
            );
        }
    }
}
