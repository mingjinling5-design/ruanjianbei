package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.mapper.SopTemplateMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.model.LanguageModelService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class WorkflowServiceTest {

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void generateGuideCarriesUserContextIntoAsyncModelCall() {
        AtomicReference<AuthPrincipal> seenPrincipal = new AtomicReference<>();
        LanguageModelService languageModelService = new TestLanguageModelService((conversationId, prompt) -> {
            seenPrincipal.set(UserContextHolder.get());
            return """
                    [
                      {"title":"Isolate power","risk":"high","content":"Stop and lock out the machine.","tip":"Wait for cooling."}
                    ]
                    """;
        });
        WorkflowService service = new WorkflowService(
                mock(SopTemplateMapper.class),
                new ObjectMapper(),
                languageModelService,
                mock(PromptTemplateService.class)
        );
        UserContextHolder.set(new AuthPrincipal(23L, "guide-user", List.of("USER")));

        List<Map<String, Object>> steps = service.generateGuide(Map.of(
                "basis", "VF-800 fan bearing overheating",
                "deviceModel", "VF-800"
        ));

        assertThat(seenPrincipal.get()).isNotNull();
        assertThat(seenPrincipal.get().userId()).isEqualTo(23L);
        assertThat(steps).hasSize(1);
        assertThat(steps.get(0)).containsEntry("title", "Isolate power");
    }

    private record TestLanguageModelService(ChatHandler handler) implements LanguageModelService {

        @Override
        public String chat(String conversationId, String prompt) {
            return handler.chat(conversationId, prompt);
        }

        @Override
        public SseEmitter streamChat(String conversationId, String prompt) {
            return new SseEmitter();
        }
    }

    private interface ChatHandler {
        String chat(String conversationId, String prompt);
    }
}
