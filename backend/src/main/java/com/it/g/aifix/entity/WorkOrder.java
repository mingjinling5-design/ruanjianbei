package com.it.g.aifix.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("work_order")
public class WorkOrder {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String workOrderNo;
    private String title;
    private Long deviceId;
    private String deviceName;
    private String deviceModel;
    private String problemDesc;
    private String status;
    private String priority;
    private String source;
    private Long submitterId;
    private String contact;
    private String contactPhone;
    private String contactEmail;
    private String record;
    private LocalDateTime finishTime;
    private String faultPath;
    private String faultPhenomenon;
    private String aiFaultCause;
    private String manualFaultCause;
    private String diagnosisSource;
    private String replaceMaterials;
    private String resultImagesJson;
    private String knowledgeSourcesJson;
    private String aiStepsJson;
    private String finalResult;
    private String riskReminder;
    private String maintenanceAdvice;
    private String metadataJson;
    private LocalDateTime submitTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer deleted;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getWorkOrderNo() {
        return workOrderNo;
    }

    public void setWorkOrderNo(String workOrderNo) {
        this.workOrderNo = workOrderNo;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Long getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(Long deviceId) {
        this.deviceId = deviceId;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public void setDeviceName(String deviceName) {
        this.deviceName = deviceName;
    }

    public String getDeviceModel() {
        return deviceModel;
    }

    public void setDeviceModel(String deviceModel) {
        this.deviceModel = deviceModel;
    }

    public String getProblemDesc() {
        return problemDesc;
    }

    public void setProblemDesc(String problemDesc) {
        this.problemDesc = problemDesc;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public Long getSubmitterId() {
        return submitterId;
    }

    public void setSubmitterId(Long submitterId) {
        this.submitterId = submitterId;
    }

    public String getContact() {
        return contact;
    }

    public void setContact(String contact) {
        this.contact = contact;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getRecord() {
        return record;
    }

    public void setRecord(String record) {
        this.record = record;
    }

    public LocalDateTime getFinishTime() {
        return finishTime;
    }

    public void setFinishTime(LocalDateTime finishTime) {
        this.finishTime = finishTime;
    }

    public String getFaultPath() {
        return faultPath;
    }

    public void setFaultPath(String faultPath) {
        this.faultPath = faultPath;
    }

    public String getFaultPhenomenon() {
        return faultPhenomenon;
    }

    public void setFaultPhenomenon(String faultPhenomenon) {
        this.faultPhenomenon = faultPhenomenon;
    }

    public String getAiFaultCause() {
        return aiFaultCause;
    }

    public void setAiFaultCause(String aiFaultCause) {
        this.aiFaultCause = aiFaultCause;
    }

    public String getManualFaultCause() {
        return manualFaultCause;
    }

    public void setManualFaultCause(String manualFaultCause) {
        this.manualFaultCause = manualFaultCause;
    }

    public String getDiagnosisSource() {
        return diagnosisSource;
    }

    public void setDiagnosisSource(String diagnosisSource) {
        this.diagnosisSource = diagnosisSource;
    }

    public String getReplaceMaterials() {
        return replaceMaterials;
    }

    public void setReplaceMaterials(String replaceMaterials) {
        this.replaceMaterials = replaceMaterials;
    }

    public String getResultImagesJson() {
        return resultImagesJson;
    }

    public void setResultImagesJson(String resultImagesJson) {
        this.resultImagesJson = resultImagesJson;
    }

    public String getKnowledgeSourcesJson() {
        return knowledgeSourcesJson;
    }

    public void setKnowledgeSourcesJson(String knowledgeSourcesJson) {
        this.knowledgeSourcesJson = knowledgeSourcesJson;
    }

    public String getAiStepsJson() {
        return aiStepsJson;
    }

    public void setAiStepsJson(String aiStepsJson) {
        this.aiStepsJson = aiStepsJson;
    }

    public String getFinalResult() {
        return finalResult;
    }

    public void setFinalResult(String finalResult) {
        this.finalResult = finalResult;
    }

    public String getRiskReminder() {
        return riskReminder;
    }

    public void setRiskReminder(String riskReminder) {
        this.riskReminder = riskReminder;
    }

    public String getMaintenanceAdvice() {
        return maintenanceAdvice;
    }

    public void setMaintenanceAdvice(String maintenanceAdvice) {
        this.maintenanceAdvice = maintenanceAdvice;
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
    }

    public LocalDateTime getSubmitTime() {
        return submitTime;
    }

    public void setSubmitTime(LocalDateTime submitTime) {
        this.submitTime = submitTime;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Integer getDeleted() {
        return deleted;
    }

    public void setDeleted(Integer deleted) {
        this.deleted = deleted;
    }
}
