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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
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
        ProfileAssessment profile = profileAssessment(device);
        if (latest.isEmpty() && profile.score() != null) {
            return profileHealth(device, profile);
        }
        if (latest.isEmpty()) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("deviceId", device.getId());
            result.put("deviceCode", device.getDeviceCode());
            result.put("deviceName", device.getDeviceName());
            result.put("score", null);
            result.put("status", "NO_DATA");
            result.put("riskLevel", "unknown");
            result.put("dataMode", "NO_MEASUREMENT");
            result.put("measurementCount", 0);
            result.put("profileFactorCount", profile.factors().size());
            result.put("profileFactors", profile.factors());
            result.put("scoreComponents", scoreComponents(null, profile.score()));
            result.put("indicators", List.of());
            result.put("alerts", List.of());
            result.put("recommendation", "暂无有效测量数据，不能判定设备健康风险，请录入温度、振动、电流或压力等现场测量值。");
            result.put("updatedAt", device.getUpdatedAt());
            return result;
        }

        int measurementScore = 100;
        for (Map<String, Object> item : latest) {
            String quality = text(item.get("quality"), "GOOD");
            if ("ALERT".equals(quality)) measurementScore -= 22;
            else if ("WARNING".equals(quality)) measurementScore -= 12;
        }
        measurementScore = Math.max(0, measurementScore);
        int score = profile.score() == null
                ? measurementScore
                : combineScores(measurementScore, profile.score());
        String status = score >= 85 ? "HEALTHY" : score >= 60 ? "ATTENTION" : "RISK";
        String riskLevel = score >= 85 ? "low" : score >= 60 ? "medium" : "high";
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deviceId", device.getId());
        result.put("deviceCode", device.getDeviceCode());
        result.put("deviceName", device.getDeviceName());
        result.put("score", score);
        result.put("status", status);
        result.put("riskLevel", riskLevel);
        result.put("dataMode", profile.score() == null ? "MEASUREMENT" : "MEASUREMENT_AND_PROFILE");
        result.put("measurementCount", latest.size());
        result.put("assessedMeasurementCount", latest.size());
        result.put("profileFactorCount", profile.factors().size());
        result.put("profileFactors", profile.factors());
        result.put("scoreComponents", scoreComponents(measurementScore, profile.score()));
        result.put("healthBasis", healthBasis(profile.score() != null));
        result.put("indicators", latest);
        result.put("alerts", latest.stream().filter(item -> !"GOOD".equals(text(item.get("quality"), "GOOD"))).toList());
        result.put("recommendation", recommendation(status, latest));
        result.put("updatedAt", latest.get(0).get("measuredAt"));
        return result;
    }

    private Map<String, Object> profileHealth(Device device, ProfileAssessment profile) {
        int score = profile.score();
        String status = score >= 85 ? "HEALTHY" : score >= 60 ? "ATTENTION" : "RISK";
        String riskLevel = score >= 85 ? "low" : score >= 60 ? "medium" : "high";
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deviceId", device.getId());
        result.put("deviceCode", device.getDeviceCode());
        result.put("deviceName", device.getDeviceName());
        result.put("score", score);
        result.put("status", status);
        result.put("riskLevel", riskLevel);
        result.put("dataMode", "PROFILE");
        result.put("measurementCount", 0);
        result.put("assessedMeasurementCount", 0);
        result.put("profileFactorCount", profile.factors().size());
        result.put("profileFactors", profile.factors());
        result.put("scoreComponents", scoreComponents(null, score));
        result.put("healthBasis", "依据运行状态、最近检修、下次保养等真实台账数据计算；补充说明文本不参与评分");
        result.put("indicators", List.of());
        result.put("alerts", List.of());
        result.put("recommendation", profileRecommendation(status, profile));
        result.put("updatedAt", device.getUpdatedAt());
        return result;
    }

    private ProfileAssessment profileAssessment(Device device) {
        List<Map<String, Object>> factors = new ArrayList<>();
        Integer statusScore = runningStatusScore(device.getRunningStatus());
        if (statusScore != null) {
            factors.add(factor("RUNNING_STATUS", "运行状态", text(device.getRunningStatus(), ""), statusScore));
        }
        Integer inspectionScore = inspectionScore(device.getLastInspectionAt());
        if (inspectionScore != null) {
            factors.add(factor("LAST_INSPECTION", "最近检修", device.getLastInspectionAt(), inspectionScore));
        }
        Integer maintenanceScore = maintenanceScore(device.getNextMaintenanceAt());
        if (maintenanceScore != null) {
            factors.add(factor("NEXT_MAINTENANCE", "下次保养", device.getNextMaintenanceAt(), maintenanceScore));
        }
        boolean adverseStatus = statusScore != null && statusScore < 60;
        Integer score = factors.size() >= 2 || adverseStatus
                ? (int) Math.round(factors.stream()
                .mapToInt(item -> ((Number) item.get("score")).intValue())
                .average()
                .orElse(0))
                : null;
        return new ProfileAssessment(score, factors);
    }

    private Map<String, Object> factor(String code, String name, Object value, int score) {
        Map<String, Object> factor = new LinkedHashMap<>();
        factor.put("code", code);
        factor.put("name", name);
        factor.put("value", value);
        factor.put("score", score);
        return factor;
    }

    private Integer runningStatusScore(String value) {
        String status = text(value, "").toUpperCase(Locale.ROOT);
        if (status.isBlank()) return null;
        if (status.contains("异常") || status.contains("ABNORMAL") || status.contains("FAULT") || status.contains("ERROR")) return 35;
        if (status.contains("停用") || status.contains("DISABLED") || status.contains("STOPPED")) return 45;
        if (status.contains("检修") || status.contains("维修") || status.contains("MAINTENANCE") || status.contains("REPAIR")) return 65;
        if (status.contains("运行") || status.contains("启用") || status.contains("RUNNING") || status.contains("ENABLED") || status.contains("NORMAL")) return 100;
        return null;
    }

    private Integer inspectionScore(LocalDate inspectionDate) {
        if (inspectionDate == null) return null;
        long days = Math.max(0, ChronoUnit.DAYS.between(inspectionDate, LocalDate.now()));
        if (days <= 30) return 100;
        if (days <= 90) return 85;
        if (days <= 180) return 65;
        return 40;
    }

    private Integer maintenanceScore(LocalDate maintenanceDate) {
        if (maintenanceDate == null) return null;
        long days = ChronoUnit.DAYS.between(LocalDate.now(), maintenanceDate);
        if (days < 0) return 25;
        if (days <= 7) return 60;
        if (days <= 30) return 85;
        return 100;
    }

    private int combineScores(int measurementScore, int profileScore) {
        return (int) Math.round(measurementScore * 0.7D + profileScore * 0.3D);
    }

    private Map<String, Object> scoreComponents(Integer measurementScore, Integer profileScore) {
        Map<String, Object> components = new LinkedHashMap<>();
        components.put("measurementScore", measurementScore);
        components.put("profileScore", profileScore);
        components.put("measurementWeight", measurementScore != null && profileScore != null ? 0.7D : measurementScore != null ? 1.0D : 0.0D);
        components.put("profileWeight", profileScore != null && measurementScore != null ? 0.3D : profileScore != null ? 1.0D : 0.0D);
        return components;
    }

    private String healthBasis(boolean includesProfile) {
        return includesProfile
                ? "最新检测指标占70%，运行状态、最近检修、下次保养台账数据占30%"
                : "依据最新真实检测指标计算";
    }

    private String profileRecommendation(String status, ProfileAssessment profile) {
        if ("RISK".equals(status)) return "台账信息显示设备存在异常或保养逾期，建议立即复核设备并创建检修工单。";
        if (profile.factors().size() < 3) return "健康分已依据已登记的台账字段计算，建议补齐最近检修或下次保养日期以提高判断完整性。";
        if ("ATTENTION".equals(status)) return "台账信息显示设备接近检修或保养风险，建议缩短巡检周期并关注最新检测指标。";
        return "设备运行状态、检修和保养台账处于正常范围，建议继续按计划维护。";
    }

    public Map<String, Object> overview() {
        List<Device> devices = deviceMapper.selectList(null).stream()
                .filter(device -> !Integer.valueOf(1).equals(device.getDeleted()))
                .toList();
        List<Map<String, Object>> rows = devices.stream().map(device -> health(device.getId())).toList();
        long healthy = rows.stream().filter(row -> "HEALTHY".equals(row.get("status"))).count();
        long attention = rows.stream().filter(row -> "ATTENTION".equals(row.get("status"))).count();
        long risk = rows.stream().filter(row -> "RISK".equals(row.get("status"))).count();
        long noData = rows.stream().filter(row -> "NO_DATA".equals(row.get("status"))).count();
        List<Integer> scores = rows.stream()
                .map(row -> row.get("score"))
                .filter(Number.class::isInstance)
                .map(value -> ((Number) value).intValue())
                .toList();
        Object averageScore = scores.isEmpty()
                ? null
                : Math.round(scores.stream().mapToInt(Integer::intValue).average().orElse(0));
        long coverageRate = rows.isEmpty() ? 0 : Math.round(scores.size() * 100.0 / rows.size());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", rows.size());
        result.put("healthy", healthy);
        result.put("attention", attention);
        result.put("risk", risk);
        result.put("noData", noData);
        result.put("coverageRate", coverageRate);
        result.put("averageScore", averageScore);
        result.put("devices", rows);
        return result;
    }

    private record ProfileAssessment(Integer score, List<Map<String, Object>> factors) {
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
