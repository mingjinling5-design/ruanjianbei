package com.it.g.aifix.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("user_preferences")
public class UserPreference {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Boolean announcementEnabled;
    private Boolean workOrderEnabled;
    private Boolean maintenanceEnabled;
    private Boolean emailEnabled;
    private Boolean quietHoursEnabled;
    private String quietStart;
    private String quietEnd;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Boolean getAnnouncementEnabled() { return announcementEnabled; }
    public void setAnnouncementEnabled(Boolean announcementEnabled) { this.announcementEnabled = announcementEnabled; }
    public Boolean getWorkOrderEnabled() { return workOrderEnabled; }
    public void setWorkOrderEnabled(Boolean workOrderEnabled) { this.workOrderEnabled = workOrderEnabled; }
    public Boolean getMaintenanceEnabled() { return maintenanceEnabled; }
    public void setMaintenanceEnabled(Boolean maintenanceEnabled) { this.maintenanceEnabled = maintenanceEnabled; }
    public Boolean getEmailEnabled() { return emailEnabled; }
    public void setEmailEnabled(Boolean emailEnabled) { this.emailEnabled = emailEnabled; }
    public Boolean getQuietHoursEnabled() { return quietHoursEnabled; }
    public void setQuietHoursEnabled(Boolean quietHoursEnabled) { this.quietHoursEnabled = quietHoursEnabled; }
    public String getQuietStart() { return quietStart; }
    public void setQuietStart(String quietStart) { this.quietStart = quietStart; }
    public String getQuietEnd() { return quietEnd; }
    public void setQuietEnd(String quietEnd) { this.quietEnd = quietEnd; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
