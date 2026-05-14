package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.AiFeedbackSubmitRequest;
import com.it.g.aifix.entity.AiFeedback;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.AiFeedbackService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/feedback")
public class AiFeedbackController {

    private final AiFeedbackService aiFeedbackService;

    public AiFeedbackController(AiFeedbackService aiFeedbackService) {
        this.aiFeedbackService = aiFeedbackService;
    }

    @PostMapping
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    public ApiResponse<AiFeedback> submit(@Valid @RequestBody AiFeedbackSubmitRequest request) {
        return ApiResponse.success(aiFeedbackService.submit(request));
    }
}
