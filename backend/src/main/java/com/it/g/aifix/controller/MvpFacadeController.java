package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.service.MvpFacadeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MvpFacadeController {

    private final MvpFacadeService mvpFacadeService;

    public MvpFacadeController(MvpFacadeService mvpFacadeService) {
        this.mvpFacadeService = mvpFacadeService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.success(mvpFacadeService.dashboard());
    }

    @GetMapping("/equipment/models")
    public ApiResponse<List<Map<String, String>>> equipmentModels() {
        return ApiResponse.success(mvpFacadeService.equipmentModels());
    }

    @PostMapping("/search/multimodal")
    public ApiResponse<List<Map<String, Object>>> multimodalSearch(
            @RequestParam(required = false) String text,
            @RequestParam(required = false) String deviceModel,
            @RequestParam(required = false) Integer topK,
            @RequestParam(required = false) MultipartFile image,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        Object bodyText = body == null ? null : body.get("keyword");
        return ApiResponse.success(mvpFacadeService.search(text != null ? text : String.valueOf(bodyText == null ? "" : bodyText)));
    }

    @PostMapping("/chat")
    public ApiResponse<String> chat(@RequestBody Map<String, String> request) {
        return ApiResponse.success(mvpFacadeService.chat(request.get("question")));
    }

    @GetMapping("/workflow/repair-steps")
    public ApiResponse<List<Map<String, String>>> repairSteps() {
        return ApiResponse.success(mvpFacadeService.repairSteps());
    }

    @GetMapping("/knowledge")
    public ApiResponse<List<Map<String, String>>> knowledgeList(@RequestParam(required = false) String keyword) {
        return ApiResponse.success(mvpFacadeService.knowledgeList(keyword));
    }

    @PostMapping("/knowledge")
    public ApiResponse<Map<String, String>> uploadKnowledge() {
        return ApiResponse.success(mvpFacadeService.uploadKnowledge());
    }

    @PostMapping("/cases")
    public ApiResponse<Map<String, String>> uploadCase() {
        return ApiResponse.success(mvpFacadeService.uploadCase());
    }

    @GetMapping("/audit/list")
    public ApiResponse<List<Map<String, String>>> auditList(@RequestParam(required = false) String type) {
        return ApiResponse.success(mvpFacadeService.auditList(type));
    }

    @PostMapping("/audit/{id}/approve")
    public ApiResponse<Map<String, String>> approveAudit(@PathVariable String id) {
        return ApiResponse.success(Map.of("id", id, "status", "已通过"));
    }

    @PostMapping("/audit/{id}/reject")
    public ApiResponse<Map<String, String>> rejectAudit(@PathVariable String id) {
        return ApiResponse.success(Map.of("id", id, "status", "已驳回"));
    }

    @GetMapping("/feedback")
    public ApiResponse<List<Map<String, String>>> feedbackList() {
        return ApiResponse.success(mvpFacadeService.feedbackList());
    }

    @PostMapping("/feedback/{id}")
    public ApiResponse<Map<String, String>> submitFeedback(@PathVariable String id) {
        return ApiResponse.success(Map.of("id", id, "status", "已提交"));
    }

    @GetMapping("/users")
    public ApiResponse<List<Map<String, String>>> users() {
        return ApiResponse.success(mvpFacadeService.users());
    }
}
