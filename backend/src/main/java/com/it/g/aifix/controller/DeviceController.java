package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.CreateDeviceRequest;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.DeviceService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @PostMapping
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Device> create(@Valid @RequestBody CreateDeviceRequest request) {
        return ApiResponse.success(deviceService.create(request));
    }

    @GetMapping
    public ApiResponse<List<Map<String, String>>> list(@RequestParam(required = false) String keyword) {
        return ApiResponse.success(deviceService.list(keyword).stream()
                .map(device -> Map.of(
                        "id", String.valueOf(device.getId()),
                        "model", device.getDeviceModel(),
                        "type", device.getCategory() == null ? "设备" : device.getCategory(),
                        "level", Integer.valueOf(1).equals(device.getStatus()) ? "A" : "B"
                ))
                .toList());
    }

    @GetMapping("/{id}")
    public ApiResponse<Device> getById(@PathVariable Long id) {
        return ApiResponse.success(deviceService.getById(id));
    }
}
