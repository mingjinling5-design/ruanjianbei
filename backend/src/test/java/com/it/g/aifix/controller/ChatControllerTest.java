package com.it.g.aifix.controller;

import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.LegacyChatRequest;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    void chatReturnsExplicitNoEvidenceDegradationWhenModelAndKnowledgeAreUnavailable() throws Exception {
        RagOrchestratorService service = mock(RagOrchestratorService.class);
        HybridRetrievalResponse noEvidence = new HybridRetrievalResponse(
                "DX-2025 E03", List.of(), List.of(), List.of(), 0D
        );
        when(service.chat(eq("conv-3"), eq("DX-2025 E03"), any(), eq(true), eq(3), eq(2), eq(List.of())))
                .thenThrow(new BusinessException(500, "model unavailable"));
        when(service.retrieveOnly(eq("DX-2025 E03"), any(), eq(true), eq(3), eq(2)))
                .thenReturn(new RagChatResult("", List.of(), noEvidence));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ChatController(service)).build();

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "conversationId": "conv-3",
                                  "question": "DX-2025 E03",
                                  "useKnowledge": true,
                                  "topK": 3,
                                  "imageTopK": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.degraded").value(true))
                .andExpect(jsonPath("$.data.references").isEmpty())
                .andExpect(jsonPath("$.data.answer").value(org.hamcrest.Matchers.containsString("未生成维修结论")))
                .andExpect(jsonPath("$.data.answer").value(org.hamcrest.Matchers.containsString("保守降级模式")));

        verify(service).retrieveOnly(eq("DX-2025 E03"), any(), eq(true), eq(3), eq(2));
    }

    @Test
    void chatDoesNotExposeKnowledgeGraphEvidenceAsFinalReference() throws Exception {
        RagOrchestratorService service = mock(RagOrchestratorService.class);
        RagEvidence graphEvidence = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 99L, null, "graph", "知识图谱关系：轴承 → 更换", null, null, 0.62D,
                Map.of("source", "knowledge_graph", "supplemental", true));
        HybridRetrievalResponse retrieval = new HybridRetrievalResponse(
                "bearing",
                List.of(graphEvidence),
                List.of(),
                List.of(graphEvidence),
                0.62D
        );
        when(service.chat(eq("conv-graph"), eq("bearing"), any(), eq(true), eq(3), eq(2), eq(List.of())))
                .thenReturn(new RagChatResult("answer", List.of(), retrieval));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ChatController(service)).build();

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "conversationId": "conv-graph",
                                  "question": "bearing",
                                  "useKnowledge": true,
                                  "topK": 3,
                                  "imageTopK": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.references").isEmpty())
                .andExpect(jsonPath("$.data.textEvidences[0].metadata.source").value("knowledge_graph"))
                .andExpect(jsonPath("$.data.mergedEvidences[0].metadata.supplemental").value(true));
    }

    @Test
    void chatPreservesBusinessErrorsInsteadOfReturningFakeDegradedAnswer() {
        RagOrchestratorService service = mock(RagOrchestratorService.class);
        when(service.chat(eq(null), eq("invalid request"), eq(null), eq(null), eq(null), eq(null), eq(List.of())))
                .thenThrow(new BusinessException(400, "invalid request"));
        LegacyChatRequest request = new LegacyChatRequest();
        request.setQuestion("invalid request");

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> new ChatController(service).chat(request)
        );

        assertEquals(400, exception.getCode());
        verify(service).chat(eq(null), eq("invalid request"), eq(null), eq(null), eq(null), eq(null), eq(List.of()));
        verifyNoMoreInteractions(service);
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
