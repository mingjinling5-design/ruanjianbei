package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.UserPreference;
import com.it.g.aifix.mapper.UserPreferenceMapper;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class UserPreferenceService {

    private final UserPreferenceMapper preferenceMapper;

    public UserPreferenceService(UserPreferenceMapper preferenceMapper) {
        this.preferenceMapper = preferenceMapper;
    }

    public Map<String, Object> getCurrentPreferences() {
        return toMap(findCurrent());
    }

    @Transactional
    public Map<String, Object> updateCurrentPreferences(Map<String, Object> body) {
        UserPreference preference = findCurrent();
        if (preference == null) {
            preference = defaults(UserContextHolder.get().userId());
        }
        preference.setAnnouncementEnabled(booleanValue(body, "announcementEnabled", preference.getAnnouncementEnabled()));
        preference.setWorkOrderEnabled(booleanValue(body, "workOrderEnabled", preference.getWorkOrderEnabled()));
        preference.setMaintenanceEnabled(booleanValue(body, "maintenanceEnabled", preference.getMaintenanceEnabled()));
        preference.setEmailEnabled(booleanValue(body, "emailEnabled", preference.getEmailEnabled()));
        preference.setQuietHoursEnabled(booleanValue(body, "quietHoursEnabled", preference.getQuietHoursEnabled()));
        preference.setQuietStart(timeValue(body, "quietStart", preference.getQuietStart()));
        preference.setQuietEnd(timeValue(body, "quietEnd", preference.getQuietEnd()));
        if (preference.getId() == null) preferenceMapper.insert(preference);
        else preferenceMapper.updateById(preference);
        return toMap(preference);
    }

    private UserPreference findCurrent() {
        Long userId = UserContextHolder.get().userId();
        UserPreference preference = preferenceMapper.selectOne(new LambdaQueryWrapper<UserPreference>()
                .eq(UserPreference::getUserId, userId)
                .last("LIMIT 1"));
        return preference == null ? defaults(userId) : preference;
    }

    private UserPreference defaults(Long userId) {
        UserPreference preference = new UserPreference();
        preference.setUserId(userId);
        preference.setAnnouncementEnabled(true);
        preference.setWorkOrderEnabled(true);
        preference.setMaintenanceEnabled(true);
        preference.setEmailEnabled(false);
        preference.setQuietHoursEnabled(false);
        preference.setQuietStart("22:00");
        preference.setQuietEnd("07:00");
        return preference;
    }

    private Map<String, Object> toMap(UserPreference preference) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("announcementEnabled", preference.getAnnouncementEnabled());
        result.put("workOrderEnabled", preference.getWorkOrderEnabled());
        result.put("maintenanceEnabled", preference.getMaintenanceEnabled());
        result.put("emailEnabled", preference.getEmailEnabled());
        result.put("quietHoursEnabled", preference.getQuietHoursEnabled());
        result.put("quietStart", preference.getQuietStart());
        result.put("quietEnd", preference.getQuietEnd());
        result.put("updatedAt", preference.getUpdatedAt());
        return result;
    }

    private Boolean booleanValue(Map<String, Object> body, String key, Boolean fallback) {
        if (!body.containsKey(key)) return fallback;
        Object value = body.get(key);
        if (value instanceof Boolean bool) return bool;
        String text = String.valueOf(value).strip();
        if (!"true".equalsIgnoreCase(text) && !"false".equalsIgnoreCase(text)) {
            throw new BusinessException("通知偏好格式不正确");
        }
        return Boolean.parseBoolean(text);
    }

    private String timeValue(Map<String, Object> body, String key, String fallback) {
        if (!body.containsKey(key)) return fallback;
        String value = String.valueOf(body.get(key)).strip();
        if (!value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) throw new BusinessException("免打扰时间格式不正确");
        return value;
    }
}
