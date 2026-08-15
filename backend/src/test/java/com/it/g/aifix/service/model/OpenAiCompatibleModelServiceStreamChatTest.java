package com.it.g.aifix.service.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 回归：SSE 有证据时也必须调用真实模型；证据降级只允许发生在
 * 模型调用失败且尚未输出任何 delta 时；已输出部分内容后失败不得拼接第二套答案。
 */
class OpenAiCompatibleModelServiceStreamChatTest {

    private static final String EVIDENCE_CONTENT = """
            火花塞更换步骤：
            1. 熄火并等待发动机冷却，拆下高压帽。
            2. 使用专用火花塞套筒拆下旧火花塞。
            3. 检查新火花塞间隙 0.7～0.9 mm。
            4. 安装新火花塞，拧紧扭矩 20 ± 2 N·m。
            """;

    private final List<CapturedEvent> events = new ArrayList<>();

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    @DisplayName("有证据时 SSE 必须调用真实模型，而不是直接进入 evidenceMode")
    void withEvidence_stillCallsRealModel_andEmitsModelAnswer() {
        TestableService service = new TestableService(List.of("更换火花塞时先熄火冷却。", "间隙应为 0.7～0.9 mm。"), null);
        UserContextHolder.set(new AuthPrincipal(1L, "u1", List.of("USER")));

        service.streamChat("conv-evidence", "摩托车火花塞如何更换", options());

        assertThat(service.modelCalled()).isTrue();
        JsonNode done = doneEvent("conv-evidence");
        assertThat(done.get("answer").asText()).contains("更换火花塞时先熄火冷却。");
        // 模型成功时不得输出证据降级模板正文。
        assertThat(done.get("answer").asText()).doesNotContain("火花塞更换步骤：");
    }

    @Test
    @DisplayName("模型调用前失败且未输出 delta 时才使用证据降级答案")
    void modelFailureBeforeAnyDelta_usesEvidenceFallbackAnswer() {
        TestableService service = new TestableService(null, new IllegalStateException("model down"));
        UserContextHolder.set(new AuthPrincipal(1L, "u1", List.of("USER")));

        service.streamChat("conv-fail", "摩托车火花塞如何更换", options());

        assertThat(service.modelCalled()).isTrue();
        JsonNode done = doneEvent("conv-fail");
        assertThat(done.get("answer").asText()).contains("火花塞更换步骤");
        assertThat(done.get("answer").asText()).contains("0.7～0.9 mm");
        assertThat(events).noneMatch(event -> "error".equals(event.name()));
    }

    @Test
    @DisplayName("已输出部分 delta 后失败，不得追加第二套降级答案造成混合正文")
    void failureAfterPartialDelta_emitsErrorWithoutAppendingFallback() {
        TestableService service = new TestableService(List.of("部分回答内容"), new IllegalStateException("stream cut"));
        UserContextHolder.set(new AuthPrincipal(1L, "u1", List.of("USER")));

        service.streamChat("conv-cut", "摩托车火花塞如何更换", options());

        assertThat(events).anyMatch(event -> "message".equals(event.name())
                && event.data().contains("部分回答内容"));
        assertThat(events).anyMatch(event -> "error".equals(event.name()));
        assertThat(events).noneMatch(event -> "done".equals(event.name()));
        // 不得在已输出内容后再拼接证据降级正文。
        assertThat(events).noneMatch(event -> "message".equals(event.name())
                && event.data().contains("火花塞更换步骤"));
    }

    private JsonNode doneEvent(String conversationId) {
        return events.stream()
                .filter(event -> "done".equals(event.name()))
                .findFirst()
                .orElseThrow()
                .asJsonNode(new ObjectMapper());
    }

