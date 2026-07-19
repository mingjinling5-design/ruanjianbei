package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.MaintenanceTeamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/maintenance-teams")
@RequireRoles({RoleCodes.ADMINISTRATOR})
@Tag(name = "维修班组管理")
public class MaintenanceTeamController {

    private final MaintenanceTeamService teamService;

    public MaintenanceTeamController(MaintenanceTeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping
    @Operation(summary = "查询维修班组及成员")
    public ApiResponse<List<Map<String, Object>>> list(@RequestParam(defaultValue = "false") boolean includeDisabled) {
        return ApiResponse.success(teamService.listTeams(includeDisabled));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.success(teamService.team(id));
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(teamService.createTeam(body));
    }

    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(teamService.updateTeam(id, body));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        teamService.deleteTeam(id);
        return ApiResponse.success();
    }
}
