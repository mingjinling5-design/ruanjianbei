package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.CreateDeviceRequest;
import com.it.g.aifix.dto.response.DeviceListItemResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import org.springframework.stereotype.Service;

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
}
