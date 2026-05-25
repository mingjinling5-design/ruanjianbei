package com.it.g.aifix.agent.tool;

import com.it.g.aifix.common.ApiErrorCode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.response.DeviceListItemResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.service.DeviceService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class DeviceLookupAgentTool implements AgentTool {

    public static final String TOOL_NAME = "device_lookup";
    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 20;

    private final DeviceService deviceService;

    public DeviceLookupAgentTool(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @Override
    public String name() {
        return TOOL_NAME;
    }

    @Override
    public String description() {
        return "按设备ID或关键词查询设备基础信息";
    }

    @Override
    public boolean requiresConfirmation() {
        return false;
    }

    @Override
    public AgentToolResult execute(AgentToolContext context, Map<String, Object> input) {
        try {
            Long deviceId = AgentToolInputs.longValue(input, "deviceId");
            String keyword = AgentToolInputs.string(input, "keyword");
            if (deviceId == null && keyword == null) {
                throw BusinessException.badRequest("deviceId 和 keyword 至少提供一个");
            }
            if (deviceId != null) {
                Device device = deviceService.getById(deviceId);
                return AgentToolResult.success(name(), new DeviceLookupToolOutput(
                        List.of(toDeviceInfo(device)),
                        1,
                        false
                ));
            }
            int limit = AgentToolInputs.intValue(input, "limit", DEFAULT_LIMIT, 1, MAX_LIMIT);
            List<DeviceInfo> devices = deviceService.list(keyword).stream()
                    .limit(limit)
                    .map(this::toDeviceInfo)
                    .toList();
            return AgentToolResult.success(name(), new DeviceLookupToolOutput(
                    devices,
                    devices.size(),
                    devices.size() == limit
            ));
        } catch (BusinessException exception) {
            return AgentToolResult.failure(name(), exception.getCode(), exception.getMessage());
        } catch (Exception exception) {
            return AgentToolResult.failure(name(), ApiErrorCode.INTERNAL_SERVER_ERROR, "设备查询工具执行失败");
        }
    }

    private DeviceInfo toDeviceInfo(Device device) {
        return new DeviceInfo(
                device.getId(),
                device.getDeviceCode(),
                device.getDeviceName(),
                device.getDeviceModel(),
                device.getCategory(),
                device.getManufacturer(),
                device.getDescription(),
                device.getStatus()
        );
    }

    private DeviceInfo toDeviceInfo(DeviceListItemResponse response) {
        return new DeviceInfo(
                response.id(),
                response.deviceCode(),
                response.deviceName(),
                response.model(),
                response.type(),
                response.manufacturer(),
                null,
                response.status()
        );
    }

    public record DeviceLookupToolOutput(
            List<DeviceInfo> devices,
            int returnedCount,
            boolean possiblyTruncated
    ) {
    }

    public record DeviceInfo(
            Long id,
            String deviceCode,
            String deviceName,
            String deviceModel,
            String category,
            String manufacturer,
            String description,
            Integer status
    ) {
    }
}
