package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.CreateDeviceRequest;
import com.it.g.aifix.dto.response.DeviceListItemResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DeviceService {

    private final DeviceMapper deviceMapper;

    public DeviceService(DeviceMapper deviceMapper) {
        this.deviceMapper = deviceMapper;
    }

    public Device create(CreateDeviceRequest request) {
        assertDeviceCodeAvailable(request.deviceCode(), null);
        Device device = new Device();
        device.setDeviceCode(request.deviceCode());
        device.setDeviceName(request.deviceName());
        device.setDeviceModel(request.deviceModel());
        device.setCategory(request.category());
        device.setManufacturer(request.manufacturer());
        device.setDescription(request.description());
        device.setStatus(1);
        device.setDeleted(0);
        deviceMapper.insert(device);
        return device;
    }

    public List<DeviceListItemResponse> list(String keyword) {
        LambdaQueryWrapper<Device> wrapper = new LambdaQueryWrapper<Device>()
                .eq(Device::getDeleted, 0)
                .orderByDesc(Device::getId);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(condition -> condition
                    .like(Device::getDeviceName, keyword)
                    .or()
                    .like(Device::getDeviceModel, keyword)
                    .or()
                    .like(Device::getDeviceCode, keyword));
        }
        return deviceMapper.selectList(wrapper).stream()
                .map(device -> new DeviceListItemResponse(
                        device.getId(),
                        device.getDeviceCode(),
                        device.getDeviceName(),
                        device.getDeviceModel(),
                        device.getCategory() == null || device.getCategory().isBlank() ? "设备" : device.getCategory(),
                        device.getManufacturer(),
                        Integer.valueOf(1).equals(device.getStatus()) ? "A" : "B",
                        device.getStatus()
                ))
                .toList();
    }

    public Device getById(Long id) {
        Device device = deviceMapper.selectById(id);
        if (device == null || Integer.valueOf(1).equals(device.getDeleted())) {
            throw new BusinessException("设备不存在");
        }
        return device;
    }

    public Device update(Long id, Map<String, Object> body) {
        Device device = getById(id);
        if (body == null) {
            return device;
        }
        boolean deviceCodeUpdated = false;
        if (body.containsKey("deviceCode")) {
            device.setDeviceCode(text(body.get("deviceCode"), device.getDeviceCode()));
            deviceCodeUpdated = true;
        }
        if (body.containsKey("code")) {
            device.setDeviceCode(text(body.get("code"), device.getDeviceCode()));
            deviceCodeUpdated = true;
        }
        if (deviceCodeUpdated) {
            assertDeviceCodeAvailable(device.getDeviceCode(), id);
        }
        if (body.containsKey("deviceName")) device.setDeviceName(text(body.get("deviceName"), device.getDeviceName()));
        if (body.containsKey("name")) device.setDeviceName(text(body.get("name"), device.getDeviceName()));
        if (body.containsKey("deviceModel")) device.setDeviceModel(text(body.get("deviceModel"), device.getDeviceModel()));
        if (body.containsKey("model")) device.setDeviceModel(text(body.get("model"), device.getDeviceModel()));
        if (body.containsKey("category")) device.setCategory(text(body.get("category"), device.getCategory()));
        if (body.containsKey("type")) device.setCategory(text(body.get("type"), device.getCategory()));
        if (body.containsKey("manufacturer")) device.setManufacturer(text(body.get("manufacturer"), device.getManufacturer()));
        if (body.containsKey("area")) device.setManufacturer(text(body.get("area"), device.getManufacturer()));
        if (body.containsKey("description")) device.setDescription(text(body.get("description"), device.getDescription()));
        if (body.containsKey("status")) device.setStatus(statusValue(body.get("status"), device.getStatus()));
        device.setUpdatedAt(LocalDateTime.now());
        deviceMapper.updateById(device);
        return device;
    }

    public Map<String, Object> health(Long id) {
        Device device = getById(id);
        int score = Integer.valueOf(1).equals(device.getStatus()) ? 92 : 48;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("deviceId", device.getId());
        payload.put("deviceCode", device.getDeviceCode());
        payload.put("deviceName", device.getDeviceName());
        payload.put("score", score);
        payload.put("status", score >= 80 ? "HEALTHY" : "ATTENTION");
        payload.put("riskLevel", score >= 80 ? "low" : "medium");
        payload.put("indicators", List.of(
                Map.of("name", "runningStatus", "value", Integer.valueOf(1).equals(device.getStatus()) ? "enabled" : "disabled", "score", score),
                Map.of("name", "inspectionAdvice", "value", score >= 80 ? "scheduled inspection" : "review device status", "score", score)
        ));
        return payload;
    }

    public List<Map<String, String>> listEquipmentModels() {
        List<Device> devices = deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                .eq(Device::getDeleted, 0)
                .orderByAsc(Device::getId));
        Set<String> seen = new LinkedHashSet<>();
        return devices.stream()
                .filter(device -> device.getDeviceCode() != null && !device.getDeviceCode().isBlank())
                .filter(device -> seen.add(device.getDeviceCode()))
                .map(device -> Map.of(
                        "label", device.getDeviceName() != null ? device.getDeviceName() : device.getDeviceCode(),
                        "value", device.getDeviceCode(),
                        "type", device.getCategory() != null ? device.getCategory() : "",
                        "level", "A"
                ))
                .toList();
    }

    private String text(Object value, String fallback) {
        if (value == null) return fallback;
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? fallback : text;
    }

    private void assertDeviceCodeAvailable(String deviceCode, Long currentDeviceId) {
        Device exists = deviceMapper.selectOne(new LambdaQueryWrapper<Device>()
                .eq(Device::getDeviceCode, deviceCode)
                .eq(Device::getDeleted, 0)
                .ne(currentDeviceId != null, Device::getId, currentDeviceId));
        if (exists != null) {
            throw new BusinessException("设备编码已存在");
        }
    }

    private Integer statusValue(Object value, Integer fallback) {
        if (value == null) return fallback;
        if (value instanceof Number number) return number.intValue();
        String text = String.valueOf(value).trim();
        if (text.matches("-?\\d+")) return Integer.parseInt(text);
        if ("启用".equals(text) || "运行中".equals(text) || "A".equalsIgnoreCase(text) || "active".equalsIgnoreCase(text)) return 1;
        if ("停用".equals(text) || "B".equalsIgnoreCase(text) || "inactive".equalsIgnoreCase(text)) return 0;
        return fallback;
    }
}
