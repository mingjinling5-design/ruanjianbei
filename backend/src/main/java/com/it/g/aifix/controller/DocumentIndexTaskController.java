package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.entity.VectorIndexTask;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.DocumentIndexTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge/index-tasks")
@RequireRoles({RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
@Tag(name = "Document Index Tasks", description = "Document parse and vector index task operations")
public class DocumentIndexTaskController {

    private final DocumentIndexTaskService documentIndexTaskService;

    public DocumentIndexTaskController(DocumentIndexTaskService documentIndexTaskService) {
        this.documentIndexTaskService = documentIndexTaskService;
    }

    @GetMapping
    @Operation(summary = "List document index tasks", security = @SecurityRequirement(name = "Authorization"))
    public ApiResponse<List<VectorIndexTask>> list(
            @RequestParam(required = false) Long documentId,
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.success(documentIndexTaskService.list(documentId, status));
    }

    @PostMapping("/{id}/retry")
    @Operation(summary = "Retry a failed document index task", security = @SecurityRequirement(name = "Authorization"))
    public ApiResponse<VectorIndexTask> retry(@PathVariable Long id) {
        return ApiResponse.success(documentIndexTaskService.retryTask(id));
    }

    @PostMapping("/run-pending")
    @Operation(summary = "Run pending document index tasks now", security = @SecurityRequirement(name = "Authorization"))
    public ApiResponse<String> runPending() {
        documentIndexTaskService.dispatchPendingTasks();
        return ApiResponse.success("OK");
    }
}
