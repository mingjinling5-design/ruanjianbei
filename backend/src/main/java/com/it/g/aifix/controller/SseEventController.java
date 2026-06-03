package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.service.AgentOrchestratorService;
import com.it.g.aifix.service.SseEventStoreService;
import com.it.g.aifix.service.SseEventStoreService.StoredSseEvent;
import com.it.g.aifix.service.model.ConversationContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sse-events")
@Tag(name = "SSE event recovery", description = "Query short-lived Redis cached SSE events by runId or conversationId.")
public class SseEventController {

    private final SseEventStoreService sseEventStoreService;
    private final AgentOrchestratorService agentOrchestratorService;
    private final ConversationContextService conversationContextService;

    public SseEventController(
            SseEventStoreService sseEventStoreService,
            AgentOrchestratorService agentOrchestratorService,
            ConversationContextService conversationContextService
    ) {
        this.sseEventStoreService = sseEventStoreService;
        this.agentOrchestratorService = agentOrchestratorService;
        this.conversationContextService = conversationContextService;
    }

    @GetMapping
    @Operation(summary = "Query recent SSE events", description = "Pass either runId or conversationId. Use lastEventId to recover events after disconnect.")
    public ApiResponse<List<StoredSseEvent>> recentEvents(
            @RequestParam(required = false) String runId,
            @RequestParam(required = false) String conversationId,
            @RequestParam(required = false) String lastEventId,
            @RequestParam(required = false) Integer limit
    ) {
        boolean hasRunId = runId != null && !runId.isBlank();
        boolean hasConversationId = conversationId != null && !conversationId.isBlank();
        if (hasRunId == hasConversationId) {
            throw BusinessException.badRequest("Exactly one of runId or conversationId is required");
        }
        if (hasRunId) {
            agentOrchestratorService.getRunDetailForCurrentUser(runId);
            return ApiResponse.success(sseEventStoreService.listByRunId(runId, lastEventId, limit));
        }
        conversationContextService.ensureConversationOwner(conversationId);
        return ApiResponse.success(sseEventStoreService.listByConversationId(conversationId, lastEventId, limit));
    }
}
