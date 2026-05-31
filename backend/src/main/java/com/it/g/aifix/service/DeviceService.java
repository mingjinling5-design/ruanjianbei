package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.CreateDeviceRequest;
import com.it.g.aifix.dto.response.DeviceListItemResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DeviceService {

    private final DeviceMapper deviceMapper;

    public DeviceService(DeviceMapper deviceMapper) {
        this.deviceMapper = deviceMapper;
    }

    public Device create(CreateDeviceRequest request) {
        Device exists = deviceMapper.selectOne(new LambdaQueryWrapper<Device>()
                .eq(Device::getDeviceCode, request.deviceCode())
                .eq(Device::getDeleted, 0));
        if (exists != null) {
            throw new BusinessException("设备编码已存在");
        }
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

    @Transactional
    public Device update(Long id, Map<String, Object> body) {
        Device device = getById(id);
        if (body.containsKey("deviceCode")) device.setDeviceCode(text(body.get("deviceCode"), device.getDeviceCode()));
        if (body.containsKey("deviceName")) device.setDeviceName(text(body.get("deviceName"), device.getDeviceName()));
        if (body.containsKey("deviceModel")) device.setDeviceModel(text(body.get("deviceModel"), device.getDeviceModel()));
        if (body.containsKey("model")) device.setDeviceModel(text(body.get("model"), device.getDeviceModel()));
        if (body.containsKey("category")) device.setCategory(text(body.get("category"), device.getCategory()));
        if (body.containsKey("manufacturer")) device.setManufacturer(text(body.get("manufacturer"), device.getManufacturer()));
        if (body.containsKey("description")) device.setDescription(text(body.get("description"), device.getDescription()));
        if (body.containsKey("status")) device.setStatus(parseStatus(body.get("status")));
        deviceMapper.updateById(device);
        return device;
    }

    public Map<String, Object> health(Long id) {
        Device device = getById(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deviceId", device.getId());
        result.put("deviceName", device.getDeviceName());
        result.put("status", Integer.valueOf(1).equals(device.getStatus()) ? "启用" : "停用");
        result.put("score", null);
        result.put("trend", List.of());
        return result;
    }

    private String text(Object value, String fallback) {
        if (value == null || String.valueOf(value).isBlank()) return fallback;
        return String.valueOf(value).strip();
    }

    private Integer parseStatus(Object value) {
        String status = String.valueOf(value);
        return "1".equals(status) || "启用".equals(status) || "ACTIVE".equalsIgnoreCase(status) ? 1 : 0;
    }
}
