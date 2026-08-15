package com.it.g.aifix.service.model;

import com.alibaba.dashscope.aigc.generation.Generation;
import com.alibaba.dashscope.aigc.generation.GenerationOutput;
import com.alibaba.dashscope.aigc.generation.GenerationParam;
import com.alibaba.dashscope.aigc.generation.GenerationResult;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalConversation;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalConversationMessage;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalConversationOutput;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalConversationParam;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalConversationResult;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalMessageItemBase;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalMessageItemImage;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalMessageItemText;
import com.alibaba.dashscope.common.Message;
import com.alibaba.dashscope.common.Role;
import com.alibaba.dashscope.exception.ApiException;
import com.alibaba.dashscope.exception.InputRequiredException;
import com.alibaba.dashscope.exception.NoApiKeyException;
import com.alibaba.dashscope.exception.UploadFileException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.config.QwenProperties;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.service.ai.AdoptabilityJudge;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.PromptTemplateService;
import com.it.g.aifix.service.SseEventStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class QwenModelService implements LanguageModelService, EmbeddingModelService, VisionModelService {

    private static final Logger log = LoggerFactory.getLogger(QwenModelService.class);

    @Override
    public String selectedModel() {
        return chatModel();
    }
    private static final String FALLBACK_VISION_PROMPT = "请识别图片中的设备信息、铭牌文字、故障现象和可见风险点。";
    private static final String TEXT_EMBEDDING_ENDPOINT =
            "https://dashscope.aliyuncs.com/api/v1/services/embeddings/text-embedding/text-embedding";
    private static final String MULTIMODAL_EMBEDDING_ENDPOINT =
            "https://dashscope.aliyuncs.com/api/v1/services/embeddings/multimodal-embedding/multimodal-embedding";

    private final AiProperties aiProperties;
    private final QwenProperties qwenProperties;
    private final ConversationContextService conversationContextService;
    private final ObjectMapper objectMapper;
    private final Executor streamExecutor;
    private final SseEventStoreService sseEventStoreService;
    private final PromptTemplateService promptTemplateService;
    private final HttpClient httpClient;
    private final long streamTimeoutSeconds;
    private final AtomicLong localSseSequence = new AtomicLong(System.currentTimeMillis() * 1000L);

    public QwenModelService(
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService
    ) {
        this(aiProperties, qwenProperties, conversationContextService, objectMapper, sseEventStoreService, promptTemplateService, Runnable::run, 300L);
    }

    QwenModelService(AiProperties aiProperties, QwenProperties qwenProperties, ConversationContextService conversationContextService, ObjectMapper objectMapper, Executor streamExecutor) {
        this(aiProperties, qwenProperties, conversationContextService, objectMapper, null, null, streamExecutor, 300L);
    }

    public QwenModelService(
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService,
            Executor streamExecutor
    ) {
        this(aiProperties, qwenProperties, conversationContextService, objectMapper, sseEventStoreService,
                promptTemplateService, streamExecutor, 300L);
    }

    public QwenModelService(
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService,
            Executor streamExecutor,
            long streamTimeoutSeconds
    ) {
        this.aiProperties = aiProperties;
        this.qwenProperties = qwenProperties;
        this.conversationContextService = conversationContextService;
        this.objectMapper = objectMapper;
        this.sseEventStoreService = sseEventStoreService;
        this.promptTemplateService = promptTemplateService;
        this.streamExecutor = streamExecutor == null ? Runnable::run : streamExecutor;
        this.streamTimeoutSeconds = Math.max(1L, streamTimeoutSeconds);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(timeoutSeconds()))
                .build();
    }

    @Override
    public String chat(String conversationId, String prompt) {
        return chat(conversationId, prompt, ChatGenerationOptions.none());
    }

    @Override
    public String chat(String conversationId, String prompt, ChatGenerationOptions options) {
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用通义千问对话模型。");
        String model = chatModel();
        ConversationContextService.ChatTurnContext context = conversationContextService.startTurn(
                conversationId,
                prompt,
                model,
                safeOptions.effectivePrompt(prompt)
        );
        String answer = executeChat(context.prompt(), buildMessages(context.messages()), safeOptions.safeImageUrls());
        conversationContextService.completeTurn(context, answer, model, false, safeOptions.retrievalResponse());
        return answer;
    }

    @Override
    public String chatWithoutTrace(String prompt, ChatGenerationOptions options) {
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用通义千问对话模型。");
        String effectivePrompt = safeOptions.effectivePrompt(prompt);
        List<Message> messages = buildMessages(List.of(Map.of("role", "user", "content", effectivePrompt)));
        return executeChat(effectivePrompt, messages, safeOptions.safeImageUrls());
    }

    @Override
    public SseEmitter streamChat(String conversationId, String prompt) {
        return streamChat(conversationId, prompt, ChatGenerationOptions.none());
    }

    @Override
    public SseEmitter streamChat(String conversationId, String prompt, ChatGenerationOptions options) {
        SseEmitter emitter = new SseEmitter(streamTimeoutSeconds * 1000L);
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

    @Override
    public List<Double> embedText(String text) {
        ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用向量模型。");
        if (text == null || text.isBlank()) {
            return List.of();
        }
        try {
            String model = embeddingModel();
            if (isTextEmbeddingModel(model)) {
                return callTextEmbedding(text, model);
            }
            return callMultimodalEmbedding(text, model);
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(500, "向量模型服务暂时不可用");
        }
    }

    @Override
    public String extractTextFromImage(String imageUrl, String prompt) {
        return extractTextFromImageWithModel(imageUrl, prompt, visionModel());
    }

    public String extractTextFromImageWithModel(String imageUrl, String prompt, String model) {
        ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用视觉模型。");
        String finalPrompt = prompt == null || prompt.isBlank()
                ? resolveVisionPrompt()
                : prompt.strip();
        String resolvedModel = firstNonBlank(model, visionModel());
        if (isOpenAiCompatibleVisionModel(resolvedModel)) {
            return callOpenAiCompatibleVision(imageUrl, finalPrompt, resolvedModel);
        }
        try {
            MultiModalConversationMessage message = MultiModalConversationMessage.builder()
                    .role(Role.USER.getValue())
                    .content(List.<MultiModalMessageItemBase>of(
                            new MultiModalMessageItemImage(imageUrl),
                            new MultiModalMessageItemText(finalPrompt)
                    ))
                    .build();
            MultiModalConversationParam param = MultiModalConversationParam.builder()
                    .apiKey(apiKey())
                    .model(resolvedModel)
                    .messages(List.of(message))
                    .build();
            MultiModalConversationResult result = new MultiModalConversation().call(param);
            return extractVisionContent(result);
        } catch (ApiException | NoApiKeyException | UploadFileException exception) {
            throw new BusinessException(500, "视觉模型调用失败");
        } catch (Exception exception) {
            throw new BusinessException(500, "视觉模型服务暂时不可用");
        }
    }

    private String resolveVisionPrompt() {
        return promptTemplateService != null
                ? promptTemplateService.renderOrDefault("vision_inspect", null, FALLBACK_VISION_PROMPT)
                : FALLBACK_VISION_PROMPT;
    }

    private List<Double> callTextEmbedding(String text, String model) throws Exception {
        ArrayNode texts = objectMapper.createArrayNode();
        texts.add(text);

        ObjectNode input = objectMapper.createObjectNode();
        input.set("texts", texts);

        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.set("input", input);
        addEmbeddingDimension(body);

        JsonNode root = objectMapper.readTree(callDashScopeEndpoint(TEXT_EMBEDDING_ENDPOINT, body.toString()));
        return parseEmbedding(root);
    }

    private List<Double> callMultimodalEmbedding(String text, String model) throws Exception {
        ObjectNode textContent = objectMapper.createObjectNode();
        textContent.put("text", text);

        ArrayNode contents = objectMapper.createArrayNode();
        contents.add(textContent);

        ObjectNode input = objectMapper.createObjectNode();
        input.set("contents", contents);

        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.set("input", input);
        addEmbeddingDimension(body);

        JsonNode root = objectMapper.readTree(callDashScopeEndpoint(MULTIMODAL_EMBEDDING_ENDPOINT, body.toString()));
        return parseEmbedding(root);
    }

    private void addEmbeddingDimension(ObjectNode body) {
        int dimensions = embeddingDimensions();
        if (dimensions > 0) {
            ObjectNode parameters = objectMapper.createObjectNode();
            parameters.put("dimension", dimensions);
            body.set("parameters", parameters);
        }
    }

    private List<Double> parseEmbedding(JsonNode root) {
        JsonNode embedding = root.path("output").path("embeddings").path(0).path("embedding");
        if (!embedding.isArray()) {
            embedding = root.path("data").path(0).path("embedding");
        }
        if (!embedding.isArray() || embedding.isEmpty()) {
            throw new BusinessException(500, "向量模型未返回 embedding 结果");
        }
        List<Double> result = new ArrayList<>(embedding.size());
        for (JsonNode value : embedding) {
            result.add(value.asDouble());
        }
        return result;
    }

    private String callOpenAiCompatibleVision(String imageUrl, String prompt, String model) {
        try {
            ArrayNode content = objectMapper.createArrayNode();

            ObjectNode imagePart = objectMapper.createObjectNode();
            imagePart.put("type", "image_url");
            ObjectNode imageUrlNode = objectMapper.createObjectNode();
            imageUrlNode.put("url", imageUrl);
            imagePart.set("image_url", imageUrlNode);
            content.add(imagePart);

            ObjectNode textPart = objectMapper.createObjectNode();
            textPart.put("type", "text");
            textPart.put("text", prompt);
            content.add(textPart);

            ObjectNode userMessage = objectMapper.createObjectNode();
            userMessage.put("role", "user");
            userMessage.set("content", content);

            ArrayNode messages = objectMapper.createArrayNode();
            messages.add(userMessage);

            ObjectNode body = objectMapper.createObjectNode();
            body.put("model", model);
            body.set("messages", messages);

            JsonNode root = objectMapper.readTree(callDashScopeEndpoint(qwenCompatibleChatEndpoint(), body.toString()));
            String result = extractOpenAiCompatibleContent(root);
            if (result == null || result.isBlank()) {
                throw new BusinessException(500, "视觉模型未返回识别内容");
            }
            return result;
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(500, "视觉模型服务暂时不可用");
        }
    }

    protected String callDashScopeEndpoint(String endpoint, String body) throws Exception {
        RuntimeException lastException = null;
        for (int attempt = 0; attempt <= maxRetries(); attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                        .timeout(Duration.ofSeconds(timeoutSeconds()))
                        .header("Authorization", "Bearer " + apiKey())
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    return response.body();
                }
                lastException = new IllegalStateException("DashScope HTTP " + response.statusCode());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw exception;
            } catch (RuntimeException exception) {
                lastException = exception;
            } catch (Exception exception) {
                lastException = new IllegalStateException("DashScope request failed", exception);
            }
        }
        throw lastException == null ? new IllegalStateException("DashScope request failed") : lastException;
    }

    protected void doStreamChat(SseEmitter emitter, String conversationId, String prompt, ChatGenerationOptions options) {
        ConversationContextService.ChatTurnContext context = null;
        StringBuilder answer = new StringBuilder();
        try {
            ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用通义千问对话模型。");
            String model = chatModel();
            context = conversationContextService.startTurn(conversationId, prompt, model, options.effectivePrompt(prompt));
            ConversationContextService.ChatTurnContext currentContext = context;
            sendEvent(emitter, currentContext.conversationId(), "session", new SessionEvent(
                    currentContext.conversationId(),
                    currentContext.assistantMessageId(),
                    currentContext.userMessageId(),
                    List.of(),
                    List.of(),
                    options.intent()
            ));
            List<Message> messages = buildMessages(currentContext.messages());
            int[] lastPersistedLength = {0};
            streamModelResponseWithRetry(model, messages, options.safeImageUrls(), chunk -> {
                answer.append(chunk);
                if (answer.length() - lastPersistedLength[0] >= 1000) {
                    conversationContextService.persistPartialTurn(currentContext, answer.toString(), model, true, options.retrievalResponse());
                    lastPersistedLength[0] = answer.length();
                }
                sendEvent(emitter, currentContext.conversationId(), "message", new DeltaEvent(currentContext.conversationId(), currentContext.assistantMessageId(), chunk));
            });

            if (answer.isEmpty()) {
                throw new BusinessException(500, "模型未返回有效内容");
            }
            conversationContextService.completeTurn(currentContext, answer.toString(), model, true, options.retrievalResponse());
            List<RagEvidence> references = options.finalReferences(ChatGenerationOptions.DEFAULT_CITATION_COUNT);
            sendEvent(emitter, currentContext.conversationId(), "done", new DoneEvent(
                    currentContext.conversationId(),
                    currentContext.assistantMessageId(),
                    answer.toString(),
                    references,
                    options.safeImageEvidences(),
                    AdoptabilityJudge.canAdopt(answer.toString(), references, options.intent())
            ));
            emitter.complete();
        } catch (BusinessException exception) {
            if (context != null && !answer.isEmpty()) {
                persistPartialSafely(context, answer, options);
            }
            log.warn("Qwen stream chat failed: conversationId={}, error={}", conversationId, safeError(exception));
            sendError(emitter, context, conversationId, safeError(exception));
        } catch (Exception exception) {
            if (context != null && !answer.isEmpty()) {
                persistPartialSafely(context, answer, options);
            }
            log.warn("Qwen stream chat interrupted: conversationId={}, error={}", conversationId, safeError(exception));
            sendError(emitter, context, conversationId, "模型连接中断，请稍后重试。");
        }
    }

    private void streamModelResponseWithRetry(
            String model,
            List<Message> messages,
            List<String> imageUrls,
            Consumer<String> chunkConsumer
    ) throws Exception {
        AtomicBoolean emitted = new AtomicBoolean(false);
        Exception lastFailure = null;
        for (int attempt = 0; attempt <= maxRetries(); attempt++) {
            try {
                streamModelResponse(model, messages, imageUrls, chunk -> {
                    emitted.set(true);
                    chunkConsumer.accept(chunk);
                });
                return;
            } catch (Exception exception) {
                lastFailure = exception;
                if (emitted.get() || attempt >= maxRetries()) {
                    throw exception;
                }
                backoff(attempt);
            }
        }
        if (lastFailure != null) {
            throw lastFailure;
        }
    }

    private void persistPartialSafely(
            ConversationContextService.ChatTurnContext context,
            StringBuilder answer,
            ChatGenerationOptions options
    ) {
        try {
            conversationContextService.persistPartialTurn(context, answer.toString(), chatModel(), true, options.retrievalResponse());
        } catch (Exception persistenceException) {
            log.warn("Qwen partial answer persistence failed: conversationId={}, error={}",
                    context == null ? "" : context.conversationId(), safeError(persistenceException));
        }
    }

    private String safeError(Exception exception) {
        String message = exception == null ? "" : exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message.replaceAll("(?i)(api[-_ ]?key|authorization|bearer|password|secret)\\s*[:=]\\s*[^\\s,;]+", "$1=***");
    }

    protected String executeChat(String prompt, List<Message> messages, List<String> imageUrls) {
        try {
            String answer;
            boolean hasImages = imageUrls != null && !imageUrls.isEmpty();
            if (hasImages) {
                String model = chatModel();
                MultiModalConversationParam param = MultiModalConversationParam.builder()
                        .apiKey(apiKey())
                        .model(model)
                        .messages(buildMultiModalMessages(messages, imageUrls))
                        .build();
                MultiModalConversationResult result = new MultiModalConversation().call(param);
                answer = extractMultiModalContent(result);
            } else {
                String model = chatModel();
                GenerationParam param = GenerationParam.builder()
                        .apiKey(apiKey())
                        .model(model)
                        .messages(messages)
                        .resultFormat(GenerationParam.ResultFormat.MESSAGE)
                        .build();
                GenerationResult result = new Generation().call(param);
                answer = extractGenerationContent(result);
            }
            if (answer == null || answer.isBlank()) {
                throw new BusinessException(500, "模型未返回有效内容");
            }
            return answer;
        } catch (ApiException | NoApiKeyException | InputRequiredException | UploadFileException exception) {
            throw new BusinessException(500, "通义千问模型调用失败");
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(500, "通义千问模型服务暂时不可用");
        }
    }

    protected void streamModelResponse(String model, List<Message> messages, List<String> imageUrls, Consumer<String> chunkConsumer)
            throws ApiException, NoApiKeyException, InputRequiredException, UploadFileException {
        boolean hasImages = imageUrls != null && !imageUrls.isEmpty();
        if (hasImages) {
            MultiModalConversationParam param = MultiModalConversationParam.builder()
                    .apiKey(apiKey())
                    .model(model)
                    .messages(buildMultiModalMessages(messages, imageUrls))
                    .incrementalOutput(true)
                    .build();
            new MultiModalConversation().streamCall(param).blockingForEach(result -> {
                String chunk = extractMultiModalContent(result);
                if (chunk == null || chunk.isBlank()) {
                    return;
                }
                chunkConsumer.accept(chunk);
            });
        } else {
            GenerationParam param = GenerationParam.builder()
                    .apiKey(apiKey())
                    .model(model)
                    .messages(messages)
                    .incrementalOutput(true)
                    .resultFormat(GenerationParam.ResultFormat.MESSAGE)
                    .build();
            new Generation().streamCall(param).blockingForEach(result -> {
                String chunk = extractGenerationContent(result);
                if (chunk == null || chunk.isBlank()) {
                    return;
                }
                chunkConsumer.accept(chunk);
            });
        }
    }

    private List<Message> buildMessages(List<Map<String, String>> sourceMessages) {
        List<Message> messages = new ArrayList<>(sourceMessages.size());
        for (Map<String, String> sourceMessage : sourceMessages) {
            String role = sourceMessage.getOrDefault("role", Role.USER.getValue());
            String content = sourceMessage.getOrDefault("content", "");
            messages.add(Message.builder()
                    .role(role)
                    .content(content)
                    .build());
        }
        return messages;
    }

    private List<Object> buildMultiModalMessages(List<Message> messages, List<String> imageUrls) {
        List<Object> multiModalMessages = new ArrayList<>(messages.size());
        boolean hasImages = imageUrls != null && !imageUrls.isEmpty();

        int lastUserIndex = -1;
        if (hasImages) {
            for (int i = messages.size() - 1; i >= 0; i--) {
                if (Role.USER.getValue().equals(messages.get(i).getRole())) {
                    lastUserIndex = i;
                    break;
                }
            }
        }

        for (int i = 0; i < messages.size(); i++) {
            Message message = messages.get(i);
            if (i == lastUserIndex) {
                List<MultiModalMessageItemBase> content = new ArrayList<>();
                for (String url : imageUrls) {
                    content.add(new MultiModalMessageItemImage(url));
                }
                content.add(new MultiModalMessageItemText(message.getContent()));
                multiModalMessages.add(MultiModalConversationMessage.builder()
                        .role(message.getRole())
                        .content(content)
                        .build());
            } else {
                multiModalMessages.add(MultiModalConversationMessage.builder()
                        .role(message.getRole())
                        .content(List.<MultiModalMessageItemBase>of(new MultiModalMessageItemText(message.getContent())))
                        .build());
            }
        }
        return multiModalMessages;
    }

    private boolean shouldUseMultiModalChat() {
        String chatModel = chatModel();
        return chatModel != null && (chatModel.startsWith("qwen3.6") || chatModel.startsWith("qwen3.5"));
    }

    private String extractGenerationContent(GenerationResult result) {
        if (result == null || result.getOutput() == null) {
            return null;
        }
        GenerationOutput output = result.getOutput();
        if (output.getChoices() != null && !output.getChoices().isEmpty() && output.getChoices().get(0).getMessage() != null) {
            return output.getChoices().get(0).getMessage().getContent();
        }
        return output.getText();
    }

    private String extractMultiModalContent(MultiModalConversationResult result) {
        if (result == null || result.getOutput() == null || result.getOutput().getChoices() == null || result.getOutput().getChoices().isEmpty()) {
            return null;
        }
        MultiModalConversationOutput.Choice choice = result.getOutput().getChoices().get(0);
        if (choice.getMessage() == null || choice.getMessage().getContent() == null || choice.getMessage().getContent().isEmpty()) {
            return null;
        }
        Object text = choice.getMessage().getContent().get(0).get("text");
        return text == null ? null : String.valueOf(text);
    }

    private String extractVisionContent(MultiModalConversationResult result) {
        if (result == null || result.getOutput() == null || result.getOutput().getChoices() == null || result.getOutput().getChoices().isEmpty()) {
            throw new BusinessException(500, "视觉模型未返回识别结果");
        }
        MultiModalConversationOutput.Choice choice = result.getOutput().getChoices().get(0);
        if (choice.getMessage() == null || choice.getMessage().getContent() == null || choice.getMessage().getContent().isEmpty()) {
            throw new BusinessException(500, "视觉模型未返回识别内容");
        }
        return String.valueOf(choice.getMessage().getContent().get(0).get("text"));
    }

    private void ensureApiKeyConfigured(String message) {
        if (apiKey() == null || apiKey().isBlank()) {
            throw new BusinessException(500, message);
        }
    }

    private String apiKey() {
        AiProperties.QwenProvider qwen = qwenProvider();
        return firstNonBlank(qwen == null ? null : qwen.apiKey(), qwenProperties.apiKey());
    }

    private String chatModel() {
        return resolveQwenCapabilityModel("chat", aiProperties == null ? null : aiProperties.chat(), qwenProperties.chatModel());
    }

    private String embeddingModel() {
        return resolveQwenCapabilityModel("embedding", aiProperties == null ? null : aiProperties.embedding(), qwenProperties.embeddingModel());
    }

    private String visionModel() {
        return resolveQwenCapabilityModel("vision", aiProperties == null ? null : aiProperties.vision(), qwenProperties.visionModel());
    }

    private int embeddingDimensions() {
        AiProperties.Capability embedding = aiProperties == null ? null : aiProperties.embedding();
        Integer dimensions = embedding == null ? null : embedding.dimensions();
        return dimensions == null || dimensions <= 0 ? 0 : dimensions;
    }

    private int timeoutSeconds() {
        AiProperties.QwenProvider qwen = qwenProvider();
        Integer timeout = qwen == null ? null : qwen.timeout();
        if (timeout != null && timeout > 0) {
            return timeout;
        }
        Integer legacyTimeout = qwenProperties.timeoutSeconds();
        return legacyTimeout == null || legacyTimeout <= 0 ? 60 : legacyTimeout;
    }

    private int maxRetries() {
        AiProperties.QwenProvider qwen = qwenProvider();
        Integer retries = qwen == null ? null : qwen.maxRetries();
        if (retries != null && retries >= 0) {
            return retries;
        }
        Integer legacyRetries = qwenProperties.maxRetries();
        return legacyRetries == null || legacyRetries < 0 ? 1 : legacyRetries;
    }

    private void backoff(int attempt) {
        try {
            Thread.sleep(Math.min(1000L, 200L * (attempt + 1L)));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private String qwenCompatibleChatEndpoint() {
        String baseUrl = firstNonBlank(qwenProvider() == null ? null : qwenProvider().baseUrl(), qwenProperties.baseUrl());
        String resolvedBaseUrl = firstNonBlank(baseUrl, "https://dashscope.aliyuncs.com/compatible-mode/v1");
        return resolvedBaseUrl.replaceAll("/+$", "") + "/chat/completions";
    }

    private boolean isOpenAiCompatibleVisionModel(String model) {
        return model != null && model.toLowerCase().contains("omni");
    }

    private boolean isTextEmbeddingModel(String model) {
        return model == null || model.isBlank() || model.toLowerCase().startsWith("text-embedding");
    }

    private String extractOpenAiCompatibleContent(JsonNode root) {
        JsonNode content = root.path("choices").path(0).path("message").path("content");
        if (content.isTextual()) {
            return content.asText();
        }
        if (content.isArray()) {
            StringBuilder builder = new StringBuilder();
            for (JsonNode item : content) {
                if (item.path("text").isTextual()) {
                    builder.append(item.path("text").asText());
                } else if (item.path("content").isTextual()) {
                    builder.append(item.path("content").asText());
                }
            }
            return builder.toString();
        }
        return null;
    }

    private String resolveQwenCapabilityModel(String capabilityName, AiProperties.Capability capability, String fallbackModel) {
        return firstNonBlank(capability == null ? null : capability.model(), fallbackModel);
    }

    private AiProperties.QwenProvider qwenProvider() {
        if (aiProperties == null || aiProperties.providers() == null) {
            return null;
        }
        return aiProperties.providers().qwen();
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private void sendError(SseEmitter emitter, ConversationContextService.ChatTurnContext context, String fallbackConversationId, String message) {
        String conversationId = context == null ? conversationContextService.resolveConversationId(fallbackConversationId) : context.conversationId();
        String messageId = context == null ? null : context.assistantMessageId();
        sendEvent(emitter, conversationId, "error", new ErrorEvent(conversationId, messageId, message));
        emitter.complete();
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

    private record SessionEvent(String conversationId, String messageId, String userMessageId, List<RagEvidence> references, List<RagEvidence> images, String intent) {
    }

    private record DeltaEvent(String conversationId, String messageId, String content) {
    }

    private record DoneEvent(String conversationId, String messageId, String answer, List<RagEvidence> references, List<RagEvidence> images, Boolean canAdopt) {
    }

    private record ErrorEvent(String conversationId, String messageId, String error) {
    }
}
