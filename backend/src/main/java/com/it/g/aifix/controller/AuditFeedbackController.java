package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.AuditFeedbackRequest;
import com.it.g.aifix.entity.AiFeedback;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.AiFeedbackService;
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
public class AuditFeedbackController {

    private final AiFeedbackService aiFeedbackService;

    public AuditFeedbackController(AiFeedbackService aiFeedbackService) {
        this.aiFeedbackService = aiFeedbackService;
    }

    @GetMapping("/feedbacks")
    public ApiResponse<List<AiFeedback>> listPending() {
        return ApiResponse.success(aiFeedbackService.listPending());
    }

    @PostMapping("/feedback/{id}")
    public ApiResponse<AiFeedback> audit(@PathVariable Long id, @Valid @RequestBody AuditFeedbackRequest request) {
        return ApiResponse.success(aiFeedbackService.audit(id, request));
    }
}
