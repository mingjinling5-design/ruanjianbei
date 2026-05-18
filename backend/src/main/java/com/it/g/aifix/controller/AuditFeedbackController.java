package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.AuditFeedbackRequest;
import com.it.g.aifix.entity.AiFeedback;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.AiFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequireRoles({RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
@Tag(name = "审核反馈", description = "AI 反馈审核与处理接口")
public class AuditFeedbackController {

    private final AiFeedbackService aiFeedbackService;

    public AuditFeedbackController(AiFeedbackService aiFeedbackService) {
        this.aiFeedbackService = aiFeedbackService;
    }

    @GetMapping("/feedbacks")
    @Operation(summary = "查询待审核反馈", description = "查询当前待审核的 AI 反馈列表。")
    public ApiResponse<List<AiFeedback>> listPending() {
        return ApiResponse.success(aiFeedbackService.listPending());
    }

    @PostMapping("/feedback/{id}")
    @Operation(summary = "审核 AI 反馈", description = "对指定 AI 反馈执行通过或驳回处理。")
    public ApiResponse<AiFeedback> audit(@PathVariable Long id, @Valid @RequestBody AuditFeedbackRequest request) {
        return ApiResponse.success(aiFeedbackService.audit(id, request));
    }
}
