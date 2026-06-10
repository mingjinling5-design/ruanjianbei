package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.model.LanguageModelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class WorkOrderService {

    private static final Logger log = LoggerFactory.getLogger(WorkOrderService.class);
    private static final DateTimeFormatter WORK_ORDER_NO_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final long SUMMARY_MODEL_TIMEOUT_SECONDS = 6L;
    private static final String STATUS_PENDING = "待处理";
    private static final String STATUS_IN_PROGRESS = "处理中";
    private static final String STATUS_CONFIRMING = "待确认";
    private static final String STATUS_CLOSED = "已关闭";

    private final WorkOrderMapper workOrderMapper;
    private final DeviceMapper deviceMapper;
    private final ObjectMapper objectMapper;
    private final LanguageModelService languageModelService;
    private final PromptTemplateService promptTemplateService;

    public WorkOrderService(WorkOrderMapper workOrderMapper, DeviceMapper deviceMapper, ObjectMapper objectMapper,
                            LanguageModelService languageModelService, PromptTemplateService promptTemplateService) {
        this.workOrderMapper = workOrderMapper;
        this.deviceMapper = deviceMapper;
        this.objectMapper = objectMapper;
        this.languageModelService = languageModelService;
        this.promptTemplateService = promptTemplateService;
    }

    public List<Map<String, Object>> myWorkOrders(String status, String keyword) {
        AuthPrincipal principal = UserContextHolder.get();
        return listByUser(principal, status, keyword);
    }

    public Map<String, Object> summary(Map<String, Object> body) {
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> request = body == null ? Map.of() : body;
        String deviceName = String.valueOf(request.getOrDefault("deviceName", "\u672a\u77e5\u8bbe\u5907"));
        String deviceModel = String.valueOf(request.getOrDefault("deviceModel", "\u672a\u77e5\u578b\u53f7"));
        String faultPhenomenon = String.valueOf(request.getOrDefault("faultPhenomenon", "\u5f85\u8865\u5145"));
        result.put("deviceName", deviceName);
        result.put("deviceModel", deviceModel);
        result.put("faultPhenomenon", faultPhenomenon);
        result.put("knowledgeSources", request.getOrDefault("knowledgeSources", List.of()));
        result.put("completedSteps", request.getOrDefault("completedSteps", List.of()));

        String prompt = promptTemplateService.render("workorder_summary",
                Map.of("device_name", deviceName, "device_model", deviceModel, "fault_phenomenon", faultPhenomenon));
        if (prompt == null) {
            prompt = "\u4f60\u662f\u4e00\u540d\u5de5\u4e1a\u8bbe\u5907\u68c0\u4fee\u4e13\u5bb6\u3002\u8bf7\u6839\u636e\u4ee5\u4e0b\u5de5\u5355\u4fe1\u606f\uff0c\u751f\u6210\u7ef4\u4fee\u603b\u7ed3\uff0c\u4ee5JSON\u683c\u5f0f\u8fd4\u56de\u3002\n" +
                    "\u5305\u542b\u5b57\u6bb5\uff1aaiJudgement\uff08AI\u6545\u969c\u5224\u65ad\uff09\u3001finalResult\uff08\u6700\u7ec8\u5904\u7406\u7ed3\u679c\uff09\u3001riskReminder\uff08\u98ce\u9669\u63d0\u9192\uff09\u3001maintenanceAdvice\uff08\u540e\u7eed\u7ef4\u62a4\u5efa\u8bae\uff09\u3002\n" +
                    "\u53ea\u8fd4\u56deJSON\u5bf9\u8c61\uff0c\u4e0d\u8981\u5176\u4ed6\u6587\u5b57\u3002\n\n" +
                    "\u8bbe\u5907\u540d\u79f0\uff1a" + deviceName + "\n" +
                    "\u8bbe\u5907\u578b\u53f7\uff1a" + deviceModel + "\n" +
                    "\u6545\u969c\u73b0\u8c61\uff1a" + faultPhenomenon;
        }

        final String summaryPrompt = prompt;
        AuthPrincipal principal = UserContextHolder.get();
        CompletableFuture<String> summaryFuture = CompletableFuture.supplyAsync(() -> {
            UserContextHolder.set(principal);
            try {
                return languageModelService.chat(null, summaryPrompt);
            } finally {
                UserContextHolder.clear();
            }
        });
        try {
            String llmResult = summaryFuture.get(SUMMARY_MODEL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            Map<String, String> parsed = parseSummaryFromLlm(llmResult);
            if (parsed.isEmpty()) {
                applySummaryFallback(result, deviceName, deviceModel, faultPhenomenon, "模型返回为空，已使用规则化总结");
            } else {
                result.put("aiJudgement", parsed.getOrDefault("aiJudgement", fallbackAiJudgement(deviceName, deviceModel, faultPhenomenon)));
                result.put("finalResult", parsed.getOrDefault("finalResult", fallbackFinalResult()));
                result.put("riskReminder", parsed.getOrDefault("riskReminder", fallbackRiskReminder()));
                result.put("maintenanceAdvice", parsed.getOrDefault("maintenanceAdvice", fallbackMaintenanceAdvice(faultPhenomenon)));
                result.put("generationMode", "LLM");
            }
        } catch (TimeoutException e) {
            summaryFuture.cancel(true);
            log.warn("workOrderSummary LLM\u8c03\u7528\u8d85\u65f6\uff0c\u5df2\u8fd4\u56de\u6f14\u793a\u5feb\u901f\u603b\u7ed3");
            applySummaryFallback(result, deviceName, deviceModel, faultPhenomenon, "模型调用超过 " + SUMMARY_MODEL_TIMEOUT_SECONDS + " 秒，已使用规则化总结");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("workOrderSummary LLM\u8c03\u7528\u88ab\u4e2d\u65ad");
            applySummaryFallback(result, deviceName, deviceModel, faultPhenomenon, "模型调用被中断，已使用规则化总结");
        } catch (Exception e) {
            log.warn("workOrderSummary LLM\u8c03\u7528\u5931\u8d25: {}", e.getMessage());
            applySummaryFallback(result, deviceName, deviceModel, faultPhenomenon, "模型调用失败，已使用规则化总结");
        }

        result.put("handler", String.valueOf(request.getOrDefault("handler", "\u5f53\u524d\u7528\u6237")));
        result.put("contactPhone", String.valueOf(request.getOrDefault("contactPhone", "")));
        result.put("submitTime", LocalDateTime.now().format(DATE_TIME_FORMATTER));
        result.put("status", "\u5f85\u786e\u8ba4");
        return result;
    }

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        WorkOrder workOrder = new WorkOrder();
        fillCommonFields(workOrder, request, false);
        bindSubmitter(workOrder);
        workOrder.setWorkOrderNo(generateWorkOrderNo());
        workOrder.setTitle(text(request, "title", workOrder.getDeviceName() + " \u6545\u969c\u5de5\u5355"));
        workOrder.setStatus(text(request, "status", "\u5904\u7406\u4e2d"));
        workOrder.setSource(text(request, "source", "\u4eba\u5de5\u521b\u5efa"));
        workOrder.setRecord(text(request, "record", "\u65b0\u5efa\u5de5\u5355\uff0c\u7b49\u5f85\u5904\u7406\u3002"));
        workOrder.setDeleted(0);
        workOrder.setStatus(normalizeStatus(workOrder.getStatus(), STATUS_PENDING));
        workOrderMapper.insert(workOrder);
        return toDetailMap(workOrder);
    }

    public List<Map<String, Object>> list(String status, String keyword) {
        AuthPrincipal principal = UserContextHolder.get();
        if (!principal.isAdministrator()) {
            return listByUser(principal, status, keyword);
        }
        LambdaQueryWrapper<WorkOrder> wrapper = new LambdaQueryWrapper<WorkOrder>()
                .eq(WorkOrder::getDeleted, 0)
                .orderByDesc(WorkOrder::getSubmitTime)
                .orderByDesc(WorkOrder::getId);
        if (status != null && !status.isBlank() && !"\u5168\u90e8".equals(status) && !"all".equalsIgnoreCase(status)) {
            wrapper.eq(WorkOrder::getStatus, status.strip());
        }
        if (keyword != null && !keyword.isBlank()) {
            String normalizedKeyword = keyword.strip();
            wrapper.and(condition -> condition
                    .like(WorkOrder::getWorkOrderNo, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getTitle, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getDeviceName, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getDeviceModel, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getProblemDesc, normalizedKeyword));
        }
        return workOrderMapper.selectList(wrapper).stream()
                .map(this::toListMap)
                .toList();
    }

    public List<Map<String, Object>> listByUser(AuthPrincipal principal, String status, String keyword) {
        LambdaQueryWrapper<WorkOrder> wrapper = new LambdaQueryWrapper<WorkOrder>()
                .eq(WorkOrder::getDeleted, 0)
                .orderByDesc(WorkOrder::getSubmitTime)
                .orderByDesc(WorkOrder::getId);
        wrapper.and(condition -> condition
                .eq(WorkOrder::getSubmitterId, principal.userId())
                .or(nested -> nested
                        .isNull(WorkOrder::getSubmitterId)
                        .eq(WorkOrder::getContact, principal.username())));
        if (status != null && !status.isBlank() && !"\u5168\u90e8".equals(status) && !"all".equalsIgnoreCase(status)) {
            wrapper.eq(WorkOrder::getStatus, status.strip());
        }
        if (keyword != null && !keyword.isBlank()) {
            String normalizedKeyword = keyword.strip();
            wrapper.and(condition -> condition
                    .like(WorkOrder::getWorkOrderNo, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getTitle, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getDeviceName, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getDeviceModel, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getProblemDesc, normalizedKeyword));
        }
        return workOrderMapper.selectList(wrapper).stream()
                .map(this::toListMap)
                .toList();
    }

    public Map<String, Object> detail(String idOrNo) {
        WorkOrder workOrder = findByIdOrNo(idOrNo);
        assertCanAccess(workOrder);
        return toDetailMap(workOrder);
    }

    @Transactional
    public Map<String, Object> update(String idOrNo, Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        WorkOrder workOrder = findByIdOrNo(idOrNo);
        assertCanManage(workOrder);
        assertNotClosed(workOrder);
        applyMutableFields(workOrder, request);
        if (request.containsKey("status")) workOrder.setStatus(normalizeStatus(text(request, "status", workOrder.getStatus()), workOrder.getStatus()));
        workOrderMapper.updateById(workOrder);
        return toDetailMap(workOrder);
    }

    @Transactional
    public Map<String, Object> close(String idOrNo, Map<String, Object> body) {
        Map<String, Object> request = new LinkedHashMap<>(normalizeBody(body));
        WorkOrder workOrder = findByIdOrNo(idOrNo);
        assertCanManage(workOrder);
        assertNotClosed(workOrder);
        applyMutableFields(workOrder, request);
        workOrder.setStatus(STATUS_CLOSED);
        workOrder.setFinishTime(LocalDateTime.now());
        workOrderMapper.updateById(workOrder);
        return toDetailMap(workOrder);
    }

    @Transactional
    public Map<String, Object> smartSubmit(Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        WorkOrder workOrder = new WorkOrder();
        fillCommonFields(workOrder, request, true);
        bindSubmitter(workOrder);
        workOrder.setWorkOrderNo(generateWorkOrderNo());
        workOrder.setTitle(text(request, "title", text(request, "deviceModel", workOrder.getDeviceName()) + " \u667a\u80fd\u5904\u7406\u5de5\u5355"));
        workOrder.setStatus(text(request, "status", "\u5f85\u786e\u8ba4"));
        workOrder.setPriority(text(request, "priority", "\u4e2d"));
        workOrder.setSource(text(request, "source", "AI \u751f\u6210"));
        workOrder.setRecord(text(request, "record", text(request, "finalResult", "\u5df2\u751f\u6210\u667a\u80fd\u5de5\u5355")));
        workOrder.setDiagnosisSource(text(request, "diagnosisSource", "\u5927\u6a21\u578b\u77e5\u8bc6\u5e93\u67e5\u8be2"));
        workOrder.setDeleted(0);
        workOrder.setStatus(normalizeStatus(workOrder.getStatus(), STATUS_CONFIRMING));
        workOrderMapper.insert(workOrder);
        return toDetailMap(workOrder);
    }

    private void fillCommonFields(WorkOrder workOrder, Map<String, Object> request, boolean smartSubmit) {
        Device device = resolveDevice(request);
        workOrder.setDeviceId(device == null ? parseLong(request.get("deviceId")) : device.getId());
        workOrder.setDeviceName(text(request, "deviceName", device == null ? "\u672a\u77e5\u8bbe\u5907" : device.getDeviceName()));
        workOrder.setDeviceModel(text(request, "deviceModel", device == null ? null : device.getDeviceModel()));
        workOrder.setProblemDesc(text(request, smartSubmit ? "faultPhenomenon" : "problemDesc", "\u5f85\u8865\u5145\u95ee\u9898\u63cf\u8ff0"));
        workOrder.setPriority(text(request, "priority", "\u4e2d"));
        workOrder.setContact(text(request, "contact", text(request, "handler", "\u5f53\u524d\u7528\u6237")));
        workOrder.setContactPhone(text(request, "contactPhone", ""));
        workOrder.setContactEmail(text(request, "contactEmail", ""));
        workOrder.setFaultPath(text(request, "faultPath", workOrder.getDeviceModel()));
        workOrder.setFaultPhenomenon(text(request, "faultPhenomenon", workOrder.getProblemDesc()));
        workOrder.setAiFaultCause(text(request, "aiFaultCause", text(request, "aiJudgement", "AI \u521d\u6b65\u5224\u65ad\u9700\u7ed3\u5408\u8bbe\u5907\u624b\u518c\u4e0e\u73b0\u573a\u7ee7\u7eed\u5206\u6790\u3002")));
        workOrder.setManualFaultCause(text(request, "manualFaultCause", text(request, "finalResult", "\u5f85\u4eba\u5de5\u586b\u5199\u3002")));
        workOrder.setDiagnosisSource(text(request, "diagnosisSource", "\u4eba\u5de5\u8bca\u65ad"));
        workOrder.setReplaceMaterials(text(request, "replaceMaterials", text(request, "maintenanceAdvice", "\u5f85\u786e\u8ba4\u66f4\u6362\u96f6\u4ef6\u6216\u8017\u6750\u3002")));
        workOrder.setResultImagesJson(writeJson(valueOrDefault(request, "resultImages", List.of())));
        workOrder.setKnowledgeSourcesJson(writeJson(valueOrDefault(request, "knowledgeSources", List.of())));
        workOrder.setAiStepsJson(writeJson(valueOrDefault(request, "aiSteps", valueOrDefault(request, "completedSteps", List.of()))));
        workOrder.setFinalResult(text(request, "finalResult", null));
        workOrder.setRiskReminder(text(request, "riskReminder", null));
        workOrder.setMaintenanceAdvice(text(request, "maintenanceAdvice", null));
        workOrder.setMetadataJson(writeJson(valueOrDefault(request, "metadata", Map.of())));
        workOrder.setSubmitTime(parseDateTime(request.get("submitTime"), LocalDateTime.now()));
        workOrder.setFinishTime(parseDateTime(request.get("finishTime"), null));
    }

    private void bindSubmitter(WorkOrder workOrder) {
        AuthPrincipal principal = UserContextHolder.get();
        workOrder.setSubmitterId(principal.userId());
        if (workOrder.getContact() == null || workOrder.getContact().isBlank() || "当前用户".equals(workOrder.getContact())) {
            workOrder.setContact(principal.username());
        }
    }

    private void applyMutableFields(WorkOrder workOrder, Map<String, Object> request) {
        if (request.containsKey("title")) workOrder.setTitle(text(request, "title", workOrder.getTitle()));
        if (request.containsKey("priority")) workOrder.setPriority(text(request, "priority", workOrder.getPriority()));
        if (request.containsKey("problemDesc")) workOrder.setProblemDesc(text(request, "problemDesc", workOrder.getProblemDesc()));
        if (request.containsKey("description")) workOrder.setProblemDesc(text(request, "description", workOrder.getProblemDesc()));
        if (request.containsKey("contact")) workOrder.setContact(text(request, "contact", workOrder.getContact()));
        if (request.containsKey("team")) workOrder.setContact(text(request, "team", workOrder.getContact()));
        if (request.containsKey("record")) workOrder.setRecord(text(request, "record", workOrder.getRecord()));
        if (request.containsKey("finalResult")) workOrder.setFinalResult(text(request, "finalResult", workOrder.getFinalResult()));
        if (request.containsKey("riskReminder")) workOrder.setRiskReminder(text(request, "riskReminder", workOrder.getRiskReminder()));
        if (request.containsKey("maintenanceAdvice")) workOrder.setMaintenanceAdvice(text(request, "maintenanceAdvice", workOrder.getMaintenanceAdvice()));
    }

    private void assertCanAccess(WorkOrder workOrder) {
        AuthPrincipal principal = UserContextHolder.get();
        if (principal.isAdministrator() || isOwnedBy(workOrder, principal)) {
            return;
        }
        throw BusinessException.forbidden("Permission denied");
    }

    private void assertCanManage(WorkOrder workOrder) {
        assertCanAccess(workOrder);
    }

    private void assertNotClosed(WorkOrder workOrder) {
        if (workOrder != null && isClosedStatus(workOrder.getStatus())) {
            throw BusinessException.badRequest("Closed work orders cannot be updated");
        }
    }

    private boolean isClosedStatus(String status) {
        return status != null && (STATUS_CLOSED.equals(status.strip()) || "CLOSED".equalsIgnoreCase(status.strip()));
    }

    private boolean isOwnedBy(WorkOrder workOrder, AuthPrincipal principal) {
        if (workOrder == null || principal == null) {
            return false;
        }
        if (workOrder.getSubmitterId() != null) {
            return workOrder.getSubmitterId().equals(principal.userId());
        }
        return workOrder.getContact() != null && workOrder.getContact().equals(principal.username());
    }

    private Device resolveDevice(Map<String, Object> request) {
        Long deviceId = parseLong(request.get("deviceId"));
        if (deviceId == null) {
            return null;
        }
        Device device = deviceMapper.selectById(deviceId);
        if (device == null || Integer.valueOf(1).equals(device.getDeleted())) {
            throw new BusinessException("\u8bbe\u5907\u4e0d\u5b58\u5728\uff0c\u65e0\u6cd5\u521b\u5efa\u5de5\u5355");
        }
        return device;
    }

    private WorkOrder findByIdOrNo(String idOrNo) {
        if (idOrNo == null || idOrNo.isBlank()) {
            throw new BusinessException("\u5de5\u5355ID\u4e0d\u80fd\u4e3a\u7a7a");
        }
        WorkOrder workOrder = null;
        Long id = parseLong(idOrNo);
        if (id != null) {
            workOrder = workOrderMapper.selectById(id);
        }
        if (workOrder == null) {
            workOrder = workOrderMapper.selectOne(new LambdaQueryWrapper<WorkOrder>()
                    .eq(WorkOrder::getDeleted, 0)
                    .eq(WorkOrder::getWorkOrderNo, idOrNo.strip())
                    .last("LIMIT 1"));
        }
        if (workOrder == null || Integer.valueOf(1).equals(workOrder.getDeleted())) {
            throw new BusinessException("\u5de5\u5355\u4e0d\u5b58\u5728");
        }
        return workOrder;
    }

    private Map<String, Object> toListMap(WorkOrder workOrder) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(workOrder.getId()));
        result.put("code", workOrder.getWorkOrderNo());
        result.put("title", cleanDisplayText(workOrder.getTitle(), "未命名工单"));
        result.put("deviceName", cleanDisplayText(workOrder.getDeviceName(), "未知设备"));
        result.put("deviceModel", cleanDisplayText(workOrder.getDeviceModel(), ""));
        result.put("problemDesc", cleanDisplayText(workOrder.getProblemDesc(), "待补充问题描述"));
        result.put("submitTime", formatDateTime(workOrder.getSubmitTime()));
        result.put("status", normalizeStatusForDisplay(workOrder.getStatus()));
        result.put("priority", normalizePriorityForDisplay(workOrder.getPriority()));
        result.put("source", cleanDisplayText(workOrder.getSource(), ""));
        result.put("submitterId", workOrder.getSubmitterId());
        result.put("contact", cleanDisplayText(workOrder.getContact(), "未分配"));
        result.put("record", cleanDisplayText(workOrder.getRecord(), ""));
        result.put("finishTime", formatDateTime(workOrder.getFinishTime()));
        return result;
    }

    private Map<String, Object> toDetailMap(WorkOrder workOrder) {
        Map<String, Object> result = new LinkedHashMap<>(toListMap(workOrder));
        result.put("contact", cleanDisplayText(workOrder.getContact(), "未分配"));
        result.put("contactPhone", cleanDisplayText(workOrder.getContactPhone(), ""));
        result.put("contactEmail", cleanDisplayText(workOrder.getContactEmail(), ""));
        result.put("record", cleanDisplayText(workOrder.getRecord(), ""));
        result.put("finishTime", formatDateTime(workOrder.getFinishTime()));
        result.put("faultPath", cleanDisplayText(workOrder.getFaultPath(), ""));
        result.put("faultPhenomenon", cleanDisplayText(workOrder.getFaultPhenomenon(), ""));
        result.put("aiFaultCause", cleanDisplayText(workOrder.getAiFaultCause(), ""));
        result.put("manualFaultCause", cleanDisplayText(workOrder.getManualFaultCause(), ""));
        result.put("diagnosisSource", cleanDisplayText(workOrder.getDiagnosisSource(), ""));
        result.put("replaceMaterials", cleanDisplayText(workOrder.getReplaceMaterials(), ""));
        result.put("resultImages", readJson(workOrder.getResultImagesJson(), List.of()));
        result.put("knowledgeSources", readJson(workOrder.getKnowledgeSourcesJson(), List.of()));
        result.put("aiSteps", readJson(workOrder.getAiStepsJson(), List.of()));
        result.put("finalResult", cleanDisplayText(workOrder.getFinalResult(), ""));
        result.put("riskReminder", cleanDisplayText(workOrder.getRiskReminder(), ""));
        result.put("maintenanceAdvice", cleanDisplayText(workOrder.getMaintenanceAdvice(), ""));
        result.put("metadata", readJson(workOrder.getMetadataJson(), Map.of()));
        result.put("timeline", List.of(Map.of(
                "time", workOrder.getSubmitTime() == null ? "\u521a\u521a" : workOrder.getSubmitTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                "title", "\u521b\u5efa\u5de5\u5355",
                "desc", cleanDisplayText(workOrder.getSource(), "") + "\uff0c\u5f53\u524d\u72b6\u6001\uff1a" + normalizeStatusForDisplay(workOrder.getStatus())
        )));
        return result;
    }

    private Map<String, String> parseSummaryFromLlm(String llmResult) {
        Map<String, String> result = new LinkedHashMap<>();
        if (llmResult == null || llmResult.isBlank()) {
            return result;
        }
        try {
            String json = extractJsonObject(llmResult);
            Map<String, Object> parsed = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
            for (Map.Entry<String, Object> entry : parsed.entrySet()) {
                result.put(entry.getKey(), String.valueOf(entry.getValue()));
            }
        } catch (Exception e) {
            log.debug("workOrderSummary LLM\u7ed3\u679c\u89e3\u6790\u5931\u8d25: {}", e.getMessage());
        }
        return result;
    }

    private void applySummaryFallback(
            Map<String, Object> result,
            String deviceName,
            String deviceModel,
            String faultPhenomenon,
            String note
    ) {
        result.put("aiJudgement", fallbackAiJudgement(deviceName, deviceModel, faultPhenomenon));
        result.put("finalResult", fallbackFinalResult());
        result.put("riskReminder", fallbackRiskReminder());
        result.put("maintenanceAdvice", fallbackMaintenanceAdvice(faultPhenomenon));
        result.put("generationMode", "FAST_FALLBACK");
        result.put("generationNote", note);
    }

    private String fallbackAiJudgement(String deviceName, String deviceModel, String faultPhenomenon) {
        String deviceText = (deviceName == null || deviceName.isBlank() ? "当前设备" : deviceName)
                + (deviceModel == null || deviceModel.isBlank() ? "" : "（" + deviceModel + "）");
        return deviceText + "出现“" + faultPhenomenon + "”，结合知识库证据，优先按机械连接、轴承润滑、冷却散热和电气驱动四类原因排查。";
    }

    private String fallbackFinalResult() {
        return "已生成安全隔离、参数复核、关键部件检查、复测归档的闭环处置建议，现场完成后可补充检测值并提交确认。";
    }

    private String fallbackRiskReminder() {
        return "处理前必须停机断电、挂牌上锁；涉及高温、旋转部件或带压部位时，需等待降温泄压并佩戴防护用品。";
    }

    private String fallbackMaintenanceAdvice(String faultPhenomenon) {
        if (faultPhenomenon != null && faultPhenomenon.matches(".*(振动|异响|轴承|联轴器).*")) {
            return "后续巡检重点记录振动值、轴承温度、润滑状态和联轴器对中情况，连续观察不少于一个运行周期。";
        }
        if (faultPhenomenon != null && faultPhenomenon.matches(".*(温升|高温|过热|散热).*")) {
            return "后续巡检重点关注温度趋势、风道散热、滤网积尘和冷却部件状态，异常升温需及时复测。";
        }
        return "后续巡检保留运行参数、处理动作、替换材料和复测结论，便于审核入库和后续复用。";
    }

    private String extractJsonObject(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }

    private String generateWorkOrderNo() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "WO" + LocalDateTime.now().format(WORK_ORDER_NO_TIME_FORMAT) + suffix;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException("\u5de5\u5355JSON\u5b57\u6bb5\u683c\u5f0f\u9519\u8bef");
        }
    }

    private Object readJson(String json, Object fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (JsonProcessingException exception) {
            return fallback;
        }
    }

    private Map<String, Object> normalizeBody(Map<String, Object> body) {
        return body == null ? Map.of() : body;
    }

    private String normalizeStatus(String status, String fallback) {
        if (status == null) {
            return fallback;
        }
        String normalized = status.strip();
        return List.of(STATUS_PENDING, STATUS_IN_PROGRESS, STATUS_CONFIRMING, STATUS_CLOSED).contains(normalized)
                ? normalized
                : fallback;
    }

    private String normalizeStatusForDisplay(String status) {
        String cleaned = cleanDisplayText(status, "");
        if ("CLOSED".equalsIgnoreCase(cleaned)) {
            return STATUS_CLOSED;
        }
        return normalizeStatus(cleaned, STATUS_PENDING);
    }

    private String normalizePriorityForDisplay(String priority) {
        String cleaned = cleanDisplayText(priority, "");
        if (cleaned.isBlank()) {
            return "中";
        }
        String upper = cleaned.toUpperCase();
        return switch (upper) {
            case "P0", "HIGH", "URGENT" -> "高";
            case "MEDIUM", "NORMAL" -> "中";
            case "LOW" -> "低";
            default -> cleaned;
        };
    }

    private Object valueOrDefault(Map<String, Object> body, String key, Object defaultValue) {
        Object value = body.get(key);
        return value == null ? defaultValue : value;
    }

    private String text(Map<String, Object> body, String key, String defaultValue) {
        Object value = body.get(key);
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? defaultValue : text.strip();
    }

    private Long parseLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            String text = String.valueOf(value);
            return text.isBlank() ? null : Long.valueOf(text);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private LocalDateTime parseDateTime(Object value, LocalDateTime defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value);
        if (text.isBlank()) {
            return defaultValue;
        }
        try {
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(text, DATE_TIME_FORMATTER);
            } catch (DateTimeParseException exception) {
                return defaultValue;
            }
        }
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? "" : value.format(DATE_TIME_FORMATTER);
    }

    private String emptyIfNull(String value) {
        return value == null ? "" : value;
    }

    private String cleanDisplayText(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String text = value.strip();
        if (isPlaceholderNoise(text)) {
            return fallback;
        }
        String cleaned = text
                .replace('\uFFFD', '?')
                .replaceAll("\\?{2,}", " ")
                .replaceAll("\\s+", " ")
                .strip();
        if (isPlaceholderNoise(cleaned)) {
            return fallback;
        }
        return cleaned;
    }

    private boolean isPlaceholderNoise(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String compact = value
                .replace("?", "")
                .replace("\uFFFD", "")
                .replaceAll("\\s+", "");
        return compact.isBlank();
    }
}
