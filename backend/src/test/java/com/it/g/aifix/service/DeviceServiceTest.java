package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.CreateDeviceRequest;
import com.it.g.aifix.dto.response.DeviceListItemResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeviceServiceTest {

    private DeviceMapper deviceMapper;
    private DeviceService service;

    @BeforeEach
    void setUp() {
        deviceMapper = mock(DeviceMapper.class);
        service = new DeviceService(deviceMapper);
    }

    // --- create ---

    @Test
    void should_create_device_and_return_entity() {
        when(deviceMapper.selectOne(any())).thenReturn(null);
        when(deviceMapper.insert(any(Device.class))).thenAnswer(invocation -> {
            Device device = invocation.getArgument(0, Device.class);
            device.setId(1L);
            return 1;
        });

        CreateDeviceRequest request = new CreateDeviceRequest(
                "DX-2025", "电机控制柜", "DX-2025", "电气", "东线一号", "主控柜"
        );
        Device device = service.create(request);

        assertThat(device.getId()).isEqualTo(1L);
        assertThat(device.getDeviceCode()).isEqualTo("DX-2025");
        assertThat(device.getStatus()).isEqualTo(1);
        assertThat(device.getDeleted()).isZero();

        ArgumentCaptor<Device> captor = ArgumentCaptor.forClass(Device.class);
        verify(deviceMapper).insert(captor.capture());
        assertThat(captor.getValue().getDeviceName()).isEqualTo("电机控制柜");
    }

    @Test
    void should_throw_when_device_code_already_exists() {
        Device existing = new Device();
        existing.setId(1L);
        existing.setDeviceCode("DX-2025");
        when(deviceMapper.selectOne(any())).thenReturn(existing);

        CreateDeviceRequest request = new CreateDeviceRequest(
                "DX-2025", "电机控制柜", "DX-2025", null, null, null
        );

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("设备编码已存在");
    }

    // --- list ---

    @Test
    void should_return_mapped_list_items() {
        Device device = new Device();
        device.setId(1L);
        device.setDeviceCode("DX-2025");
        device.setDeviceName("电机控制柜");
        device.setDeviceModel("DX-2025");
        device.setCategory("电气");
        device.setManufacturer("东线一号");
        device.setStatus(1);
        when(deviceMapper.selectList(any())).thenReturn(List.of(device));

        List<DeviceListItemResponse> list = service.list(null);

        assertThat(list).hasSize(1);
        assertThat(list.get(0).id()).isEqualTo(1L);
        assertThat(list.get(0).deviceCode()).isEqualTo("DX-2025");
        assertThat(list.get(0).level()).isEqualTo("A");
        assertThat(list.get(0).type()).isEqualTo("电气");
    }

    @Test
    void should_use_default_category_when_blank() {
        Device device = new Device();
        device.setId(1L);
        device.setDeviceCode("X-1");
        device.setDeviceName("X设备");
        device.setCategory("");
        device.setStatus(0);
        when(deviceMapper.selectList(any())).thenReturn(List.of(device));

        List<DeviceListItemResponse> list = service.list(null);

        assertThat(list.get(0).type()).isEqualTo("设备");
        assertThat(list.get(0).level()).isEqualTo("B");
    }

    @Test
    void should_return_empty_list_when_no_devices() {
        when(deviceMapper.selectList(any())).thenReturn(List.of());

        List<DeviceListItemResponse> list = service.list("anything");

        assertThat(list).isEmpty();
    }

    // --- listEquipmentModels ---

    @Test
    void should_return_deduplicated_models_by_device_code() {
        Device d1 = new Device();
        d1.setId(1L);
        d1.setDeviceCode("DX-2025");
        d1.setDeviceName("电机控制柜");
        d1.setCategory("电气");

        Device d2 = new Device();
        d2.setId(2L);
        d2.setDeviceCode("DX-2025");
        d2.setDeviceName("电机控制柜（备）");
        d2.setCategory("电气");

        Device d3 = new Device();
        d3.setId(3L);
        d3.setDeviceCode("VF-800");
        d3.setDeviceName("变频器");
        d3.setCategory("电力");
        when(deviceMapper.selectList(any())).thenReturn(List.of(d1, d2, d3));

        List<Map<String, String>> models = service.listEquipmentModels();

        assertThat(models).hasSize(2);
        assertThat(models.get(0)).containsEntry("value", "DX-2025");
        assertThat(models.get(1)).containsEntry("value", "VF-800");
    }

    @Test
    void should_skip_blank_device_codes() {
        Device d1 = new Device();
        d1.setId(1L);
        d1.setDeviceCode("");
        d1.setDeviceName("无编码设备");

        Device d2 = new Device();
        d2.setId(2L);
        d2.setDeviceCode("OK-1");
        d2.setDeviceName("正常设备");
        when(deviceMapper.selectList(any())).thenReturn(List.of(d1, d2));

        List<Map<String, String>> models = service.listEquipmentModels();

        assertThat(models).hasSize(1);
        assertThat(models.get(0)).containsEntry("value", "OK-1");
    }

    // --- getById ---

    @Test
    void should_return_device_when_found() {
        Device device = new Device();
        device.setId(1L);
        device.setDeviceCode("DX-2025");
        device.setDeleted(0);
        when(deviceMapper.selectById(1L)).thenReturn(device);

        Device result = service.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void should_throw_when_device_not_found() {
        when(deviceMapper.selectById(999L)).thenReturn(null);

        assertThatThrownBy(() -> service.getById(999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("设备不存在");
    }

    @Test
    void should_throw_when_device_deleted() {
        Device deleted = new Device();
        deleted.setId(1L);
        deleted.setDeleted(1);
        when(deviceMapper.selectById(1L)).thenReturn(deleted);

        assertThatThrownBy(() -> service.getById(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("设备不存在");
    }
}
