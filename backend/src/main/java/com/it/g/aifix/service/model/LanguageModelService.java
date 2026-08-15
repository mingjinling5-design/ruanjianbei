package com.it.g.aifix.service.model;

import com.it.g.aifix.dto.ChatGenerationOptions;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface LanguageModelService {

    /**
     * Returns the configured chat model for structured turn logging.
     * Implementations used in tests can rely on the class-name fallback.
     */
    default String selectedModel() {
        return getClass().getSimpleName();
    }

    String chat(String conversationId, String prompt);

    default String chat(String conversationId, String prompt, ChatGenerationOptions options) {
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        return chat(conversationId, safeOptions.effectivePrompt(prompt));
    }

    /**
     * 无痕对话：不创建会话、不写入对话历史。
     * 适用于后台生成草稿、总结等内部用途（如工单处理草案），避免污染聊天会话历史。
     */
    default String chatWithoutTrace(String prompt, ChatGenerationOptions options) {
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        return chat(null, safeOptions.effectivePrompt(prompt), safeOptions);
    }

    SseEmitter streamChat(String conversationId, String prompt);

    default SseEmitter streamChat(String conversationId, String prompt, ChatGenerationOptions options) {
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        return streamChat(conversationId, safeOptions.effectivePrompt(prompt));
    }
}
