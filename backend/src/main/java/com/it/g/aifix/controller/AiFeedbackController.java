package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.AiFeedbackSubmitRequest;
import com.it.g.aifix.entity.AiFeedback;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.AiFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/feedback")
@Tag(name = "AI 反馈", description = "用户对 AI 回答进行纠错和反馈的接口")
public class AiFeedbackController {

    private final AiFeedbackService aiFeedbackService;

    public AiFeedbackController(AiFeedbackService aiFeedbackService) {
        this.aiFeedbackService = aiFeedbackService;
    }

    @PostMapping
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "提交 AI 反馈", description = "提交用户对 AI 回答的纠错、建议或审核反馈。")
    public ApiResponse<AiFeedback> submit(@Valid @RequestBody AiFeedbackSubmitRequest request) {
        return ApiResponse.success(aiFeedbackService.submit(request));
    }
}
