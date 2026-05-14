package com.it.g.aifix.service.model;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface LanguageModelService {

    String chat(String conversationId, String prompt);

    SseEmitter streamChat(String conversationId, String prompt);
}
