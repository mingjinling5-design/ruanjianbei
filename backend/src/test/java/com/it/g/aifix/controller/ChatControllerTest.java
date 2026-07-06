package com.it.g.aifix.controller;

import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.common.GlobalExceptionHandler;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagChatResult;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.service.RagOrchestratorService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChatControllerTest {

    @Test
    void chatAcceptsLegacyQuestionFieldAndReturnsEvidence() throws Exception {
        RagOrchestratorService service = mock(RagOrchestratorService.class);
        RagEvidence evidence = evidence();
        HybridRetrievalResponse retrieval = new HybridRetrievalResponse(
                "DX-2025",
                List.of(evidence),
                List.of(),
                List.of(evidence),
                0.8
        );
        when(service.chat(eq("conv-1"), eq("DX-2025 E03"), any(), eq(true), eq(3), eq(2), eq(List.of())))
                .thenReturn(new RagChatResult("answer", List.of(), retrieval));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ChatController(service)).build();

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "conversationId": "conv-1",
                                  "question": "DX-2025 E03",
                                  "useKnowledge": true,
                                  "topK": 3,
                                  "imageTopK": 2,
                                  "returnEvidence": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.answer").value("answer"))
                .andExpect(jsonPath("$.data.references[0].title").value("manual"))
                .andExpect(jsonPath("$.data.mergedEvidences[0].content").value("torque mark"));
    }

    @Test
    void chatReturnsRetrievalEvidenceWhenModelPathDegrades() throws Exception {
        RagOrchestratorService service = mock(RagOrchestratorService.class);
        RagEvidence evidence = evidence();
        HybridRetrievalResponse retrieval = new HybridRetrievalResponse(
                "DX-2025",
                List.of(evidence),
                List.of(),
                List.of(evidence),
                0.8
        );
        when(service.chat(eq("conv-2"), eq("DX-2025 E03"), any(), eq(true), eq(3), eq(2), eq(List.of())))
                .thenThrow(new BusinessException(500, "model unavailable"));
        when(service.retrieveOnly(eq("DX-2025 E03"), any(), eq(true), eq(3), eq(2)))
                .thenReturn(new RagChatResult("", List.of(), retrieval));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ChatController(service)).build();

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "conversationId": "conv-2",
                                  "question": "DX-2025 E03",
                                  "useKnowledge": true,
                                  "topK": 3,
                                  "imageTopK": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.degraded").value(true))
                .andExpect(jsonPath("$.data.answer").value(org.hamcrest.Matchers.containsString("当前外部模型服务暂时不可用")))
                .andExpect(jsonPath("$.data.references[0].title").value("manual"));

        verify(service).retrieveOnly(eq("DX-2025 E03"), any(), eq(true), eq(3), eq(2));
    }

    @Test
    void chatRethrowsAuthorizationBusinessExceptionInsteadOfDegrading() throws Exception {
        RagOrchestratorService service = mock(RagOrchestratorService.class);
        when(service.chat(eq("conv-forbidden"), eq("DX-2025 E03"), any(), eq(true), eq(3), eq(2), eq(List.of())))
                .thenThrow(BusinessException.forbidden("Permission denied"));

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new ChatController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "conversationId": "conv-forbidden",
                                  "question": "DX-2025 E03",
                                  "useKnowledge": true,
                                  "topK": 3,
                                  "imageTopK": 2
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.message").value("Permission denied"));

        verify(service, never()).retrieveOnly(any(), any(), any(), any(), any());
    }

    private RagEvidence evidence() {
        return new RagEvidence(
                RagEvidenceType.TEXT,
                1L,
                2L,
                null,
                "manual",
                "torque mark",
                null,
                3,
                0.9,
                Map.of("retrievalScore", 0.9)
        );
    }
}
