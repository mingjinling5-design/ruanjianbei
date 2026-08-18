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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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

    private static final int DEFAULT_MAX_HISTORY_TOKENS = 3000;
    private static final int DEFAULT_HISTORY_FETCH_LIMIT = 50;
    private static final String FALLBACK_SYSTEM_PROMPT = "你是设备检修知识检索与问答系统的专业助手，回答要简洁、准确、可执行。";
    private static final String FALLBACK_DEFAULT_PROMPT = "请结合当前设备故障现象给出诊断建议。";
    private static final String SESSION_MODE_CHAT = "CHAT";
    private static final String SESSION_STATUS_ACTIVE = "ACTIVE";
    private static final String SESSION_SOURCE_API = "API";
    private static final String TITLE_PLACEHOLDER = "新建对话";
    private static final String CONTENT_TYPE_TEXT = "TEXT";
    private static final String ROLE_USER = "user";
    private static final String ROLE_ASSISTANT = "assistant";
    private static final DateTimeFormatter CONVERSATION_ID_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final ObjectMapper objectMapper;
    private final PromptTemplateService promptTemplateService;
    private final int maxHistoryTokens;
    private final int historyFetchLimit;

    @Autowired
    public ConversationContextService(
            ChatSessionMapper chatSessionMapper,
            ChatMessageMapper chatMessageMapper,
            ObjectMapper objectMapper,
            PromptTemplateService promptTemplateService,
            @Value("${aifix.conversation.max-history-tokens:3000}") int maxHistoryTokens,
            @Value("${aifix.conversation.history-fetch-limit:50}") int historyFetchLimit
    ) {
        this.chatSessionMapper = chatSessionMapper;
        this.chatMessageMapper = chatMessageMapper;
        this.objectMapper = objectMapper;
        this.promptTemplateService = promptTemplateService;
        this.maxHistoryTokens = Math.max(256, maxHistoryTokens);
        this.historyFetchLimit = Math.max(10, Math.min(200, historyFetchLimit));
    }

    public ConversationContextService(
            ChatSessionMapper chatSessionMapper,
            ChatMessageMapper chatMessageMapper,
            ObjectMapper objectMapper,
            PromptTemplateService promptTemplateService
    ) {
        this(chatSessionMapper, chatMessageMapper, objectMapper, promptTemplateService,
                DEFAULT_MAX_HISTORY_TOKENS, DEFAULT_HISTORY_FETCH_LIMIT);
    }

    public List<Map<String, String>> buildMessages(String conversationId, String prompt) {
        return buildMessages(conversationId, prompt, null, false);
    }

    public List<Map<String, String>> buildMessages(String conversationId, String prompt, String customSystemPrompt) {
        return buildMessages(conversationId, prompt, customSystemPrompt, false);
    }

    public List<Map<String, String>> buildMessages(String conversationId, String prompt, String customSystemPrompt, boolean skipHistory) {
        String resolvedConversationId = requireConversationId(conversationId);
        String normalizedPrompt = normalizePrompt(prompt);
        List<Map<String, String>> messages = new ArrayList<>();
        String systemPrompt = (customSystemPrompt != null && !customSystemPrompt.isBlank())
                ? customSystemPrompt
                : resolveSystemPrompt();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        if (!skipHistory) {
            for (ChatMessage message : loadRecentMessages(resolvedConversationId)) {
                messages.add(Map.of("role", message.getRole(), "content", message.getContent()));
            }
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
        autoTitlePlaceholderSession(session, normalizedPrompt);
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
        persistAssistantMessage(session.getConversationId(), userId, context.assistantMessageId(), normalizedAnswer,
                modelName, context.userMessageId(), metadataJson);
        touchSession(session);
    }

    @Transactional
    public void persistPartialTurn(ChatTurnContext context, String answer, String modelName, boolean streamed,
                                   HybridRetrievalResponse retrievalResponse) {
        if (context == null || answer == null || answer.isBlank()) {
            return;
        }
        Long userId = UserContextHolder.get().userId();
        ChatSession session = getSessionOrThrow(context.conversationId(), userId);
        persistAssistantMessage(session.getConversationId(), userId, context.assistantMessageId(), answer,
                modelName, context.userMessageId(), buildRagMetadata("assistant", modelName, streamed, retrievalResponse));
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

    /**
     * 返回当前用户会话中可用于检索改写的历史消息。
     *
     * 模型上下文和 RAG 检索上下文是两条独立链路：模型可以拿到历史消息，
     * 但仅凭“然后呢？”这类短追问无法召回上一轮主题。因此这里复用同一份
     * 已裁剪、已按用户隔离的会话历史，交给 RAG 做主题锚定。
     */
    public List<Map<String, String>> recentMessagesForRetrieval(String conversationId) {
        Long userId = UserContextHolder.get().userId();
        String resolvedConversationId = requireConversationId(conversationId);
        getSessionOrThrow(resolvedConversationId, userId);
        return loadRecentMessages(resolvedConversationId).stream()
                .filter(message -> message.getRole() != null
                        && message.getContent() != null
                        && !message.getContent().isBlank())
                .map(message -> Map.of(
                        "role", message.getRole(),
                        "content", message.getContent()
                ))
                .toList();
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

    /**
     * 前端“新建对话”预建的服务端会话标题固定为“新建对话”，
     * 首条用户消息到达时按问题内容自动命名，恢复合并前“标题随对话内容变化”的行为；
     * 已被用户重命名的会话不得覆盖。
     */
    private void autoTitlePlaceholderSession(ChatSession session, String prompt) {
        String title = session.getTitle();
        if (title != null && !title.isBlank() && !TITLE_PLACEHOLDER.equals(title.strip())) {
            return;
        }
        Long messageCount = chatMessageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, session.getConversationId())
                .eq(ChatMessage::getDeleted, 0));
        if (messageCount != null && messageCount > 0) {
            return;
        }
        session.setTitle(buildTitle(prompt));
        chatSessionMapper.updateById(session);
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
        List<ChatMessage> selectedMessages = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)
                .eq(ChatMessage::getDeleted, 0)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + historyFetchLimit));
        if (selectedMessages == null || selectedMessages.isEmpty()) {
            return List.of();
        }
        // Mapper implementations normally return ArrayList, but tests/cache adapters may
        // return an immutable list. Copy before reversing so context loading is stable.
        List<ChatMessage> recentMessages = new ArrayList<>(selectedMessages);
        Collections.reverse(recentMessages);
        List<ChatMessage> selected = new ArrayList<>();
        int tokens = 0;
        for (int index = recentMessages.size() - 1; index >= 0; index--) {
            ChatMessage message = recentMessages.get(index);
            int messageTokens = estimateTokens(message.getContent());
            if (!selected.isEmpty() && tokens + messageTokens > maxHistoryTokens) {
                break;
            }
            selected.add(0, message);
            tokens += messageTokens;
        }
        while (!selected.isEmpty() && !ROLE_USER.equals(selected.get(0).getRole())) {
            selected.remove(0);
        }
        return selected;
    }

    private int estimateTokens(String content) {
        if (content == null || content.isBlank()) {
            return 1;
        }
        return Math.max(1, (content.length() + 1) / 2);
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

    private void persistAssistantMessage(
            String conversationId,
            Long userId,
            String messageId,
            String content,
            String modelName,
            String parentMessageId,
            String metadataJson
    ) {
        ChatMessage existing = chatMessageMapper.selectOne(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getMessageId, messageId)
                .eq(ChatMessage::getDeleted, 0)
                .last("LIMIT 1"));
        if (existing == null) {
            persistMessage(conversationId, userId, messageId, ROLE_ASSISTANT, content, CONTENT_TYPE_TEXT,
                    modelName, parentMessageId, metadataJson);
            return;
        }
        existing.setContent(content);
        existing.setModelName(modelName);
        existing.setParentMessageId(parentMessageId);
        existing.setMetadataJson(metadataJson);
        chatMessageMapper.updateById(existing);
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
                        return item;
                    }).toList());
            metadata.put("imageEvidence", imageEvidences.stream()
                    .map(img -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("imageId", img.imageId() != null ? img.imageId() : "");
                        item.put("description", img.content() != null
                                ? img.content().substring(0, Math.min(100, img.content().length())) : "");
                        item.put("score", img.score() == null ? 0.0 : img.score());
                        return item;
                    }).toList());
            metadata.put("rerankProvider", "qwen3-rerank");
            return objectMapper.writeValueAsString(metadata);
        } catch (Exception exception) {
            throw new BusinessException(500, "会话元数据序列化失败");
        }
    }

    private String resolveSystemPrompt() {
        return promptTemplateService.renderOrDefault("conversation_system", null, FALLBACK_SYSTEM_PROMPT);
    }

    private String normalizePrompt(String prompt) {
        if (prompt != null && !prompt.isBlank()) {
            return prompt.strip();
        }
        return promptTemplateService.renderOrDefault("conversation_default_prompt", null, FALLBACK_DEFAULT_PROMPT);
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
