package com.it.g.aifix.service.model;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.entity.ChatMessage;
import com.it.g.aifix.entity.ChatSession;
import com.it.g.aifix.mapper.ChatMessageMapper;
import com.it.g.aifix.mapper.ChatSessionMapper;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.PromptTemplateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class ConversationContextService {

    private static final int MAX_HISTORY_MESSAGES = 10;
    private static final String FALLBACK_SYSTEM_PROMPT = "你是设备检修知识检索与问答系统的专业助手，回答要简洁、准确、可执行。";
    private static final String FALLBACK_DEFAULT_PROMPT = "请结合当前设备故障现象给出诊断建议。";
    private static final String SESSION_MODE_CHAT = "CHAT";
    private static final String SESSION_STATUS_ACTIVE = "ACTIVE";
    private static final String SESSION_SOURCE_API = "API";
    private static final String CONTENT_TYPE_TEXT = "TEXT";
    private static final String ROLE_USER = "user";
    private static final String ROLE_ASSISTANT = "assistant";
    private static final DateTimeFormatter CONVERSATION_ID_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final ObjectMapper objectMapper;
    private final PromptTemplateService promptTemplateService;

    public ConversationContextService(
            ChatSessionMapper chatSessionMapper,
            ChatMessageMapper chatMessageMapper,
            ObjectMapper objectMapper,
            PromptTemplateService promptTemplateService
    ) {
        this.chatSessionMapper = chatSessionMapper;
        this.chatMessageMapper = chatMessageMapper;
        this.objectMapper = objectMapper;
        this.promptTemplateService = promptTemplateService;
    }

    ConversationContextService(
            ChatSessionMapper chatSessionMapper,
            ChatMessageMapper chatMessageMapper,
            ObjectMapper objectMapper
    ) {
        this(chatSessionMapper, chatMessageMapper, objectMapper, null);
    }

    public List<Map<String, String>> buildMessages(String conversationId, String prompt) {
        String resolvedConversationId = requireConversationId(conversationId);
        String normalizedPrompt = normalizePrompt(prompt);
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", resolveSystemPrompt()));
        for (ChatMessage message : loadRecentMessages(resolvedConversationId)) {
            messages.add(Map.of("role", message.getRole(), "content", message.getContent()));
        }
        messages.add(Map.of("role", ROLE_USER, "content", normalizedPrompt));
        return messages;
    }

    @Transactional
    public ChatTurnContext startTurn(String conversationId, String prompt, String modelName) {
        return startTurn(conversationId, prompt, modelName, prompt);
    }

    @Transactional
    public ChatTurnContext startTurn(String conversationId, String prompt, String modelName, String modelPrompt) {
        Long userId = UserContextHolder.get().userId();
        String normalizedPrompt = normalizePrompt(prompt);
        String normalizedModelPrompt = normalizePrompt(modelPrompt);
        String resolvedConversationId = resolveConversationId(conversationId);
        ChatSession session = ensureSession(resolvedConversationId, userId, normalizedPrompt);
        List<Map<String, String>> messages = buildMessages(resolvedConversationId, normalizedModelPrompt);
        String userMessageId = nextMessageId("u");
        String assistantMessageId = nextMessageId("a");
        persistMessage(session.getConversationId(), userId, userMessageId, ROLE_USER, normalizedPrompt, CONTENT_TYPE_TEXT, modelName, null, buildMetadata("user", modelName, false));
        touchSession(session);
        return new ChatTurnContext(session.getConversationId(), userMessageId, assistantMessageId, normalizedModelPrompt, messages);
    }

    @Transactional
    public void completeTurn(ChatTurnContext context, String answer, String modelName, boolean streamed) {
        completeTurn(context, answer, modelName, streamed, null);
    }

    @Transactional
    public void completeTurn(ChatTurnContext context, String answer, String modelName, boolean streamed, HybridRetrievalResponse retrievalResponse) {
        if (context == null) {
            throw new BusinessException(500, "会话上下文不存在");
        }
        String normalizedAnswer = normalizeAnswer(answer);
        if (normalizedAnswer == null) {
            throw new BusinessException(500, "模型未返回有效内容");
        }
        Long userId = UserContextHolder.get().userId();
        ChatSession session = getSessionOrThrow(context.conversationId(), userId);
        String metadataJson = buildRagMetadata("assistant", modelName, streamed, retrievalResponse);
        persistMessage(session.getConversationId(), userId, context.assistantMessageId(), ROLE_ASSISTANT, normalizedAnswer, CONTENT_TYPE_TEXT, modelName, context.userMessageId(), metadataJson);
        touchSession(session);
    }

    public String resolveConversationId(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return buildConversationId();
        }
        String normalizedConversationId = conversationId.strip();
        if ("mvp-chat".equalsIgnoreCase(normalizedConversationId) || "default".equalsIgnoreCase(normalizedConversationId)) {
            return buildConversationId();
        }
        return normalizedConversationId;
    }

    public void ensureConversationOwner(String conversationId) {
        Long userId = UserContextHolder.get().userId();
        getSessionOrThrow(requireConversationId(conversationId), userId);
    }

    private ChatSession ensureSession(String conversationId, Long userId, String prompt) {
        ChatSession session = getSession(conversationId);
        if (session != null) {
            if (!Objects.equals(session.getUserId(), userId)) {
                throw new BusinessException(403, "无权访问该会话");
            }
            return session;
        }

        ChatSession created = new ChatSession();
        created.setConversationId(conversationId);
        created.setUserId(userId);
        created.setTitle(buildTitle(prompt));
        created.setMode(SESSION_MODE_CHAT);
        created.setStatus(SESSION_STATUS_ACTIVE);
        created.setSource(SESSION_SOURCE_API);
        created.setCreatedAt(LocalDateTime.now());
        created.setUpdatedAt(created.getCreatedAt());
        created.setDeleted(0);
        chatSessionMapper.insert(created);
        return created;
    }

    private ChatSession getSessionOrThrow(String conversationId, Long userId) {
        ChatSession session = getSession(conversationId);
        if (session == null) {
            throw new BusinessException(404, "会话不存在");
        }
        if (!Objects.equals(session.getUserId(), userId)) {
            throw new BusinessException(403, "无权访问该会话");
        }
        return session;
    }

    private ChatSession getSession(String conversationId) {
        return chatSessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getConversationId, conversationId)
                .eq(ChatSession::getDeleted, 0)
                .last("LIMIT 1"));
    }

    private List<ChatMessage> loadRecentMessages(String conversationId) {
        List<ChatMessage> recentMessages = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)
                .eq(ChatMessage::getDeleted, 0)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + MAX_HISTORY_MESSAGES));
        Collections.reverse(recentMessages);
        return recentMessages;
    }

    private void persistMessage(
            String conversationId,
            Long userId,
            String messageId,
            String role,
            String content,
            String contentType,
            String modelName,
            String parentMessageId,
            String metadataJson
    ) {
        ChatMessage message = new ChatMessage();
        message.setMessageId(messageId);
        message.setConversationId(conversationId);
        message.setUserId(userId);
        message.setRole(role);
        message.setContent(content);
        message.setContentType(contentType);
        message.setModelName(modelName);
        message.setParentMessageId(parentMessageId);
        message.setMetadataJson(metadataJson);
        message.setCreatedAt(LocalDateTime.now());
        message.setDeleted(0);
        chatMessageMapper.insert(message);
    }

    private void touchSession(ChatSession session) {
        session.setUpdatedAt(LocalDateTime.now());
        chatSessionMapper.updateById(session);
    }

    private String buildMetadata(String role, String modelName, boolean streamed) {
        return buildRagMetadata(role, modelName, streamed, null);
    }

    private String buildRagMetadata(String role, String modelName, boolean streamed, HybridRetrievalResponse retrievalResponse) {
        try {
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("role", role);
            metadata.put("modelName", modelName == null ? "" : modelName);
            metadata.put("streamed", streamed);

            List<RagEvidence> textEvidences = retrievalResponse == null ? List.of()
                    : retrievalResponse.textEvidences() == null ? List.of() : retrievalResponse.textEvidences();
            List<RagEvidence> imageEvidences = retrievalResponse == null ? List.of()
                    : retrievalResponse.imageEvidences() == null ? List.of() : retrievalResponse.imageEvidences();

            metadata.put("retrievalEvidence", textEvidences.stream()
                    .map(e -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("documentId", e.documentId());
                        item.put("chunkId", e.chunkId() != null ? e.chunkId() : "");
                        item.put("score", e.score() == null ? 0.0 : e.score());
                        item.put("source", e.sourceLocation() != null ? e.sourceLocation() : "");
                        if (e.metadata() != null) {
                            if (e.metadata().get("retrievalScore") != null) {
                                item.put("retrievalScore", e.metadata().get("retrievalScore"));
                            }
                            if (e.metadata().get("rerankScore") != null) {
                                item.put("rerankScore", e.metadata().get("rerankScore"));
                            }
                            if (e.metadata().get("rerankRank") != null) {
                                item.put("rerankRank", e.metadata().get("rerankRank"));
                            }
                        }
                        return item;
                    }).toList());
            metadata.put("imageEvidence", imageEvidences.stream()
                    .map(img -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("imageId", img.imageId() != null ? img.imageId() : "");
                        item.put("description", img.content() != null
                                ? img.content().substring(0, Math.min(100, img.content().length())) : "");
                        item.put("score", img.score() == null ? 0.0 : img.score());
                        if (img.metadata() != null) {
                            if (img.metadata().get("retrievalScore") != null) {
                                item.put("retrievalScore", img.metadata().get("retrievalScore"));
                            }
                            if (img.metadata().get("rerankScore") != null) {
                                item.put("rerankScore", img.metadata().get("rerankScore"));
                            }
                        }
                        return item;
                    }).toList());
            metadata.put("rerankProvider", "qwen3-rerank");
            return objectMapper.writeValueAsString(metadata);
        } catch (Exception exception) {
            throw new BusinessException(500, "会话元数据序列化失败");
        }
    }

    private String resolveSystemPrompt() {
        return promptTemplateService != null
                ? promptTemplateService.renderOrDefault("conversation_system", null, FALLBACK_SYSTEM_PROMPT)
                : FALLBACK_SYSTEM_PROMPT;
    }

    private String normalizePrompt(String prompt) {
        if (prompt != null && !prompt.isBlank()) {
            return prompt.strip();
        }
        return promptTemplateService != null
                ? promptTemplateService.renderOrDefault("conversation_default_prompt", null, FALLBACK_DEFAULT_PROMPT)
                : FALLBACK_DEFAULT_PROMPT;
    }

    private String normalizeAnswer(String answer) {
        return answer == null ? null : answer.strip();
    }

    private String buildTitle(String prompt) {
        String value = normalizePrompt(prompt).replaceAll("\\s+", " ");
        return truncate(value, 80);
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private String buildConversationId() {
        return "conv-" + LocalDateTime.now().format(CONVERSATION_ID_FORMATTER) + "-" + shortId();
    }

    private String nextMessageId(String prefix) {
        return "msg-" + prefix + "-" + shortId();
    }

    private String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private String requireConversationId(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            throw new BusinessException(400, "conversationId 不能为空");
        }
        return conversationId.strip();
    }

    public record ChatTurnContext(
            String conversationId,
            String userMessageId,
            String assistantMessageId,
            String prompt,
            List<Map<String, String>> messages
    ) {
    }
}
