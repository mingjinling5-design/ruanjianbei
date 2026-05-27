package com.it.g.aifix.service.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.SseEventStoreService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

@Service
@Primary
@ConditionalOnProperty(prefix = "aifix.ai.chat", name = "provider", havingValue = "mimo")
public class OpenAiCompatModelService implements LanguageModelService {

    private static final Pattern THINK_TAG_PATTERN = Pattern.compile("(?s)<think>.*?</think>");
    private static final String CHAT_COMPLETIONS_PATH = "/v1/chat/completions";

    private final AiProperties aiProperties;
    private final ConversationContextService conversationContextService;
    private final ObjectMapper objectMapper;
    private final SseEventStoreService sseEventStoreService;
    private final Executor streamExecutor;
    private final HttpClient httpClient;
    private final AtomicLong localSseSequence = new AtomicLong(System.currentTimeMillis() * 1000L);

    public OpenAiCompatModelService(
            AiProperties aiProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService
    ) {
        this(aiProperties, conversationContextService, objectMapper, sseEventStoreService, null);
    }

    OpenAiCompatModelService(
            AiProperties aiProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            Executor streamExecutor
    ) {
        this(aiProperties, conversationContextService, objectMapper, sseEventStoreService, streamExecutor, null);
    }

    OpenAiCompatModelService(
            AiProperties aiProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            Executor streamExecutor,
            HttpClient httpClient
    ) {
        this.aiProperties = aiProperties;
        this.conversationContextService = conversationContextService;
        this.objectMapper = objectMapper;
        this.sseEventStoreService = sseEventStoreService;
        this.streamExecutor = streamExecutor == null ? ForkJoinPool.commonPool() : streamExecutor;
        this.httpClient = httpClient == null
                ? HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(timeoutSeconds())).build()
                : httpClient;
    }

    @Override
    public String chat(String conversationId, String prompt) {
        return chat(conversationId, prompt, ChatGenerationOptions.none());
    }

    @Override
    public String chat(String conversationId, String prompt, ChatGenerationOptions options) {
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        ensureCapability();
        ConversationContextService.ChatTurnContext context = conversationContextService.startTurn(
                conversationId,
                prompt,
                modelName(),
                safeOptions.effectivePrompt(prompt)
        );
        List<Map<String, String>> messages = buildOpenAiMessages(context.messages());
        String answer = executeChatCompletion(messages, safeOptions);
        conversationContextService.completeTurn(context, answer, modelName(), false, safeOptions.retrievalResponse());
        return answer;
    }

    @Override
    public SseEmitter streamChat(String conversationId, String prompt) {
        return streamChat(conversationId, prompt, ChatGenerationOptions.none());
    }

    @Override
    public SseEmitter streamChat(String conversationId, String prompt, ChatGenerationOptions options) {
        SseEmitter emitter = new SseEmitter(timeoutSeconds() * 1000L);
        AuthPrincipal principal = UserContextHolder.get();
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        CompletableFuture.runAsync(() -> {
            UserContextHolder.set(principal);
            try {
                doStreamChat(emitter, conversationId, prompt, safeOptions);
            } finally {
                UserContextHolder.clear();
            }
        }, streamExecutor);
        return emitter;
    }

    protected void doStreamChat(SseEmitter emitter, String conversationId, String prompt, ChatGenerationOptions options) {
        ConversationContextService.ChatTurnContext context = null;
        try {
            ensureCapability();
            context = conversationContextService.startTurn(conversationId, prompt, modelName(), options.effectivePrompt(prompt));
            ConversationContextService.ChatTurnContext currentContext = context;
            sendEvent(emitter, currentContext.conversationId(), "session", new SessionEvent(
                    currentContext.conversationId(),
                    currentContext.assistantMessageId(),
                    currentContext.userMessageId(),
                    options.safeImageEvidences()
            ));
            List<Map<String, String>> messages = buildOpenAiMessages(currentContext.messages());
            StringBuilder answer = new StringBuilder();
            streamChatCompletion(messages, options, chunk -> {
                answer.append(chunk);
                sendEvent(emitter, currentContext.conversationId(), "message",
                        new DeltaEvent(currentContext.conversationId(), currentContext.assistantMessageId(), chunk));
            });

            if (answer.isEmpty()) {
                throw new BusinessException(500, "模型未返回有效内容");
            }
            conversationContextService.completeTurn(currentContext, answer.toString(), modelName(), true, options.retrievalResponse());
            sendEvent(emitter, currentContext.conversationId(), "done", new DoneEvent(
                    currentContext.conversationId(),
                    currentContext.assistantMessageId(),
                    answer.toString(),
                    options.safeImageEvidences()
            ));
            emitter.complete();
        } catch (BusinessException exception) {
            sendError(emitter, context, conversationId, exception.getMessage());
        } catch (Exception exception) {
            sendError(emitter, context, conversationId, "模型连接中断，请稍后重试。");
        }
    }

    protected String executeChatCompletion(List<Map<String, String>> messages, ChatGenerationOptions options) {
        if (options.hasImageUrls()) {
            throw new BusinessException(500, "MiMo 模型不支持图片输入，请移除图片后重试。");
        }
        Map<String, Object> body = buildRequestBody(messages, false);
        HttpRequest request = buildHttpPost(body);
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException(500, "MiMo 模型调用失败，HTTP " + response.statusCode());
            }
            String content = parseChatResponse(response.body());
            if (content == null || content.isBlank()) {
                throw new BusinessException(500, "MiMo 模型未返回有效内容");
            }
            return stripThinkTags(content);
        } catch (BusinessException exception) {
            throw exception;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BusinessException(500, "MiMo 模型请求被中断");
        } catch (Exception exception) {
            throw new BusinessException(500, "MiMo 模型请求失败: " + exception.getMessage());
        }
    }

    protected void streamChatCompletion(List<Map<String, String>> messages, ChatGenerationOptions options,
                                        java.util.function.Consumer<String> chunkConsumer) {
        if (options.hasImageUrls()) {
            throw new BusinessException(500, "MiMo 模型不支持图片输入，请移除图片后重试。");
        }
        Map<String, Object> body = buildRequestBody(messages, true);
        HttpRequest request = buildHttpPost(body);
        try {
            HttpResponse<java.io.InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException(500, "MiMo 模型调用失败，HTTP " + response.statusCode());
            }
            ThinkTagFilter filter = new ThinkTagFilter(chunkConsumer);
            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(response.body(), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank() || !line.startsWith("data: ")) {
                        continue;
                    }
                    String data = line.substring(6).strip();
                    if ("[DONE]".equals(data)) {
                        break;
                    }
                    String delta = parseStreamDelta(data);
                    if (delta != null && !delta.isEmpty()) {
                        filter.push(delta);
                    }
                }
            }
            filter.flush();
        } catch (BusinessException exception) {
            throw exception;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BusinessException(500, "MiMo 模型请求被中断");
        } catch (Exception exception) {
            throw new BusinessException(500, "MiMo 模型请求失败: " + exception.getMessage());
        }
    }

    protected String stripThinkTags(String content) {
        if (content == null) {
            return null;
        }
        return THINK_TAG_PATTERN.matcher(content).replaceAll("").strip();
    }

    private List<Map<String, String>> buildOpenAiMessages(List<Map<String, String>> sourceMessages) {
        return new ArrayList<>(sourceMessages);
    }

    private Map<String, Object> buildRequestBody(List<Map<String, String>> messages, boolean stream) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", modelName());
        body.put("messages", messages);
        body.put("stream", stream);
        return body;
    }

    private HttpRequest buildHttpPost(Map<String, Object> body) {
        String url = baseUrl() + CHAT_COMPLETIONS_PATH;
        try {
            return HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(timeoutSeconds()))
                    .header("Authorization", "Bearer " + apiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
        } catch (Exception exception) {
            throw new BusinessException(500, "构建 MiMo 请求失败");
        }
    }

    private String parseChatResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                return null;
            }
            return choices.get(0).path("message").path("content").asText(null);
        } catch (Exception exception) {
            throw new BusinessException(500, "解析 MiMo 响应失败");
        }
    }

    private String parseStreamDelta(String jsonData) {
        try {
            JsonNode root = objectMapper.readTree(jsonData);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                return null;
            }
            return choices.get(0).path("delta").path("content").asText(null);
        } catch (Exception exception) {
            return null;
        }
    }

    private void ensureCapability() {
        String apiKey = apiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new BusinessException(500, "未配置 MIMO_API_KEY，无法调用 MiMo 对话模型。");
        }
    }

    private String apiKey() {
        AiProperties.MiMoProvider mimo = mimoProvider();
        return mimo == null ? null : mimo.apiKey();
    }

    private String baseUrl() {
        AiProperties.MiMoProvider mimo = mimoProvider();
        String url = mimo == null ? null : mimo.baseUrl();
        return url == null || url.isBlank() ? "https://api.siliconflow.cn/v1" : url;
    }

    private String modelName() {
        AiProperties.MiMoProvider mimo = mimoProvider();
        String model = mimo == null ? null : mimo.model();
        return model == null || model.isBlank() ? "mimo-v2.5-pro" : model;
    }

    private int timeoutSeconds() {
        AiProperties.MiMoProvider mimo = mimoProvider();
        Integer timeout = mimo == null ? null : mimo.timeout();
        return timeout == null || timeout <= 0 ? 60 : timeout;
    }

    private AiProperties.MiMoProvider mimoProvider() {
        if (aiProperties == null || aiProperties.providers() == null) {
            return null;
        }
        return aiProperties.providers().mimo();
    }

    private boolean sendEvent(SseEmitter emitter, String conversationId, String eventName, Object payload) {
        try {
            String eventId = appendEvent(null, conversationId, eventName, payload);
            emitter.send(SseEmitter.event().id(eventId).name(eventName).data(objectMapper.writeValueAsString(payload)));
            return true;
        } catch (Exception exception) {
            emitter.complete();
            return false;
        }
    }

    private String appendEvent(String runId, String conversationId, String eventName, Object payload) {
        if (sseEventStoreService == null) {
            return String.valueOf(localSseSequence.incrementAndGet());
        }
        return sseEventStoreService.append(runId, conversationId, eventName, payload).id();
    }

    private void sendError(SseEmitter emitter, ConversationContextService.ChatTurnContext context, String fallbackConversationId, String message) {
        String conversationId = context == null ? conversationContextService.resolveConversationId(fallbackConversationId) : context.conversationId();
        String messageId = context == null ? null : context.assistantMessageId();
        sendEvent(emitter, conversationId, "error", new ErrorEvent(conversationId, messageId, message));
        emitter.complete();
    }

    private record SessionEvent(String conversationId, String messageId, String userMessageId, List<RagEvidence> images) {
    }

    private record DeltaEvent(String conversationId, String messageId, String content) {
    }

    private record DoneEvent(String conversationId, String messageId, String answer, List<RagEvidence> images) {
    }

    private record ErrorEvent(String conversationId, String messageId, String error) {
    }

    /**
     * Stateful filter that strips <think>...</think> tags from a stream of text chunks.
     * Buffers partial tag matches across chunk boundaries.
     */
    static class ThinkTagFilter {

        private static final String OPEN_TAG = "<think>";
        private static final String CLOSE_TAG = "</think>";

        private final java.util.function.Consumer<String> output;
        private final StringBuilder buffer = new StringBuilder();
        private boolean insideThink;

        ThinkTagFilter(java.util.function.Consumer<String> output) {
            this.output = output;
        }

        void push(String chunk) {
            for (int i = 0; i < chunk.length(); i++) {
                buffer.append(chunk.charAt(i));
                if (insideThink) {
                    int closeIdx = buffer.indexOf(CLOSE_TAG);
                    if (closeIdx >= 0) {
                        buffer.delete(0, closeIdx + CLOSE_TAG.length());
                        insideThink = false;
                    }
                } else {
                    int openIdx = buffer.indexOf(OPEN_TAG);
                    if (openIdx >= 0) {
                        flushSafeContent(openIdx);
                        buffer.delete(0, openIdx + OPEN_TAG.length());
                        insideThink = true;
                    } else {
                        flushPartialSafe();
                    }
                }
            }
        }

        void flush() {
            if (!insideThink && !buffer.isEmpty()) {
                output.accept(buffer.toString());
                buffer.setLength(0);
            }
        }

        private void flushSafeContent(int upTo) {
            if (upTo > 0) {
                output.accept(buffer.substring(0, upTo));
            }
        }

        private void flushPartialSafe() {
            int safeLength = safeFlushLength();
            if (safeLength > 0) {
                output.accept(buffer.substring(0, safeLength));
                buffer.delete(0, safeLength);
            }
        }

        private int safeFlushLength() {
            int len = buffer.length();
            if (len == 0) {
                return 0;
            }
            // Keep the last (OPEN_TAG.length - 1) chars in case they're a partial match for the open tag
            int maxPartial = OPEN_TAG.length() - 1;
            if (len <= maxPartial) {
                // Check if current buffer is a prefix of OPEN_TAG
                if (OPEN_TAG.startsWith(buffer.toString())) {
                    return 0;
                }
                return len;
            }
            // Check if the tail of buffer is a prefix of OPEN_TAG
            String tail = buffer.substring(len - maxPartial);
            if (OPEN_TAG.startsWith(tail)) {
                return len - maxPartial;
            }
            return len;
        }
    }
}
