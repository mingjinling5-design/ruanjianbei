package com.it.g.aifix.service.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.entity.ChatMessage;
import com.it.g.aifix.entity.ChatSession;
import com.it.g.aifix.mapper.ChatMessageMapper;
import com.it.g.aifix.mapper.ChatSessionMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OpenAiCompatModelServiceTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void chatParsesOpenAiResponseCorrectly() throws Exception {
        String responseBody = """
                {"id":"chatcmpl-123","object":"chat.completion","choices":[{"index":0,"message":{"role":"assistant","content":"电机过热可能由负载过大引起"},"finish_reason":"stop"}]}
                """;
        HttpServer server = startServer(responseBody);
        try {
            OpenAiCompatModelService service = createService(server);
            UserContextHolder.set(new AuthPrincipal(1L, "user", List.of("user")));

            String answer = service.chat("conv-test-1", "电机过热怎么办");

            assertThat(answer).isEqualTo("电机过热可能由负载过大引起");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void chatStripsThinkTagsFromReasoningModelResponse() throws Exception {
        String responseBody = """
                {"id":"chatcmpl-456","object":"chat.completion","choices":[{"index":0,"message":{"role":"assistant","content":"<think>\\n用户询问电机过热问题，我需要分析可能的原因。\\n</think>\\n电机过热可能由负载过大引起"},"finish_reason":"stop"}]}
                """;
        HttpServer server = startServer(responseBody);
        try {
            OpenAiCompatModelService service = createService(server);
            UserContextHolder.set(new AuthPrincipal(1L, "user", List.of("user")));

            String answer = service.chat("conv-test-think", "电机过热怎么办");

            assertThat(answer).isEqualTo("电机过热可能由负载过大引起");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void chatThrowsOnHttpError() throws Exception {
        HttpServer server = startServerError(500, "{\"error\":\"internal\"}");
        try {
            OpenAiCompatModelService service = createService(server);
            UserContextHolder.set(new AuthPrincipal(1L, "user", List.of("user")));

            assertThatThrownBy(() -> service.chat("conv-err", "test"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("HTTP 500");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void chatThrowsWhenApiKeyMissing() {
        AiProperties props = new AiProperties(
                "mimo",
                new AiProperties.Capability("mimo", null, null, null, null),
                null, null, null, null, null, null,
                new AiProperties.Providers(null, null, null, null)
        );
        ConversationContextService ctxService = mockContextService();
        OpenAiCompatModelService service = new OpenAiCompatModelService(
                props, ctxService, OBJECT_MAPPER, null, Runnable::run);
        UserContextHolder.set(new AuthPrincipal(1L, "user", List.of("user")));

        assertThatThrownBy(() -> service.chat("conv-nokey", "test"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("MIMO_API_KEY");
    }

    @Test
    void chatThrowsWhenImageUrlsProvided() throws Exception {
        String responseBody = """
                {"id":"chatcmpl-789","object":"chat.completion","choices":[{"index":0,"message":{"role":"assistant","content":"ok"},"finish_reason":"stop"}]}
                """;
        HttpServer server = startServer(responseBody);
        try {
            OpenAiCompatModelService service = createService(server);
            UserContextHolder.set(new AuthPrincipal(1L, "user", List.of("user")));
            ChatGenerationOptions options = new ChatGenerationOptions(null, List.of(), null, List.of("http://example.com/img.png"));

            assertThatThrownBy(() -> service.chat("conv-img", "test", options))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("不支持图片");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void stripThinkTagsHandlesNestedAndMultiLine() {
        OpenAiCompatModelService service = createMinimalService();

        assertThat(service.stripThinkTags("<think>思考过程</think>实际回答"))
                .isEqualTo("实际回答");

        assertThat(service.stripThinkTags("<think>\\n多行\\n思考\\n</think>\\n实际回答"))
                .isEqualTo("\\n实际回答");

        assertThat(service.stripThinkTags("没有思考标签的回答"))
                .isEqualTo("没有思考标签的回答");

        assertThat(service.stripThinkTags(null)).isNull();
    }

    @Test
    void thinkTagFilterHandlesPartialChunks() {
        StringBuilder output = new StringBuilder();
        OpenAiCompatModelService.ThinkTagFilter filter = new OpenAiCompatModelService.ThinkTagFilter(output::append);

        filter.push("你好");
        filter.push("<think>");
        filter.push("思考中");
        filter.push("</think>");
        filter.push("世界");
        filter.flush();

        assertThat(output.toString()).isEqualTo("你好世界");
    }

    @Test
    void thinkTagFilterHandlesPartialOpenTag() {
        StringBuilder output = new StringBuilder();
        OpenAiCompatModelService.ThinkTagFilter filter = new OpenAiCompatModelService.ThinkTagFilter(output::append);

        filter.push("你好<");
        filter.push("th");
        filter.push("ink>思考</think>");
        filter.push("世界");
        filter.flush();

        assertThat(output.toString()).isEqualTo("你好世界");
    }

    private OpenAiCompatModelService createService(HttpServer server) {
        AiProperties props = buildProperties(server.getAddress().getPort());
        ConversationContextService ctxService = mockContextService();
        return new OpenAiCompatModelService(props, ctxService, OBJECT_MAPPER, null, Runnable::run);
    }

    private OpenAiCompatModelService createMinimalService() {
        AiProperties props = buildProperties(0);
        ConversationContextService ctxService = mockContextService();
        return new OpenAiCompatModelService(props, ctxService, OBJECT_MAPPER, null, Runnable::run);
    }

    private AiProperties buildProperties(int port) {
        String baseUrl = port > 0 ? "http://localhost:" + port : "http://localhost:1";
        AiProperties.MiMoProvider mimo = new AiProperties.MiMoProvider(
                "test-api-key", baseUrl, "mimo-v2.5-pro", 10, 0);
        return new AiProperties(
                "mimo",
                new AiProperties.Capability("mimo", null, null, null, null),
                null, null, null, null, null, null,
                new AiProperties.Providers(null, mimo, null, null)
        );
    }

    private ConversationContextService mockContextService() {
        ChatSessionMapper sessionMapper = mock(ChatSessionMapper.class);
        ChatMessageMapper messageMapper = mock(ChatMessageMapper.class);
        when(sessionMapper.selectOne(any())).thenAnswer(invocation -> {
            ChatSession session = new ChatSession();
            session.setConversationId("conv-test-1");
            session.setUserId(1L);
            session.setDeleted(0);
            session.setCreatedAt(LocalDateTime.now());
            session.setUpdatedAt(LocalDateTime.now());
            return session;
        });
        when(messageMapper.insert(any(ChatMessage.class))).thenReturn(1);
        when(sessionMapper.updateById(any(ChatSession.class))).thenReturn(1);
        return new ConversationContextService(sessionMapper, messageMapper, OBJECT_MAPPER, null);
    }

    private HttpServer startServer(String responseBody) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response);
            }
        });
        server.setExecutor(Executors.newSingleThreadExecutor());
        server.start();
        return server;
    }

    private HttpServer startServerError(int statusCode, String body) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            byte[] response = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(statusCode, response.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response);
            }
        });
        server.setExecutor(Executors.newSingleThreadExecutor());
        server.start();
        return server;
    }
}
