package com.it.g.aifix.service.model;

import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class ConversationContextService {

    private static final int MAX_HISTORY_MESSAGES = 10;
    private final ConcurrentMap<String, Deque<Message>> conversations = new ConcurrentHashMap<>();

    public List<Map<String, String>> buildMessages(String conversationId, String prompt) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", "你是设备检修知识检索与作业系统的专业助手。"));
        Deque<Message> history = conversations.get(resolveConversationId(conversationId));
        if (history != null) {
            for (Message message : history) {
                messages.add(Map.of("role", message.role(), "content", message.content()));
            }
        }
        messages.add(Map.of("role", "user", "content", prompt));
        return messages;
    }

    public void appendExchange(String conversationId, String prompt, String answer) {
        if (answer == null || answer.isBlank()) {
            return;
        }
        Deque<Message> history = conversations.computeIfAbsent(resolveConversationId(conversationId), ignored -> new ArrayDeque<>());
        synchronized (history) {
            history.addLast(new Message("user", prompt));
            history.addLast(new Message("assistant", answer));
            while (history.size() > MAX_HISTORY_MESSAGES) {
                history.removeFirst();
            }
        }
    }

    private String resolveConversationId(String conversationId) {
        return conversationId == null || conversationId.isBlank() ? "default" : conversationId;
    }

    private record Message(String role, String content) {
    }
}
