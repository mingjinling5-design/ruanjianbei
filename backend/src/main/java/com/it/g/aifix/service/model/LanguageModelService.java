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

    SseEmitter streamChat(String conversationId, String prompt);

    default SseEmitter streamChat(String conversationId, String prompt, ChatGenerationOptions options) {
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        return streamChat(conversationId, safeOptions.effectivePrompt(prompt));
    }
}
