package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.SystemSetting;
import com.it.g.aifix.mapper.SystemSettingMapper;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Service
public class SystemSettingService {

    private static final Map<String, SettingDefinition> DEFINITIONS = definitions();
    private final SystemSettingMapper settingMapper;

    public SystemSettingService(SystemSettingMapper settingMapper) {
        this.settingMapper = settingMapper;
    }

    public Map<String, Object> getSettings() {
        Map<String, Object> result = new LinkedHashMap<>();
        DEFINITIONS.forEach((key, definition) -> result.put(key, definition.defaultValue()));
        settingMapper.selectList(new LambdaQueryWrapper<SystemSetting>().orderByAsc(SystemSetting::getId))
                .forEach(item -> {
                    SettingDefinition definition = DEFINITIONS.get(item.getSettingKey());
                    if (definition != null) result.put(item.getSettingKey(), parseValue(item.getSettingValue(), definition));
                });
        return result;
    }

    @Transactional
    public Map<String, Object> updateSettings(Map<String, Object> body) {
        validate(body);
        Long operatorId = UserContextHolder.get().userId();
        body.forEach((key, value) -> {
            SettingDefinition definition = DEFINITIONS.get(key);
            if (definition == null) return;
            SystemSetting setting = settingMapper.selectOne(new LambdaQueryWrapper<SystemSetting>()
                    .eq(SystemSetting::getSettingKey, key)
                    .last("LIMIT 1"));
            if (setting == null) {
                setting = new SystemSetting();
                setting.setSettingKey(key);
                setting.setValueType(definition.type());
                setting.setCategory(definition.category());
                setting.setSettingValue(normalizeValue(value, definition));
                setting.setUpdatedBy(operatorId);
                settingMapper.insert(setting);
            } else {
                setting.setSettingValue(normalizeValue(value, definition));
                setting.setUpdatedBy(operatorId);
                settingMapper.updateById(setting);
            }
        });
        return getSettings();
    }

    private void validate(Map<String, Object> body) {
        Set<String> unknown = body.keySet().stream().filter(key -> !DEFINITIONS.containsKey(key) && !"savedAt".equals(key)).collect(java.util.stream.Collectors.toSet());
        if (!unknown.isEmpty()) throw new BusinessException("包含不支持的系统设置项: " + String.join(", ", unknown));
        String name = String.valueOf(body.getOrDefault("systemName", "智能设备检修系统")).strip();
        if (name.isBlank() || name.length() > 40) throw new BusinessException("系统名称需为 1 到 40 个字符");
        int timeout = intValue(body.getOrDefault("sessionTimeout", 60), "会话超时时间格式不正确");
        if (!Set.of(30, 60, 120, 240).contains(timeout)) throw new BusinessException("请选择有效的会话超时时间");
        int pageSize = intValue(body.getOrDefault("pageSize", 20), "列表每页条数格式不正确");
        if (pageSize < 10 || pageSize > 100) throw new BusinessException("列表每页条数需在 10 到 100 之间");
        int retention = intValue(body.getOrDefault("logRetentionDays", 30), "日志保留天数格式不正确");
        if (retention < 7 || retention > 365) throw new BusinessException("日志保留天数需在 7 到 365 之间");
    }

    private Object parseValue(String value, SettingDefinition definition) {
        return switch (definition.type()) {
            case "BOOLEAN" -> Boolean.parseBoolean(value);
            case "NUMBER" -> intValue(value, "系统设置数据格式不正确");
            default -> value == null ? "" : value;
        };
    }

    private String normalizeValue(Object value, SettingDefinition definition) {
        if ("BOOLEAN".equals(definition.type())) {
            boolean normalized = value instanceof Boolean bool ? bool : Boolean.parseBoolean(String.valueOf(value));
            return Boolean.toString(normalized);
        }
        if ("NUMBER".equals(definition.type())) return String.valueOf(intValue(value, "系统设置数据格式不正确"));
        return value == null ? "" : String.valueOf(value).strip();
    }

    private int intValue(Object value, String message) {
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException exception) {
            throw new BusinessException(message);
        }
    }

    private static Map<String, SettingDefinition> definitions() {
        Map<String, SettingDefinition> values = new LinkedHashMap<>();
        values.put("systemName", new SettingDefinition("TEXT", "BASIC", "智能设备检修系统"));
        values.put("supportContact", new SettingDefinition("TEXT", "BASIC", ""));
        values.put("allowRegistration", new SettingDefinition("BOOLEAN", "ACCESS", true));
        values.put("maintenanceMode", new SettingDefinition("BOOLEAN", "ACCESS", false));
        values.put("notifyWorkOrder", new SettingDefinition("BOOLEAN", "NOTIFICATION", true));
        values.put("notifyExperience", new SettingDefinition("BOOLEAN", "NOTIFICATION", true));
        values.put("notifySystemError", new SettingDefinition("BOOLEAN", "NOTIFICATION", true));
        values.put("sessionTimeout", new SettingDefinition("NUMBER", "ACCESS", 60));
        values.put("pageSize", new SettingDefinition("NUMBER", "DISPLAY", 20));
        values.put("enableAIDiagnosis", new SettingDefinition("BOOLEAN", "AI", true));
        values.put("logRetentionDays", new SettingDefinition("NUMBER", "MAINTENANCE", 30));
        values.put("backupSchedule", new SettingDefinition("TEXT", "MAINTENANCE", "daily"));
        return Map.copyOf(values);
    }

    private record SettingDefinition(String type, String category, Object defaultValue) {
    }
}
