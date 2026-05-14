package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.SubmitSopRecordRequest;
import com.it.g.aifix.entity.SopRecord;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.SopService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sop")
public class SopController {

    private final SopService sopService;

    public SopController(SopService sopService) {
        this.sopService = sopService;
    }

    @GetMapping("/template")
    public ApiResponse<SopTemplate> getTemplate(
            @RequestParam @NotBlank String deviceModel,
            @RequestParam @NotBlank String inspectionLevel
    ) {
        return ApiResponse.success(sopService.getTemplate(deviceModel, inspectionLevel));
    }

    @PostMapping("/record")
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    public ApiResponse<SopRecord> submitRecord(@Valid @RequestBody SubmitSopRecordRequest request) {
        return ApiResponse.success(sopService.submitRecord(request));
    }
}
