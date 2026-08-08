package com.it.g.aifix.service;

import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeviceConditionServiceTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final DeviceMapper deviceMapper = mock(DeviceMapper.class);
    private final DeviceConditionService service = new DeviceConditionService(jdbcTemplate, deviceMapper);

    @AfterEach
    void cleanup() {
        UserContextHolder.clear();
    }

    @Test
    void healthUsesLatestMeasurementsInsteadOfFixedStatusScore() {
        Device device = device();
        when(deviceMapper.selectById(1L)).thenReturn(device);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(
                Map.of("metricCode", "temperature", "metricName", "轴承温度", "value", new BigDecimal("92"),
                        "quality", "ALERT", "measuredAt", LocalDateTime.now())
        ));

        Map<String, Object> result = service.health(1L);

        assertThat(result.get("dataMode")).isEqualTo("MEASUREMENT");
        assertThat(result.get("score")).isEqualTo(78);
        assertThat(result.get("status")).isEqualTo("ATTENTION");
    }

    @Test
    void healthUsesDeviceLedgerFieldsWhenMeasurementsAreMissing() {
        Device device = device();
        device.setRunningStatus("检修中");
        device.setLastInspectionAt(LocalDate.now().minusDays(10));
        device.setNextMaintenanceAt(LocalDate.now().plusDays(5));
        when(deviceMapper.selectById(1L)).thenReturn(device);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        Map<String, Object> result = service.health(1L);

        assertThat(result.get("dataMode")).isEqualTo("PROFILE");
        assertThat(result.get("score")).isEqualTo(75);
        assertThat(result.get("status")).isEqualTo("ATTENTION");
        assertThat(result.get("profileFactorCount")).isEqualTo(3);
    }

    @Test
    void healthCombinesMeasurementsWithDeviceLedgerFields() {
        Device device = device();
        device.setRunningStatus("异常");
        device.setLastInspectionAt(LocalDate.now().minusDays(10));
        device.setNextMaintenanceAt(LocalDate.now().plusDays(20));
        when(deviceMapper.selectById(1L)).thenReturn(device);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(
                Map.of("metricCode", "temperature", "metricName", "温度", "value", new BigDecimal("92"),
                        "quality", "ALERT", "measuredAt", LocalDateTime.now())
        ));

        Map<String, Object> result = service.health(1L);

        assertThat(result.get("dataMode")).isEqualTo("MEASUREMENT_AND_PROFILE");
        assertThat(result.get("score")).isEqualTo(77);
        assertThat(((Map<?, ?>) result.get("scoreComponents")).get("measurementWeight")).isEqualTo(0.7D);
        assertThat(((Map<?, ?>) result.get("scoreComponents")).get("profileWeight")).isEqualTo(0.3D);
    }

    @Test
    void healthDoesNotInventScoreWhenThereAreNoMeasurements() {
        Device device = device();
        when(deviceMapper.selectById(1L)).thenReturn(device);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        Map<String, Object> result = service.health(1L);

        assertThat(result.get("dataMode")).isEqualTo("NO_MEASUREMENT");
        assertThat(result.get("score")).isNull();
        assertThat(result.get("status")).isEqualTo("NO_DATA");
        assertThat(result.get("riskLevel")).isEqualTo("unknown");
    }

    @Test
    void overviewDoesNotTreatMissingMeasurementsAsHealthyOrRisky() {
        when(deviceMapper.selectList(isNull())).thenReturn(List.of(device()));
        when(deviceMapper.selectById(1L)).thenReturn(device());
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        Map<String, Object> result = service.overview();

        assertThat(result.get("total")).isEqualTo(1);
        assertThat(result.get("healthy")).isEqualTo(0L);
        assertThat(result.get("risk")).isEqualTo(0L);
        assertThat(result.get("noData")).isEqualTo(1L);
        assertThat(result.get("coverageRate")).isEqualTo(0L);
        assertThat(result.get("averageScore")).isNull();
    }

    @Test
    void addingMeasurementPersistsThresholdAndAlertQuality() {
        when(deviceMapper.selectById(1L)).thenReturn(device());
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        UserContextHolder.set(new AuthPrincipal(9L, "worker", List.of("USER")));

        Map<String, Object> result = service.addMeasurement(1L, Map.of(
                "metricCode", "temperature", "metricName", "轴承温度", "value", 92, "warningMax", 80, "unit", "℃"
        ));

        assertThat(result.get("quality")).isEqualTo("ALERT");
        assertThat(result.get("alert")).isEqualTo(true);
        verify(jdbcTemplate).update(anyString(), any(Object[].class));
    }

    @Test
    void measurementInheritsLatestConfiguredThresholds() {
        when(deviceMapper.selectById(1L)).thenReturn(device());
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(
                Map.of("warningMin", new BigDecimal("0"), "warningMax", new BigDecimal("80"))
        ));
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        UserContextHolder.set(new AuthPrincipal(9L, "worker", List.of("USER")));

        Map<String, Object> result = service.addMeasurement(1L, Map.of(
                "metricCode", "temperature", "metricName", "轴承温度", "value", 75, "unit", "℃"
        ));

        assertThat(result.get("thresholdInherited")).isEqualTo(true);
        assertThat(result.get("warningMax")).isEqualTo(new BigDecimal("80"));
        assertThat(result.get("quality")).isEqualTo("WARNING");
    }

    private Device device() {
        Device device = new Device();
        device.setId(1L);
        device.setDeviceCode("DEV-001");
        device.setDeviceName("测试设备");
        device.setStatus(1);
        device.setDeleted(0);
        return device;
    }
}
