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
import com.it.g.aifix.config.QwenProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class QwenModelService implements LanguageModelService, EmbeddingModelService, VisionModelService {

    private final QwenProperties qwenProperties;
    private final ConversationContextService conversationContextService;
    private final ObjectMapper objectMapper;

    public QwenModelService(QwenProperties qwenProperties, ConversationContextService conversationContextService, ObjectMapper objectMapper) {
        this.qwenProperties = qwenProperties;
        this.conversationContextService = conversationContextService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String chat(String conversationId, String prompt) {
        ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用通义千问对话模型。");
        ConversationContextService.ChatTurnContext context = conversationContextService.startTurn(conversationId, prompt, qwenProperties.chatModel());
        String answer = executeChat(context.prompt(), buildMessages(context.conversationId(), context.prompt()));
        conversationContextService.completeTurn(context, answer, qwenProperties.chatModel(), false);
        return answer;
    }

    @Override
    public SseEmitter streamChat(String conversationId, String prompt) {
        SseEmitter emitter = new SseEmitter(qwenProperties.timeoutSeconds() * 1000L);
        CompletableFuture.runAsync(() -> doStreamChat(emitter, conversationId, prompt));
        return emitter;
    }

    @Override
    public List<Double> embedText(String text) {
        ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用向量模型。");
        try {
            TextEmbeddingParam param = TextEmbeddingParam.builder()
                    .apiKey(qwenProperties.apiKey())
                    .model(qwenProperties.embeddingModel())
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
        ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用视觉模型。");
        String finalPrompt = prompt == null || prompt.isBlank()
                ? "请识别图片中的设备信息、铭牌文字、故障现象和可见风险点。"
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
                    .apiKey(qwenProperties.apiKey())
                    .model(qwenProperties.visionModel())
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

    private void doStreamChat(SseEmitter emitter, String conversationId, String prompt) {
        ConversationContextService.ChatTurnContext context = null;
        try {
            ensureApiKeyConfigured("未配置 DASHSCOPE_API_KEY，无法调用通义千问对话模型。");
            context = conversationContextService.startTurn(conversationId, prompt, qwenProperties.chatModel());
            ConversationContextService.ChatTurnContext currentContext = context;
            sendEvent(emitter, "session", new SessionEvent(currentContext.conversationId(), currentContext.assistantMessageId(), currentContext.userMessageId()));
            List<Message> messages = buildMessages(currentContext.conversationId(), currentContext.prompt());
            StringBuilder answer = new StringBuilder();
            if (shouldUseMultiModalChat()) {
                MultiModalConversationParam param = MultiModalConversationParam.builder()
                        .apiKey(qwenProperties.apiKey())
                        .model(qwenProperties.chatModel())
                        .messages(buildMultiModalMessages(messages))
                        .incrementalOutput(true)
                        .build();
                new MultiModalConversation().streamCall(param).blockingForEach(result -> {
                    String chunk = extractMultiModalContent(result);
                    if (chunk == null || chunk.isBlank()) {
                        return;
                    }
                    answer.append(chunk);
                    sendEvent(emitter, "message", new DeltaEvent(currentContext.conversationId(), currentContext.assistantMessageId(), chunk));
                });
            } else {
                GenerationParam param = GenerationParam.builder()
                        .apiKey(qwenProperties.apiKey())
                        .model(qwenProperties.chatModel())
                        .messages(messages)
                        .incrementalOutput(true)
                        .resultFormat(GenerationParam.ResultFormat.MESSAGE)
                        .build();
                new Generation().streamCall(param).blockingForEach(result -> {
                    String chunk = extractGenerationContent(result);
                    if (chunk == null || chunk.isBlank()) {
                        return;
                    }
                    answer.append(chunk);
                    sendEvent(emitter, "message", new DeltaEvent(currentContext.conversationId(), currentContext.assistantMessageId(), chunk));
                });
            }

            if (answer.isEmpty()) {
                throw new BusinessException(500, "模型未返回有效内容");
            }
            conversationContextService.completeTurn(currentContext, answer.toString(), qwenProperties.chatModel(), true);
            sendEvent(emitter, "done", new DoneEvent(currentContext.conversationId(), currentContext.assistantMessageId(), answer.toString()));
            emitter.complete();
        } catch (BusinessException exception) {
            sendError(emitter, context, conversationId, exception.getMessage());
        } catch (Exception exception) {
            sendError(emitter, context, conversationId, "模型连接中断，请稍后重试。");
        }
    }

    private String executeChat(String prompt, List<Message> messages) {
        try {
            String answer;
            if (shouldUseMultiModalChat()) {
                MultiModalConversationParam param = MultiModalConversationParam.builder()
                        .apiKey(qwenProperties.apiKey())
                        .model(qwenProperties.chatModel())
                        .messages(buildMultiModalMessages(messages))
                        .build();
                MultiModalConversationResult result = new MultiModalConversation().call(param);
                answer = extractMultiModalContent(result);
            } else {
                GenerationParam param = GenerationParam.builder()
                        .apiKey(qwenProperties.apiKey())
                        .model(qwenProperties.chatModel())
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

    private List<Message> buildMessages(String conversationId, String prompt) {
        List<Map<String, String>> sourceMessages = conversationContextService.buildMessages(conversationId, prompt);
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

    private List<Object> buildMultiModalMessages(List<Message> messages) {
        List<Object> multiModalMessages = new ArrayList<>(messages.size());
        for (Message message : messages) {
            multiModalMessages.add(MultiModalConversationMessage.builder()
                    .role(message.getRole())
                    .content(List.<MultiModalMessageItemBase>of(new MultiModalMessageItemText(message.getContent())))
                    .build());
        }
        return multiModalMessages;
    }

    private boolean shouldUseMultiModalChat() {
        String chatModel = qwenProperties.chatModel();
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
        if (qwenProperties.apiKey() == null || qwenProperties.apiKey().isBlank()) {
            throw new BusinessException(500, message);
        }
    }

    private void sendError(SseEmitter emitter, ConversationContextService.ChatTurnContext context, String fallbackConversationId, String message) {
        String conversationId = context == null ? conversationContextService.resolveConversationId(fallbackConversationId) : context.conversationId();
        String messageId = context == null ? null : context.assistantMessageId();
        sendEvent(emitter, "error", new ErrorEvent(conversationId, messageId, message));
        emitter.complete();
    }

    private boolean sendEvent(SseEmitter emitter, String eventName, Object payload) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(objectMapper.writeValueAsString(payload)));
            return true;
        } catch (Exception exception) {
            emitter.complete();
            return false;
        }
    }

    private record SessionEvent(String conversationId, String messageId, String userMessageId) {
    }

    private record DeltaEvent(String conversationId, String messageId, String content) {
    }

    private record DoneEvent(String conversationId, String messageId, String answer) {
    }

    private record ErrorEvent(String conversationId, String messageId, String error) {
    }
}