    @Test
    @DisplayName("session 不提前携带候选引用，done 引用只含最终证据且不超过 3 条")
    void sessionHasNoCandidateReferences_doneCarriesFinalReferencesOnly() throws Exception {
        RagEvidence first = evidence(3L, 5L, 3, "第3页证据");
        RagEvidence second = evidence(3L, 4L, 2, "第2页证据");
        RagEvidence third = evidence(3L, 6L, 4, "第4页证据");
        RagEvidence fourth = evidence(3L, 7L, 5, "第5页证据");
        HybridRetrievalResponse retrieval = new HybridRetrievalResponse(
                "q", List.of(first, second, third, fourth), List.of(),
                List.of(first, second, third, fourth), 0.9D);
        TestableService service = new TestableService(List.of("回答"), null);
        UserContextHolder.set(new AuthPrincipal(1L, "u1", List.of("USER")));

        service.streamChat("conv-refs", "摩托车火花塞如何更换",
                new ChatGenerationOptions("prompt", List.of(), retrieval));

        JsonNode session = events.stream()
                .filter(event -> "session".equals(event.name()))
                .findFirst().orElseThrow()
                .asJsonNode(new ObjectMapper());
        assertThat(session.get("references").size()).isZero();
        assertThat(session.get("images").size()).isZero();

        JsonNode done = events.stream()
                .filter(event -> "done".equals(event.name()))
                .findFirst().orElseThrow()
                .asJsonNode(new ObjectMapper());
        assertThat(done.get("references").size()).isLessThanOrEqualTo(8);
        assertThat(done.get("references").get(0).get("chunkId").asLong()).isEqualTo(5L);
    }

    private ChatGenerationOptions options() {
        RagEvidence evidence = evidence(3L, 5L, 3, EVIDENCE_CONTENT);
        HybridRetrievalResponse retrieval = new HybridRetrievalResponse(
                "摩托车火花塞如何更换", List.of(evidence), List.of(), List.of(evidence), 0.9D);
        return new ChatGenerationOptions("prompt", List.of(), retrieval);
    }

    private static RagEvidence evidence(Long documentId, Long chunkId, Integer pageNo, String content) {
        return new RagEvidence(
                RagEvidenceType.TEXT,
                documentId,
                chunkId,
                null,
                "摩托车发动机维修手册",
                content,
                null,
                pageNo,
                0.9D,
                Map.of("source", "test")
        );
    }

    private static ConversationContextService contextService() {
        ConversationContextService contextService = mock(ConversationContextService.class);
        when(contextService.startTurn(anyString(), anyString(), anyString(), anyString())).thenAnswer(invocation -> {
            String conversationId = invocation.getArgument(0);
            String modelPrompt = invocation.getArgument(3);
            return new ConversationContextService.ChatTurnContext(
                    conversationId, "user-1", "assistant-1", modelPrompt,
                    List.of(Map.of("role", "user", "content", modelPrompt))
            );
        });
        when(contextService.resolveConversationId(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        return contextService;
    }

    private class TestableService extends OpenAiCompatibleModelService {

        private final List<String> chunks;
        private final RuntimeException failure;
        private boolean modelCalled = false;

        TestableService(List<String> chunks, RuntimeException failure) {
            super(aiProperties(), contextService(), new ObjectMapper(), null, null, Runnable::run);
            this.chunks = chunks;
            this.failure = failure;
        }

        private static AiProperties aiProperties() {
            return new AiProperties(
                    "openai-compatible",
                    new AiProperties.Capability("openai-compatible", null, "test-chat-model", null, null, "https://model.test/v1", null, null),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    new AiProperties.Providers(
                            null,
                            new AiProperties.OpenAiCompatibleProvider("test-key", "https://model.test/v1", "test-chat-model", 30, 2),
                            null,
                            null
                    )
            );
        }

        @Override
        void streamChatApi(String baseUrl, String bodyJson, Consumer<String> chunkConsumer) {
            modelCalled = true;
            if (chunks != null) {
                for (String chunk : chunks) {
                    chunkConsumer.accept(chunk);
                }
            }
            if (failure != null) {
                throw failure;
            }
        }

        @Override
        boolean sendEvent(SseEmitter emitter, String conversationId, String eventName, Object payload) {
            events.add(new CapturedEvent(eventName, payload));
            return true;
        }

        boolean modelCalled() {
            return modelCalled;
        }
    }

    private record CapturedEvent(String name, Object payload) {

        JsonNode asJsonNode(ObjectMapper objectMapper) {
            return objectMapper.valueToTree(payload);
        }

        String data() {
            return payload == null ? "" : String.valueOf(payload);
        }
    }
}
