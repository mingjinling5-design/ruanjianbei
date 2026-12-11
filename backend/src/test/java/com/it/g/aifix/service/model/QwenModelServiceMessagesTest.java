package com.it.g.aifix.service.model;

import com.alibaba.dashscope.common.Message;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class QwenModelServiceMessagesTest {

    private static final String CONVERSATION_ID = "conv-message-capture";
    private static final String MODEL_NAME = "qwen-test";
    private static final String RAW_PROMPT = "why is the motor overheating?";
    private static final String MODEL_PROMPT = """
            RAG evidence:
            - Check fan and bearing load.

            Question: why is the motor overheating?
            """;

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void chatUsesPreparedModelMessagesWithoutDuplicatingCurrentPrompt() {
        CopyOnWriteArrayList<ChatMessage> insertedMessages = new CopyOnWriteArrayList<>();
        ConversationContextService contextService = contextService(List.of(), insertedMessages);
        CapturingQwenModelService service = new CapturingQwenModelService(contextService, Runnable::run);
        UserContextHolder.set(new AuthPrincipal(100L, "chat-user", List.of("user")));

        String answer = service.chat(CONVERSATION_ID, RAW_PROMPT, new ChatGenerationOptions(MODEL_PROMPT, List.of()));

        assertThat(answer).isEqualTo("fixed chat answer");
        assertThat(countMessagesContaining(service.capturedChatMessages(), RAW_PROMPT)).isEqualTo(1);
        assertThat(service.capturedChatMessages())
                .extracting(Message::getContent)
                .contains(MODEL_PROMPT.strip())
                .doesNotContain(RAW_PROMPT);
        assertThat(insertedMessages)
                .extracting(ChatMessage::getContent)
                .containsExactly(RAW_PROMPT, "fixed chat answer");
    }

    @Test
    void streamChatUsesPreparedModelMessagesWithoutDuplicatingCurrentPrompt() {
        CopyOnWriteArrayList<ChatMessage> insertedMessages = new CopyOnWriteArrayList<>();
        ConversationContextService contextService = contextService(List.of(), insertedMessages);
        CapturingQwenModelService service = new CapturingQwenModelService(contextService, Runnable::run);
        UserContextHolder.set(new AuthPrincipal(100L, "stream-user", List.of("user")));

        service.streamChat(CONVERSATION_ID, RAW_PROMPT, new ChatGenerationOptions(MODEL_PROMPT, List.of()));

        assertThat(countMessagesContaining(service.capturedStreamMessages(), RAW_PROMPT)).isEqualTo(1);
        assertThat(service.capturedStreamMessages())
                .extracting(Message::getContent)
                .contains(MODEL_PROMPT.strip())
                .doesNotContain(RAW_PROMPT);
        assertThat(insertedMessages)
                .extracting(ChatMessage::getContent)
                .containsExactly(RAW_PROMPT, "fixed stream answer");
    }

    @Test
    void chatKeepsHistoricalMessagesWhileUsingRagModelPromptForCurrentTurn() {
        ChatMessage historyUser = historyMessage("user", "previous user question");
        ChatMessage historyAssistant = historyMessage("assistant", "previous assistant answer");
        CopyOnWriteArrayList<ChatMessage> insertedMessages = new CopyOnWriteArrayList<>();
        ConversationContextService contextService = contextService(List.of(historyAssistant, historyUser), insertedMessages);
        CapturingQwenModelService service = new CapturingQwenModelService(contextService, Runnable::run);
        UserContextHolder.set(new AuthPrincipal(100L, "history-user", List.of("user")));

        service.chat(CONVERSATION_ID, RAW_PROMPT, new ChatGenerationOptions(MODEL_PROMPT, List.of()));

        assertThat(service.capturedChatMessages())
                .extracting(Message::getRole)
                .containsExactly("system", "user", "assistant", "user");
        assertThat(service.capturedChatMessages())
                .extracting(Message::getContent)
                .containsExactly(
                        service.capturedChatMessages().get(0).getContent(),
                        "previous user question",
                        "previous assistant answer",
                        MODEL_PROMPT.strip()
                );
        assertThat(countMessagesContaining(service.capturedChatMessages(), RAW_PROMPT)).isEqualTo(1);
        assertThat(insertedMessages.get(0).getContent()).isEqualTo(RAW_PROMPT);
    }

    private ConversationContextService contextService(List<ChatMessage> history, List<ChatMessage> insertedMessages) {
        ChatSession session = new ChatSession();
        session.setId(1L);
        session.setConversationId(CONVERSATION_ID);
        session.setUserId(100L);
        session.setDeleted(0);

        ChatSessionMapper sessionMapper = mock(ChatSessionMapper.class);
        when(sessionMapper.selectOne(any())).thenReturn(session);
        when(sessionMapper.updateById(any(ChatSession.class))).thenReturn(1);

        ChatMessageMapper messageMapper = mock(ChatMessageMapper.class);
        when(messageMapper.selectList(any())).thenAnswer(ignored -> new ArrayList<>(history));
        doAnswer(invocation -> {
            insertedMessages.add(invocation.getArgument(0));
            return 1;
        }).when(messageMapper).insert(any(ChatMessage.class));

        // 模板不存在时 renderOrDefault 会回退到 fallback，这里模拟同样行为，
        // 否则 ConversationContextService 会拿到 null 并在 Map.of 处抛 NPE。
        PromptTemplateService promptTemplateService = mock(PromptTemplateService.class);
        when(promptTemplateService.renderOrDefault(any(), any(), any()))
                .thenAnswer(invocation -> invocation.getArgument(2));
        return new ConversationContextService(sessionMapper, messageMapper, new ObjectMapper(), promptTemplateService);
    }

    private ChatMessage historyMessage(String role, String content) {
        ChatMessage message = new ChatMessage();
        message.setConversationId(CONVERSATION_ID);
        message.setUserId(100L);
        message.setRole(role);
        message.setContent(content);
        message.setDeleted(0);
        message.setCreatedAt(LocalDateTime.now());
        return message;
    }

    private int countMessagesContaining(List<Message> messages, String text) {
        int count = 0;
        for (Message message : messages) {
            if (message.getContent() != null && message.getContent().contains(text)) {
                count++;
            }
        }
        return count;
    }

    private static class CapturingQwenModelService extends QwenModelService {

        private final AtomicReference<List<Message>> chatMessages = new AtomicReference<>(List.of());
        private final AtomicReference<List<Message>> streamMessages = new AtomicReference<>(List.of());

        CapturingQwenModelService(ConversationContextService contextService, Executor streamExecutor) {
            super(null, qwenProperties(), contextService, new ObjectMapper(), streamExecutor);
        }

        @Override
        protected String executeChat(String prompt, List<Message> messages, List<String> imageUrls) {
            chatMessages.set(copyMessages(messages));
            return "fixed chat answer";
        }

        @Override
        protected void streamModelResponse(String model, List<Message> messages, List<String> imageUrls, Consumer<String> chunkConsumer) {
            streamMessages.set(copyMessages(messages));
            chunkConsumer.accept("fixed stream answer");
        }

        List<Message> capturedChatMessages() {
            return chatMessages.get();
        }

        List<Message> capturedStreamMessages() {
            return streamMessages.get();
        }

        private List<Message> copyMessages(List<Message> messages) {
            return new ArrayList<>(messages);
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
