package com.it.g.aifix.service;

import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class DeviceConditionService {

    private final JdbcTemplate jdbcTemplate;
    private final DeviceMapper deviceMapper;

    public DeviceConditionService(JdbcTemplate jdbcTemplate, DeviceMapper deviceMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.deviceMapper = deviceMapper;
    }

    @Transactional
    public Map<String, Object> addMeasurement(Long deviceId, Map<String, Object> body) {
        Device device = requireDevice(deviceId);
        String metricCode = required(body, "metricCode", "指标编码不能为空").toLowerCase(Locale.ROOT);
        String metricName = text(body.get("metricName"), metricCode);
        BigDecimal value = decimal(body.get("value"), "检测值必须是数字");
        BigDecimal warningMin = nullableDecimal(body.get("warningMin"), "最小阈值必须是数字");
        BigDecimal warningMax = nullableDecimal(body.get("warningMax"), "最大阈值必须是数字");
        boolean thresholdInherited = false;
        if (warningMin == null && warningMax == null) {
            List<Map<String, Object>> previous = jdbcTemplate.queryForList("""
                    SELECT warning_min AS warningMin, warning_max AS warningMax
                    FROM device_measurements WHERE device_id=? AND metric_code=? AND deleted=0
                    AND (warning_min IS NOT NULL OR warning_max IS NOT NULL)
                    ORDER BY measured_at DESC, id DESC LIMIT 1
                    """, deviceId, metricCode);
            if (!previous.isEmpty()) {
                warningMin = nullableDecimal(previous.get(0).get("warningMin"), "历史最小阈值格式错误");
                warningMax = nullableDecimal(previous.get(0).get("warningMax"), "历史最大阈值格式错误");
                thresholdInherited = true;
            }
        }
        if (warningMin != null && warningMax != null && warningMin.compareTo(warningMax) >= 0) {
            throw BusinessException.badRequest("最小阈值必须小于最大阈值");
        }
        LocalDateTime measuredAt = dateTime(body.get("measuredAt"), LocalDateTime.now());
        String quality = quality(value, warningMin, warningMax);
        String source = text(body.get("source"), "MANUAL").toUpperCase(Locale.ROOT);
        if (!List.of("MANUAL", "SOP", "SENSOR", "IMPORT", "LOCAL_INFERENCE").contains(source)) {
            throw BusinessException.badRequest("检测来源必须为 MANUAL/SOP/SENSOR/IMPORT/LOCAL_INFERENCE");
        }
        Long userId = UserContextHolder.get().userId();
        jdbcTemplate.update("""
                INSERT INTO device_measurements
                (device_id, metric_code, metric_name, metric_value, unit, warning_min, warning_max,
                 measured_at, source, quality, note, created_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, deviceId, metricCode, metricName, value, text(body.get("unit"), ""), warningMin, warningMax,
                Timestamp.valueOf(measuredAt), source, quality,
                text(body.get("note"), ""), userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deviceId", deviceId);
        result.put("deviceCode", device.getDeviceCode());
        result.put("metricCode", metricCode);
        result.put("metricName", metricName);
        result.put("value", value);
        result.put("unit", text(body.get("unit"), ""));
        result.put("quality", quality);
        result.put("warningMin", warningMin);
        result.put("warningMax", warningMax);
        result.put("source", source);
        result.put("thresholdInherited", thresholdInherited);
        result.put("measuredAt", measuredAt);
        result.put("alert", !"GOOD".equals(quality));
        return result;
    }

    public List<Map<String, Object>> measurements(Long deviceId, String metricCode, Integer limit) {
        requireDevice(deviceId);
        int safeLimit = limit == null ? 100 : Math.max(1, Math.min(limit, 500));
        List<Object> params = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                SELECT id, device_id AS deviceId, metric_code AS metricCode, metric_name AS metricName,
                       metric_value AS value, unit, warning_min AS warningMin, warning_max AS warningMax,
                       measured_at AS measuredAt, source, quality, note
                FROM device_measurements
                WHERE deleted = 0 AND device_id = ?
                """);
        params.add(deviceId);
        if (metricCode != null && !metricCode.isBlank()) {
            sql.append(" AND metric_code = ?");
            params.add(metricCode.strip().toLowerCase(Locale.ROOT));
        }
        sql.append(" ORDER BY measured_at DESC LIMIT ").append(safeLimit);
        return jdbcTemplate.queryForList(sql.toString(), params.toArray());
    }

    public Map<String, Object> health(Long deviceId) {
        Device device = requireDevice(deviceId);
        List<Map<String, Object>> latest = jdbcTemplate.queryForList("""
                SELECT m.id, m.metric_code AS metricCode, m.metric_name AS metricName, m.metric_value AS value,
                       m.unit, m.warning_min AS warningMin, m.warning_max AS warningMax,
                       m.measured_at AS measuredAt, m.source, m.quality
                FROM device_measurements m
                INNER JOIN (
                    SELECT metric_code, MAX(id) AS max_id
                    FROM device_measurements
                    WHERE deleted = 0 AND device_id = ?
                    GROUP BY metric_code
                ) latest ON latest.max_id = m.id
                WHERE m.deleted = 0 AND m.device_id = ?
                ORDER BY m.metric_code
                """, deviceId, deviceId);
        int score;
        if (latest.isEmpty()) {
            score = Integer.valueOf(1).equals(device.getStatus()) ? 78 : 45;
        } else {
            score = 100;
            for (Map<String, Object> item : latest) {
                String quality = text(item.get("quality"), "GOOD");
                if ("ALERT".equals(quality)) score -= 22;
                else if ("WARNING".equals(quality)) score -= 12;
            }
            score = Math.max(0, score);
        }
        String status = score >= 85 ? "HEALTHY" : score >= 60 ? "ATTENTION" : "RISK";
        String riskLevel = score >= 85 ? "low" : score >= 60 ? "medium" : "high";
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deviceId", device.getId());
        result.put("deviceCode", device.getDeviceCode());
        result.put("deviceName", device.getDeviceName());
        result.put("score", score);
        result.put("status", status);
        result.put("riskLevel", riskLevel);
        result.put("dataMode", latest.isEmpty() ? "STATUS_FALLBACK" : "MEASUREMENT");
        result.put("indicators", latest);
        result.put("alerts", latest.stream().filter(item -> !"GOOD".equals(text(item.get("quality"), "GOOD"))).toList());
        result.put("recommendation", recommendation(status, latest));
        result.put("updatedAt", latest.isEmpty() ? device.getUpdatedAt() : latest.get(0).get("measuredAt"));
        return result;
    }

    public Map<String, Object> overview() {
        List<Device> devices = deviceMapper.selectList(null).stream()
                .filter(device -> !Integer.valueOf(1).equals(device.getDeleted()))
                .toList();
        List<Map<String, Object>> rows = devices.stream().map(device -> health(device.getId())).toList();
        long healthy = rows.stream().filter(row -> "HEALTHY".equals(row.get("status"))).count();
        long attention = rows.stream().filter(row -> "ATTENTION".equals(row.get("status"))).count();
        long risk = rows.stream().filter(row -> "RISK".equals(row.get("status"))).count();
        double average = rows.stream().mapToInt(row -> ((Number) row.get("score")).intValue()).average().orElse(0);
        return Map.of(
                "total", rows.size(),
                "healthy", healthy,
                "attention", attention,
                "risk", risk,
                "averageScore", Math.round(average),
                "devices", rows
        );
    }

    private Device requireDevice(Long deviceId) {
        Device device = deviceMapper.selectById(deviceId);
        if (device == null || Integer.valueOf(1).equals(device.getDeleted())) {
            throw new BusinessException(404, "设备不存在");
        }
        return device;
    }

    private String recommendation(String status, List<Map<String, Object>> latest) {
        if (latest.isEmpty()) return "暂无检测数据，请录入温度、振动、电流或压力等现场测量值。";
        if ("RISK".equals(status)) return "存在超限指标，建议立即复测并根据设备状态创建检修工单。";
        if ("ATTENTION".equals(status)) return "部分指标接近或超过阈值，建议缩短巡检周期并观察趋势。";
        return "最新检测指标处于设定范围内，按计划继续巡检。";
    }

    private String quality(BigDecimal value, BigDecimal min, BigDecimal max) {
        if ((min != null && value.compareTo(min) < 0) || (max != null && value.compareTo(max) > 0)) return "ALERT";
        BigDecimal warningBand;
        if (min != null && max != null) warningBand = max.subtract(min).abs().multiply(new BigDecimal("0.10"));
        else if (max != null) warningBand = max.abs().multiply(new BigDecimal("0.10"));
        else if (min != null) warningBand = min.abs().multiply(new BigDecimal("0.10"));
        else warningBand = BigDecimal.ZERO;
        if (warningBand.compareTo(BigDecimal.ZERO) > 0) {
            if (min != null && value.subtract(min).compareTo(warningBand) <= 0) return "WARNING";
            if (max != null && max.subtract(value).compareTo(warningBand) <= 0) return "WARNING";
        }
        return "GOOD";
    }

    private String required(Map<String, Object> body, String key, String message) {
        String value = text(body == null ? null : body.get(key), "");
        if (value.isBlank()) throw BusinessException.badRequest(message);
        return value;
    }

    private BigDecimal decimal(Object value, String message) {
        BigDecimal result = nullableDecimal(value, message);
        if (result == null) throw BusinessException.badRequest(message);
        return result;
    }

    private BigDecimal nullableDecimal(Object value, String message) {
        if (value == null || String.valueOf(value).isBlank()) return null;
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException exception) {
            throw BusinessException.badRequest(message);
        }
    }

    private LocalDateTime dateTime(Object value, LocalDateTime fallback) {
        if (value == null || String.valueOf(value).isBlank()) return fallback;
        try {
            return LocalDateTime.parse(String.valueOf(value).strip().replace(' ', 'T'));
        } catch (DateTimeParseException exception) {
            throw BusinessException.badRequest("时间格式应为 yyyy-MM-ddTHH:mm:ss");
        }
    }

    private String text(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value).strip();
    }
}
