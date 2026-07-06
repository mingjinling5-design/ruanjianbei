package com.it.g.aifix.service;

import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeviceServiceTest {

    @Test
    void updateRejectsDuplicateDeviceCode() {
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        DeviceService service = new DeviceService(deviceMapper);
        when(deviceMapper.selectById(10L)).thenReturn(device(10L, "DEV-10"));
        when(deviceMapper.selectOne(any())).thenReturn(device(11L, "DEV-11"));

        assertThatThrownBy(() -> service.update(10L, Map.of("deviceCode", "DEV-11")))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getMessage()).isEqualTo("设备编码已存在"));

        verify(deviceMapper, never()).updateById(any(Device.class));
    }

    @Test
    void updateAllowsCurrentDeviceCode() {
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        DeviceService service = new DeviceService(deviceMapper);
        Device current = device(10L, "DEV-10");
        when(deviceMapper.selectById(10L)).thenReturn(current);
        when(deviceMapper.selectOne(any())).thenReturn(null);

        Device updated = service.update(10L, Map.of("deviceCode", "DEV-10"));

        assertThat(updated.getDeviceCode()).isEqualTo("DEV-10");
        verify(deviceMapper).updateById(current);
    }

    private Device device(Long id, String deviceCode) {
        Device device = new Device();
        device.setId(id);
        device.setDeviceCode(deviceCode);
        device.setDeleted(0);
        return device;
    }
}
