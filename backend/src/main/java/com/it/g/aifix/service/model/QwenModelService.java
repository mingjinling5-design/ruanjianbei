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
import com.alibaba.dashscope.embeddings.TextEmbedding;
import com.alibaba.dashscope.embeddings.TextEmbeddingParam;
import com.alibaba.dashscope.embeddings.TextEmbeddingResult;
import com.alibaba.dashscope.exception.ApiException;
import com.alibaba.dashscope.exception.InputRequiredException;
import com.alibaba.dashscope.exception.NoApiKeyException;
import com.alibaba.dashscope.exception.UploadFileException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.config.QwenProperties;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.PromptTemplateService;
import com.it.g.aifix.service.SseEventStoreService;
import com.it.g.aifix.util.CommonUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

@Service
public class QwenModelService implements LanguageModelService, EmbeddingModelService, VisionModelService {

    private static final String FALLBACK_VISION_PROMPT = "请识别图片中的设备信息、铭牌文字、故障现象和可见风险点。";

    private final AiProperties aiProperties;
    private final QwenProperties qwenProperties;
    private final ConversationContextService conversationContextService;
    private final ObjectMapper objectMapper;
    private final Executor streamExecutor;
    private final SseEventStoreService sseEventStoreService;
    private final PromptTemplateService promptTemplateService;
    private final AtomicLong localSseSequence = new AtomicLong(System.currentTimeMillis() * 1000L);

    @Autowired
    public QwenModelService(
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService
    ) {
        this(aiProperties, qwenProperties, conversationContextService, objectMapper, sseEventStoreService, promptTemplateService, ForkJoinPool.commonPool());
    }

    QwenModelService(AiProperties aiProperties, QwenProperties qwenProperties, ConversationContextService conversationContextService, ObjectMapper objectMapper, Executor streamExecutor) {
        this(aiProperties, qwenProperties, conversationContextService, objectMapper, null, null, streamExecutor);
    }

    QwenModelService(
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService,
            Executor streamExecutor
    ) {
        this.aiProperties = aiProperties;
        this.qwenProperties = qwenProperties;
        this.conversationContextService = conversationContextService;
        this.objectMapper = objectMapper;
        this.sseEventStoreService = sseEventStoreService;
        this.promptTemplateService = promptTemplateService;
        this.streamExecutor = streamExecutor == null ? ForkJoinPool.commonPool() : streamExecutor;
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

    @Override
    public List<Double> embedText(String text) {
        ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用向量模型。");
        try {
            TextEmbeddingParam param = TextEmbeddingParam.builder()
                    .apiKey(apiKey())
                    .model(embeddingModel())
                    .text(text)
                    .build();
            TextEmbeddingResult result = new TextEmbedding().call(param);
            if (result.getOutput() == null || result.getOutput().getEmbeddings() == null || result.getOutput().getEmbeddings().isEmpty()) {
                throw new BusinessException(500, "向量模型未返回 embedding 结果");
            }
            return result.getOutput().getEmbeddings().get(0).getEmbedding();
        } catch (ApiException | NoApiKeyException exception) {
            throw new BusinessException(500, "向量模型调用失败");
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
                    .model(firstNonBlank(model, visionModel()))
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

    protected void doStreamChat(SseEmitter emitter, String conversationId, String prompt, ChatGenerationOptions options) {
        ConversationContextService.ChatTurnContext context = null;
        try {
            ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用通义千问对话模型。");
            String model = chatModel();
            context = conversationContextService.startTurn(conversationId, prompt, model, options.effectivePrompt(prompt));
            ConversationContextService.ChatTurnContext currentContext = context;
            sendEvent(emitter, currentContext.conversationId(), "session", new SessionEvent(
                    currentContext.conversationId(),
                    currentContext.assistantMessageId(),
                    currentContext.userMessageId(),
                    options.safeImageEvidences()
            ));
            List<Message> messages = buildMessages(currentContext.messages());
            StringBuilder answer = new StringBuilder();
            streamModelResponse(model, messages, options.safeImageUrls(), chunk -> {
                answer.append(chunk);
                sendEvent(emitter, currentContext.conversationId(), "message", new DeltaEvent(currentContext.conversationId(), currentContext.assistantMessageId(), chunk));
            });

            if (answer.isEmpty()) {
                throw new BusinessException(500, "模型未返回有效内容");
            }
            conversationContextService.completeTurn(currentContext, answer.toString(), model, true, options.retrievalResponse());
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

    protected String executeChat(String prompt, List<Message> messages, List<String> imageUrls) {
        try {
            String answer;
            boolean hasImages = imageUrls != null && !imageUrls.isEmpty();
            if (hasImages || shouldUseMultiModalChat()) {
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
        if (hasImages || shouldUseMultiModalChat()) {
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

    private int timeoutSeconds() {
        AiProperties.QwenProvider qwen = qwenProvider();
        Integer timeout = qwen == null ? null : qwen.timeout();
        if (timeout != null && timeout > 0) {
            return timeout;
        }
        Integer legacyTimeout = qwenProperties.timeoutSeconds();
        return legacyTimeout == null || legacyTimeout <= 0 ? 60 : legacyTimeout;
    }

    private String resolveQwenCapabilityModel(String capabilityName, AiProperties.Capability capability, String fallbackModel) {
        ensureQwenCapability(capabilityName, capability);
        return firstNonBlank(capability == null ? null : capability.model(), fallbackModel);
    }

    private void ensureQwenCapability(String capabilityName, AiProperties.Capability capability) {
        String provider = firstNonBlank(
                capability == null ? null : capability.provider(),
                aiProperties == null ? null : aiProperties.defaultProvider(),
                "qwen"
        );
        if (!"qwen".equalsIgnoreCase(provider)) {
            throw new BusinessException(500, "AI capability " + capabilityName + " is configured for provider " + provider + ", but QwenModelService only supports qwen.");
        }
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

    private record SessionEvent(String conversationId, String messageId, String userMessageId, List<RagEvidence> images) {
    }

    private record DeltaEvent(String conversationId, String messageId, String content) {
    }

    private record DoneEvent(String conversationId, String messageId, String answer, List<RagEvidence> images) {
    }

    private record ErrorEvent(String conversationId, String messageId, String error) {
    }
}
