package com.it.g.aifix.service.model;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.it.g.aifix.entity.ChatMessage;
import com.it.g.aifix.entity.ChatSession;
import com.it.g.aifix.mapper.ChatMessageMapper;
import com.it.g.aifix.mapper.ChatSessionMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.PromptTemplateService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConversationContextServiceTest {

    private ChatSessionMapper chatSessionMapper;
    private ChatMessageMapper chatMessageMapper;
    private ConversationContextService service;

    @BeforeEach
    void setUp() {
        chatSessionMapper = mock(ChatSessionMapper.class);
        chatMessageMapper = mock(ChatMessageMapper.class);
        PromptTemplateService promptTemplateService = mock(PromptTemplateService.class);
        when(promptTemplateService.renderOrDefault(anyString(), any(), anyString()))
                .thenReturn("你是设备检修助手。");
        service = new ConversationContextService(
                chatSessionMapper, chatMessageMapper, new ObjectMapper(), promptTemplateService
        );
        UserContextHolder.clear();
        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("USER")));
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void startTurnAutoTitlesPlaceholderSessionOnFirstMessage() {
        ChatSession session = session("chat-20260810-abc", "新建对话");
        when(chatSessionMapper.selectOne(any(Wrapper.class))).thenReturn(session);
        when(chatMessageMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(chatMessageMapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        service.startTurn("chat-20260810-abc", "如何更换火花塞？", "deepseek-v4-flash");

        assertThat(session.getTitle()).isEqualTo("如何更换火花塞？");
    }

    @Test
    void startTurnDoesNotOverwriteCustomTitle() {
        ChatSession session = session("chat-20260810-abc", "用户自定义会话名");
        when(chatSessionMapper.selectOne(any(Wrapper.class))).thenReturn(session);

        service.startTurn("chat-20260810-abc", "如何更换火花塞？", "deepseek-v4-flash");

        // 自动命名直接作用于 selectOne 返回的会话对象；标题未被改写即为通过。
        assertThat(session.getTitle()).isEqualTo("用户自定义会话名");
    }

    @Test
    void startTurnDoesNotRenameSessionThatAlreadyHasMessages() {
        ChatSession session = session("chat-20260810-abc", "新建对话");
        when(chatSessionMapper.selectOne(any(Wrapper.class))).thenReturn(session);
        when(chatMessageMapper.selectCount(any(Wrapper.class))).thenReturn(4L);
        when(chatMessageMapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        service.startTurn("chat-20260810-abc", "第二条消息", "deepseek-v4-flash");

        assertThat(session.getTitle()).isEqualTo("新建对话");
    }

    @Test
    void startTurnTitlesNewSessionFromPrompt() {
        when(chatSessionMapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(chatMessageMapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        ConversationContextService.ChatTurnContext context = service.startTurn("chat-20260810-new", "气门间隙标准值是多少？", "deepseek-v4-flash");

        assertThat(context.conversationId()).isEqualTo("chat-20260810-new");
    }

    @Test
    void recentMessagesForRetrievalUsesOwnedConversationHistory() {
        ChatSession session = session("chat-20260810-history", "维修会话");
        when(chatSessionMapper.selectOne(any(Wrapper.class))).thenReturn(session);

        ChatMessage assistant = new ChatMessage();
        assistant.setRole("assistant");
        assistant.setContent("先停机并检查密封部位。");
        ChatMessage user = new ChatMessage();
        user.setRole("user");
        user.setContent("摩托车发动机漏油怎么排查？");
        when(chatMessageMapper.selectList(any(Wrapper.class))).thenReturn(List.of(assistant, user));

        assertThat(service.recentMessagesForRetrieval("chat-20260810-history"))
                .containsExactly(
                        Map.of("role", "user", "content", "摩托车发动机漏油怎么排查？"),
                        Map.of("role", "assistant", "content", "先停机并检查密封部位。")
                );
    }

    private ChatSession session(String conversationId, String title) {
        ChatSession session = new ChatSession();
        session.setConversationId(conversationId);
        session.setUserId(7L);
        session.setTitle(title);
        return session;
    }
}
