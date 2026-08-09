package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.ChatSessionCreateRequest;
import com.it.g.aifix.dto.ChatSessionDetailResponse;
import com.it.g.aifix.dto.ChatSessionMessageResponse;
import com.it.g.aifix.dto.ChatSessionRenameRequest;
import com.it.g.aifix.dto.ChatSessionSummaryResponse;
import com.it.g.aifix.entity.ChatMessage;
import com.it.g.aifix.entity.ChatSession;
import com.it.g.aifix.mapper.ChatMessageMapper;
import com.it.g.aifix.mapper.ChatSessionMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
public class ChatSessionService {

    private static final String MODE_CHAT = "CHAT";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_DELETED = "DELETED";
    private static final DateTimeFormatter ID_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;

    public ChatSessionService(ChatSessionMapper chatSessionMapper, ChatMessageMapper chatMessageMapper) {
        this.chatSessionMapper = chatSessionMapper;
        this.chatMessageMapper = chatMessageMapper;
    }

    public List<ChatSessionSummaryResponse> listMine() {
        Long userId = currentUser().userId();
        List<ChatSession> sessions = chatSessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getUserId, userId)
                .eq(ChatSession::getDeleted, 0)
                .orderByDesc(ChatSession::getUpdatedAt)
                .last("LIMIT 50"));
        return sessions.stream().map(this::toSummary).toList();
    }

    @Transactional
    public ChatSessionSummaryResponse create(ChatSessionCreateRequest request) {
        AuthPrincipal principal = currentUser();
        LocalDateTime now = LocalDateTime.now();
        ChatSession session = new ChatSession();
        session.setConversationId(generateConversationId());
        session.setUserId(principal.userId());
        session.setTitle(normalizeTitle(request == null ? null : request.title(), "新建对话"));
        session.setMode(MODE_CHAT);
        session.setStatus(STATUS_ACTIVE);
        session.setSource("WEB");
        session.setCreatedAt(now);
        session.setUpdatedAt(now);
        session.setDeleted(0);
        chatSessionMapper.insert(session);
        return toSummary(session);
    }

    public ChatSessionDetailResponse get(String conversationId) {
        ChatSession session = loadOwned(conversationId);
        List<ChatMessage> messages = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, session.getConversationId())
                .eq(ChatMessage::getDeleted, 0)
                .orderByAsc(ChatMessage::getId));
        return new ChatSessionDetailResponse(
                session.getConversationId(), session.getTitle(), session.getMode(), session.getStatus(),
                session.getCreatedAt(), session.getUpdatedAt(),
                messages == null ? List.of() : messages.stream().map(this::toMessage).toList()
        );
    }

    @Transactional
    public ChatSessionSummaryResponse rename(String conversationId, ChatSessionRenameRequest request) {
        ChatSession session = loadOwned(conversationId);
        session.setTitle(normalizeTitle(request == null ? null : request.title(), session.getTitle()));
        session.setUpdatedAt(LocalDateTime.now());
        chatSessionMapper.updateById(session);
        return toSummary(session);
    }

    @Transactional
    public void delete(String conversationId) {
        ChatSession session = loadOwned(conversationId);
        LocalDateTime now = LocalDateTime.now();
        session.setDeleted(1);
        session.setStatus(STATUS_DELETED);
        session.setUpdatedAt(now);
        chatSessionMapper.updateById(session);
        chatMessageMapper.update(null, new LambdaUpdateWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, session.getConversationId())
                .eq(ChatMessage::getDeleted, 0)
                .set(ChatMessage::getDeleted, 1));
    }

    private ChatSessionSummaryResponse toSummary(ChatSession session) {
        Long count = chatMessageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, session.getConversationId())
                .eq(ChatMessage::getDeleted, 0));
        return new ChatSessionSummaryResponse(
                session.getConversationId(), session.getTitle(), session.getMode(), session.getStatus(),
                session.getCreatedAt(), session.getUpdatedAt(), count == null ? 0L : count
        );
    }

    private ChatSessionMessageResponse toMessage(ChatMessage message) {
        return new ChatSessionMessageResponse(
                message.getMessageId(), message.getRole(), message.getContent(), message.getContentType(),
                message.getModelName(), message.getCreatedAt()
        );
    }

    private ChatSession loadOwned(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            throw BusinessException.badRequest("conversationId 不能为空");
        }
        Long userId = currentUser().userId();
        ChatSession session = chatSessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getConversationId, conversationId.strip())
                .eq(ChatSession::getUserId, userId)
                .eq(ChatSession::getDeleted, 0)
                .last("LIMIT 1"));
        if (session == null) {
            throw BusinessException.badRequest("会话不存在");
        }
        return session;
    }

    private AuthPrincipal currentUser() {
        AuthPrincipal principal = UserContextHolder.get();
        if (principal.userId() == null) throw BusinessException.unauthorized("用户未登录");
        return principal;
    }

    private String normalizeTitle(String title, String fallback) {
        String normalized = title == null ? "" : title.strip();
        if (normalized.isBlank()) normalized = fallback == null ? "新建对话" : fallback;
        return normalized.length() > 100 ? normalized.substring(0, 100) : normalized;
    }

    private String generateConversationId() {
        return "chat-" + LocalDateTime.now().format(ID_TIME_FORMAT) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
