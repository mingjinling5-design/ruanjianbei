package com.it.g.aifix.common;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class GlobalExceptionHandlerTest {

    @Test
    void businessExceptionUsesJsonEvenWhenSseIsAccepted() throws Exception {
        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new SseController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(post("/sse-auth").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("Token expired"));
    }

    @Test
    void clientDisconnectDoesNotAttemptAnotherErrorResponse() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        assertDoesNotThrow(() -> handler.handleAsyncRequestNotUsableException(
                new AsyncRequestNotUsableException("ServletOutputStream failed to write: Broken pipe")
        ));
    }

    @RestController
    private static class SseController {
        @PostMapping(value = "/sse-auth", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
        void sseAuth() {
            throw new BusinessException(401, "Token expired");
        }
    }
}
