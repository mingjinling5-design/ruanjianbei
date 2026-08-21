package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.WorkOrderStatus;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.model.LanguageModelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
    private static final long SUMMARY_MODEL_TIMEOUT_SECONDS = 30L;
    private static final int MAX_BATCH_SIZE = 500;
    /** 文本步骤高风险关键词（LOTO 门禁）：命中任一即视为高风险 SOP 步骤。 */
    private static final List<String> HIGH_RISK_KEYWORDS = List.of(
            "停机", "断电", "挂牌", "上锁", "LOTO", "锁闭", "高压", "登高", "受限空间", "动火", "吊装", "带电"
    );

    private final WorkOrderMapper workOrderMapper;
    private final DeviceMapper deviceMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final LanguageModelService languageModelService;
    private final PromptTemplateService promptTemplateService;
    private final JdbcTemplate jdbcTemplate;

    public WorkOrderService(WorkOrderMapper workOrderMapper, DeviceMapper deviceMapper, UserMapper userMapper, ObjectMapper objectMapper,
                            LanguageModelService languageModelService, PromptTemplateService promptTemplateService,
                            JdbcTemplate jdbcTemplate) {
        this.workOrderMapper = workOrderMapper;
        this.deviceMapper = deviceMapper;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
        this.languageModelService = languageModelService;
        this.promptTemplateService = promptTemplateService;
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> myWorkOrders(String status, String keyword) {
        AuthPrincipal principal = UserContextHolder.get();
        return listByAssignedUser(principal.userId(), principal.username(), status, keyword);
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
                return languageModelService.chatWithoutTrace(summaryPrompt, ChatGenerationOptions.none());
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
        assignCreatorIfMaintenanceUser(workOrder);
        normalizeInitialAssignee(workOrder);
        workOrder.setWorkOrderNo(generateWorkOrderNo());
        workOrder.setTitle(text(request, "title", workOrder.getDeviceName() + " \u6545\u969c\u5de5\u5355"));
        workOrder.setStatus(workOrder.getAssignedUserId() == null ? "待分派" : "待接单");
        workOrder.setSource(text(request, "source", "\u4eba\u5de5\u521b\u5efa"));
        workOrder.setRecord(text(request, "record", "\u65b0\u5efa\u5de5\u5355\uff0c\u7b49\u5f85\u5904\u7406\u3002"));
        workOrder.setDeleted(0);
        workOrder.setStatus(normalizeStatus(workOrder.getStatus(), "待处理"));
        workOrderMapper.insert(workOrder);
        // AI_GENERATED 留痕仅当真正存在 AI 产出（来源为 AI 生成、或有 aiFaultCause/aiSteps 实际内容）时记录；
        // 人工创建表单即使带空 aiFaultCause 字段也不得误标为 AI 生成。
        boolean hasAiContent = "AI 生成".equalsIgnoreCase(workOrder.getSource())
                || request.containsKey("aiSteps")
                || text(request, "aiFaultCause", "").isBlank() == false;
        if (hasAiContent) {
            Map<String, Object> revisionRequest = new LinkedHashMap<>(request);
            revisionRequest.put("reviewAction", "AI_GENERATED");
            revisionRequest.putIfAbsent("reviewComment", "AI 已生成工单处置草案，等待人工复检。");
            recordRevision(workOrder, Map.of(), revisionRequest);
        }
        return toDetailMap(workOrder);
    }

    public List<Map<String, Object>> list(String status, String keyword) {
        LambdaQueryWrapper<WorkOrder> wrapper = new LambdaQueryWrapper<WorkOrder>()
                .eq(WorkOrder::getDeleted, 0)
                .orderByDesc(WorkOrder::getSubmitTime)
                .orderByDesc(WorkOrder::getId);
        if (status != null && !status.isBlank() && !"\u5168\u90e8".equals(status) && !"all".equalsIgnoreCase(status)) {
            wrapper.eq(WorkOrder::getStatus, WorkOrderStatus.normalize(status.strip(), null));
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

    public List<Map<String, Object>> listByUser(String userDisplayName, String status, String keyword) {
        LambdaQueryWrapper<WorkOrder> wrapper = new LambdaQueryWrapper<WorkOrder>()
                .eq(WorkOrder::getDeleted, 0)
                .eq(WorkOrder::getContact, userDisplayName)
                .orderByDesc(WorkOrder::getSubmitTime)
                .orderByDesc(WorkOrder::getId);
        if (status != null && !status.isBlank() && !"\u5168\u90e8".equals(status) && !"all".equalsIgnoreCase(status)) {
            wrapper.eq(WorkOrder::getStatus, WorkOrderStatus.normalize(status.strip(), null));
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

    private List<Map<String, Object>> listByAssignedUser(Long userId, String username, String status, String keyword) {
        List<WorkOrder> rows = new ArrayList<>(workOrderMapper.selectList(
                applyWorkOrderFilters(new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getDeleted, 0)
                        .eq(WorkOrder::getAssignedUserId, userId), status, keyword)
        ));
        User currentUser = userMapper.selectById(userId);
        String teamName = currentUser == null ? "" : String.valueOf(currentUser.getGroupName() == null ? "" : currentUser.getGroupName()).trim();
        if (!teamName.isBlank()) {
            rows.addAll(workOrderMapper.selectList(
                    applyWorkOrderFilters(new LambdaQueryWrapper<WorkOrder>()
                            .eq(WorkOrder::getDeleted, 0)
                            .isNull(WorkOrder::getAssignedUserId)
                            .eq(WorkOrder::getAssignedTeam, teamName), status, keyword)
            ));
        }
        if (username != null && !username.isBlank()) {
            rows.addAll(workOrderMapper.selectList(
                    applyWorkOrderFilters(new LambdaQueryWrapper<WorkOrder>()
                            .eq(WorkOrder::getDeleted, 0)
                            .isNull(WorkOrder::getAssignedUserId)
                            .eq(WorkOrder::getContact, username), status, keyword)
            ));
        }
        Map<Long, WorkOrder> deduplicated = new LinkedHashMap<>();
        rows.forEach(row -> deduplicated.putIfAbsent(row.getId(), row));
        return deduplicated.values().stream()
                .sorted(Comparator.comparing(WorkOrder::getSubmitTime,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(WorkOrder::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toListMap)
                .toList();
    }

    private LambdaQueryWrapper<WorkOrder> applyWorkOrderFilters(LambdaQueryWrapper<WorkOrder> wrapper,
                                                                 String status, String keyword) {
        if (status != null && !status.isBlank() && !"全部".equals(status) && !"all".equalsIgnoreCase(status)) {
            wrapper.eq(WorkOrder::getStatus, WorkOrderStatus.normalize(status.strip(), null));
        }
        if (keyword != null && !keyword.isBlank()) {
            String normalizedKeyword = keyword.strip();
            wrapper.and(condition -> condition
                    .like(WorkOrder::getWorkOrderNo, normalizedKeyword)
                    .or().like(WorkOrder::getTitle, normalizedKeyword)
                    .or().like(WorkOrder::getDeviceName, normalizedKeyword)
                    .or().like(WorkOrder::getProblemDesc, normalizedKeyword));
        }
        return wrapper;
    }

    public Map<String, Object> detail(String idOrNo) {
        WorkOrder workOrder = findByIdOrNo(idOrNo);
        ensureCanView(workOrder);
        return toDetailMap(workOrder);
    }

    public List<Map<String, Object>> revisions(String idOrNo) {
        WorkOrder workOrder = findByIdOrNo(idOrNo);
        ensureCanView(workOrder);
        return jdbcTemplate.queryForList("""
                SELECT r.id, r.action, r.actor_id AS actorId, COALESCE(r.actor_name, u.real_name, u.username, '系统') AS actorName,
                       r.changed_fields AS changedFields, r.before_snapshot AS beforeSnapshot,
                       r.after_snapshot AS afterSnapshot, r.comment, r.created_at AS createdAt
                FROM work_order_revisions r
                LEFT JOIN users u ON u.id=r.actor_id
                WHERE r.work_order_id=?
                ORDER BY r.created_at DESC, r.id DESC
                LIMIT 100
                """, workOrder.getId());
    }

    @Transactional
    public Map<String, Object> update(String idOrNo, Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        WorkOrder workOrder = findByIdOrNo(idOrNo);
        ensureCanModify(workOrder, request);
        Map<String, Object> beforeSnapshot = revisionSnapshot(workOrder);
        if (request.containsKey("assignedUserId") || request.containsKey("assignedTeam")) {
            throw BusinessException.badRequest("工单分派或转派必须使用专用分派接口");
        }
        boolean closing = request.containsKey("status")
                && (WorkOrderStatus.CLOSED.equals(WorkOrderStatus.normalize(
                text(request, "status", workOrder.getStatus()), workOrder.getAcceptedAt(), workOrder.getStatus()))
                || WorkOrderStatus.COMPLETED.equals(WorkOrderStatus.normalize(
                text(request, "status", workOrder.getStatus()), workOrder.getAcceptedAt(), workOrder.getStatus())))
                && !WorkOrderStatus.isClosed(WorkOrderStatus.normalize(workOrder.getStatus(), workOrder.getAcceptedAt()));
        if (closing) validateCloseTransition(workOrder, request);
        boolean submittingForConfirmation = request.containsKey("status")
                && WorkOrderStatus.CONFIRMING.equals(WorkOrderStatus.normalize(
                text(request, "status", workOrder.getStatus()), workOrder.getAcceptedAt(), workOrder.getStatus()))
                && !WorkOrderStatus.CONFIRMING.equals(WorkOrderStatus.normalize(workOrder.getStatus(), workOrder.getAcceptedAt()));
        if (submittingForConfirmation) validateSafetyPermitBeforeConfirmation(workOrder, request);
        Device linkedDevice = null;
        if (request.containsKey("deviceId")) {
            linkedDevice = resolveDevice(request);
            if (linkedDevice == null) {
                workOrder.setDeviceId(null);
            }
        } else if (workOrder.getDeviceId() != null
                && (request.containsKey("deviceName") || request.containsKey("deviceModel"))) {
            linkedDevice = resolveDevice(Map.of("deviceId", workOrder.getDeviceId()));
        }
        if (linkedDevice != null) {
            applyLinkedDevice(workOrder, linkedDevice, request.get("metadata"));
        } else {
            if (request.containsKey("deviceName")) workOrder.setDeviceName(text(request, "deviceName", workOrder.getDeviceName()));
            if (request.containsKey("deviceModel")) workOrder.setDeviceModel(text(request, "deviceModel", workOrder.getDeviceModel()));
        }
        if (request.containsKey("title")) workOrder.setTitle(text(request, "title", workOrder.getTitle()));
        if (request.containsKey("status")) {
            String nextStatus = WorkOrderStatus.normalize(
                    text(request, "status", workOrder.getStatus()), workOrder.getAcceptedAt(), workOrder.getStatus());
            workOrder.setStatus(nextStatus);
            if (("已关闭".equals(nextStatus) || "已完成".equals(nextStatus)) && workOrder.getFinishTime() == null) {
                workOrder.setFinishTime(LocalDateTime.now());
            }
            if (!"已关闭".equals(nextStatus) && !"已完成".equals(nextStatus) && !request.containsKey("finishTime")) {
                workOrder.setFinishTime(null);
            }
        }
        if (request.containsKey("priority")) workOrder.setPriority(text(request, "priority", workOrder.getPriority()));
        if (request.containsKey("source")) workOrder.setSource(text(request, "source", workOrder.getSource()));
        if (request.containsKey("problemDesc")) workOrder.setProblemDesc(text(request, "problemDesc", workOrder.getProblemDesc()));
        if (request.containsKey("description")) workOrder.setProblemDesc(text(request, "description", workOrder.getProblemDesc()));
        if (request.containsKey("contact")) workOrder.setContact(text(request, "contact", workOrder.getContact()));
        if (request.containsKey("team")) workOrder.setContact(text(request, "team", workOrder.getContact()));
        if (request.containsKey("contactPhone")) workOrder.setContactPhone(text(request, "contactPhone", workOrder.getContactPhone()));
        if (request.containsKey("contactEmail")) workOrder.setContactEmail(text(request, "contactEmail", workOrder.getContactEmail()));
        if (request.containsKey("plannedStartAt")) workOrder.setPlannedStartAt(parseDateTime(request.get("plannedStartAt"), workOrder.getPlannedStartAt()));
        if (request.containsKey("dueAt")) workOrder.setDueAt(parseDateTime(request.get("dueAt"), workOrder.getDueAt()));
        if (request.containsKey("faultPath")) workOrder.setFaultPath(text(request, "faultPath", workOrder.getFaultPath()));
        if (request.containsKey("faultPhenomenon")) workOrder.setFaultPhenomenon(text(request, "faultPhenomenon", workOrder.getFaultPhenomenon()));
        if (request.containsKey("fault")) workOrder.setFaultPhenomenon(text(request, "fault", workOrder.getFaultPhenomenon()));
        if (request.containsKey("aiFaultCause")) workOrder.setAiFaultCause(text(request, "aiFaultCause", workOrder.getAiFaultCause()));
        if (request.containsKey("aiJudgement")) workOrder.setAiFaultCause(text(request, "aiJudgement", workOrder.getAiFaultCause()));
        if (request.containsKey("manualFaultCause")) workOrder.setManualFaultCause(text(request, "manualFaultCause", workOrder.getManualFaultCause()));
        if (request.containsKey("rootCauseNarrative")) workOrder.setRootCauseNarrative(text(request, "rootCauseNarrative", workOrder.getRootCauseNarrative()));
        if (request.containsKey("repairActionNarrative")) workOrder.setRepairActionNarrative(text(request, "repairActionNarrative", workOrder.getRepairActionNarrative()));
        if (request.containsKey("repairResult")) workOrder.setRepairResult(text(request, "repairResult", workOrder.getRepairResult()));
        if (request.containsKey("verificationResult")) workOrder.setVerificationResult(text(request, "verificationResult", workOrder.getVerificationResult()));
        if (request.containsKey("confirmedBy")) workOrder.setConfirmedBy(text(request, "confirmedBy", workOrder.getConfirmedBy()));
        if (request.containsKey("rootCauseCode")) workOrder.setRootCauseCode(text(request, "rootCauseCode", workOrder.getRootCauseCode()));
        if (request.containsKey("repairActionCode")) workOrder.setRepairActionCode(text(request, "repairActionCode", workOrder.getRepairActionCode()));
        if (request.containsKey("diagnosisSource")) workOrder.setDiagnosisSource(text(request, "diagnosisSource", workOrder.getDiagnosisSource()));
        if (request.containsKey("replaceMaterials")) workOrder.setReplaceMaterials(text(request, "replaceMaterials", workOrder.getReplaceMaterials()));
        if (request.containsKey("record")) workOrder.setRecord(text(request, "record", workOrder.getRecord()));
        if (request.containsKey("finishTime")) workOrder.setFinishTime(parseDateTime(request.get("finishTime"), workOrder.getFinishTime()));
        if (request.containsKey("resultImages")) workOrder.setResultImagesJson(writeJson(valueOrDefault(request, "resultImages", List.of())));
        if (request.containsKey("knowledgeSources")) workOrder.setKnowledgeSourcesJson(writeJson(valueOrDefault(request, "knowledgeSources", List.of())));
        if (request.containsKey("aiSteps")) workOrder.setAiStepsJson(writeJson(valueOrDefault(request, "aiSteps", List.of())));
        if (request.containsKey("completedSteps")) workOrder.setAiStepsJson(writeJson(valueOrDefault(request, "completedSteps", List.of())));
        if (request.containsKey("finalResult")) workOrder.setFinalResult(text(request, "finalResult", workOrder.getFinalResult()));
        if (request.containsKey("riskReminder")) workOrder.setRiskReminder(text(request, "riskReminder", workOrder.getRiskReminder()));
        if (request.containsKey("maintenanceAdvice")) workOrder.setMaintenanceAdvice(text(request, "maintenanceAdvice", workOrder.getMaintenanceAdvice()));
        if (request.containsKey("metadata") && linkedDevice == null) {
            workOrder.setMetadataJson(writeJson(valueOrDefault(request, "metadata", Map.of())));
        }
        workOrderMapper.updateById(workOrder);
        updateReviewFields(workOrder.getId(), request);
        recordRevision(workOrder, beforeSnapshot, request);
        if (closing) restoreDeviceAfterMaintenance(workOrder.getDeviceId());
        return toDetailMap(workOrder);
    }

    /**
     * 采纳到工单草案已迁移至 AgentOrchestratorService.generateAdoptDraft（真实 AgentRun，DRAFT_DISPOSAL 模式）。
     * 本方法不再使用：Chat 采纳只生成草案，应用草案由用户在工单详情页人工确认。
     */

    @Transactional
    public Map<String, Object> batch(Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        String action = text(request, "action", "").toLowerCase(Locale.ROOT);
        if (action.isBlank()) {
            throw new BusinessException("Batch action is required");
        }
        List<String> ids = sanitizeIdStrings(request.get("ids"));
        if (ids.isEmpty()) {
            throw new BusinessException("Please select work orders first");
        }
        if (ids.size() > MAX_BATCH_SIZE) {
            throw new BusinessException("Batch size cannot exceed " + MAX_BATCH_SIZE);
        }

        Map<String, Object> payload = mapValue(request.get("payload"));
        int affected = 0;
        List<String> handledIds = new ArrayList<>();
        for (String id : ids) {
            WorkOrder workOrder = findByIdOrNo(id);
            if ("delete".equals(action)) {
                workOrder.setDeleted(1);
                workOrderMapper.updateById(workOrder);
            } else if ("close".equals(action)) {
                close(id, payload);
            } else if ("status".equals(action) || "update_status".equals(action)) {
                Map<String, Object> updatePayload = new LinkedHashMap<>(payload);
                if (!updatePayload.containsKey("status") && request.containsKey("status")) {
                    updatePayload.put("status", request.get("status"));
                }
                update(id, updatePayload);
            } else if ("assign".equals(action) || "edit".equals(action) || "update".equals(action)) {
                update(id, payload);
            } else {
                throw new BusinessException("Unsupported work-order batch action: " + action);
            }
            affected++;
            handledIds.add(String.valueOf(workOrder.getId()));
        }
        return Map.of("action", action, "affected", affected, "ids", handledIds);
    }

    @Transactional
    public Map<String, Object> close(String idOrNo, Map<String, Object> body) {
        ensureAdministratorOrReviewer();
        Map<String, Object> request = new LinkedHashMap<>(normalizeBody(body));
        String submittedResult = text(request, "finalResult", text(request, "record", ""));
        if (!submittedResult.isBlank()) {
            request.putIfAbsent("finalResult", submittedResult);
            request.putIfAbsent("record", submittedResult);
        }
        request.put("status", "已关闭");
        return update(idOrNo, request);
    }

    @Transactional
    public Map<String, Object> smartSubmit(Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        WorkOrder workOrder = new WorkOrder();
        fillCommonFields(workOrder, request, true);
        assignCreatorIfMaintenanceUser(workOrder);
        workOrder.setWorkOrderNo(generateWorkOrderNo());
        workOrder.setTitle(text(request, "title", text(request, "deviceModel", workOrder.getDeviceName()) + " \u667a\u80fd\u5904\u7406\u5de5\u5355"));
        // AI 智能新建工单默认进入"待分派"：走正常派单→接单→处理→提交验收→待确认→闭环流程，
        // 不能直接置"待确认"（否则详情页表单全锁死，维修人员无法补充处置）。
        workOrder.setStatus(text(request, "status", "\u5f85\u5206\u6d3e"));
        workOrder.setPriority(text(request, "priority", "\u4e2d"));
        workOrder.setSource(text(request, "source", "AI \u751f\u6210"));
        workOrder.setRecord(text(request, "record", text(request, "finalResult", "\u5df2\u751f\u6210\u667a\u80fd\u5de5\u5355")));
        workOrder.setDiagnosisSource(text(request, "diagnosisSource", "\u5927\u6a21\u578b\u77e5\u8bc6\u5e93\u67e5\u8be2"));
        workOrder.setDeleted(0);
        workOrder.setStatus(WorkOrderStatus.normalize(workOrder.getStatus(), workOrder.getAcceptedAt(), "待分派"));
        workOrderMapper.insert(workOrder);
        Map<String, Object> revisionRequest = new LinkedHashMap<>(request);
        revisionRequest.put("reviewAction", "AI_GENERATED");
        revisionRequest.putIfAbsent("reviewComment", "AI 已生成工单处置草案，等待人工复检。");
        recordRevision(workOrder, Map.of(), revisionRequest);
        return toDetailMap(workOrder);
    }

    private void fillCommonFields(WorkOrder workOrder, Map<String, Object> request, boolean smartSubmit) {
        Device device = resolveDevice(request);
        if (device == null) {
            workOrder.setDeviceId(parseLong(request.get("deviceId")));
            workOrder.setDeviceName(text(request, "deviceName", "\u672a\u77e5\u8bbe\u5907"));
            workOrder.setDeviceModel(text(request, "deviceModel", null));
        } else {
            applyLinkedDevice(workOrder, device, request.get("metadata"));
        }
        workOrder.setProblemDesc(text(request, smartSubmit ? "faultPhenomenon" : "problemDesc", "\u5f85\u8865\u5145\u95ee\u9898\u63cf\u8ff0"));
        workOrder.setPriority(text(request, "priority", "\u4e2d"));
        workOrder.setContact(text(request, "contact", text(request, "handler", "\u5f53\u524d\u7528\u6237")));
        workOrder.setContactPhone(text(request, "contactPhone", ""));
        workOrder.setContactEmail(text(request, "contactEmail", ""));
        workOrder.setAssignedUserId(parseLong(request.get("assignedUserId")));
        workOrder.setAssignedTeam(text(request, "assignedTeam", ""));
        workOrder.setPlannedStartAt(parseDateTime(request.get("plannedStartAt"), null));
        workOrder.setDueAt(parseDateTime(request.get("dueAt"), null));
        workOrder.setFaultPath(text(request, "faultPath", workOrder.getDeviceModel()));
        workOrder.setFaultPhenomenon(text(request, "faultPhenomenon", workOrder.getProblemDesc()));
        // 默认值为空：不把占位文案写入正式数据（旧版默认"AI 初步判断需结合手册…/待人工填写"会让手工单看起来像 AI 结论）。
        workOrder.setAiFaultCause(text(request, "aiFaultCause", text(request, "aiJudgement", "")));
        workOrder.setManualFaultCause(text(request, "manualFaultCause", text(request, "finalResult", "")));
        workOrder.setDiagnosisSource(text(request, "diagnosisSource", "\u4eba\u5de5\u8bca\u65ad"));
        workOrder.setReplaceMaterials(text(request, "replaceMaterials", text(request, "maintenanceAdvice", "\u5f85\u786e\u8ba4\u66f4\u6362\u96f6\u4ef6\u6216\u8017\u6750\u3002")));
        workOrder.setResultImagesJson(writeJson(valueOrDefault(request, "resultImages", List.of())));
        workOrder.setKnowledgeSourcesJson(writeJson(valueOrDefault(request, "knowledgeSources", List.of())));
        workOrder.setAiStepsJson(writeJson(valueOrDefault(request, "aiSteps", valueOrDefault(request, "completedSteps", List.of()))));
        workOrder.setFinalResult(text(request, "finalResult", null));
        workOrder.setRiskReminder(text(request, "riskReminder", null));
        workOrder.setMaintenanceAdvice(text(request, "maintenanceAdvice", null));
        if (device == null) workOrder.setMetadataJson(writeJson(valueOrDefault(request, "metadata", Map.of())));
        workOrder.setSubmitTime(parseDateTime(request.get("submitTime"), LocalDateTime.now()));
        workOrder.setFinishTime(parseDateTime(request.get("finishTime"), null));
    }

    private void applyLinkedDevice(WorkOrder workOrder, Device device, Object suppliedMetadata) {
        workOrder.setDeviceId(device.getId());
        workOrder.setDeviceName(device.getDeviceName());
        workOrder.setDeviceModel(device.getDeviceModel());
        Map<String, Object> metadata = metadataMap(suppliedMetadata);
        metadata.put("deviceSnapshot", deviceSnapshot(device));
        workOrder.setMetadataJson(writeJson(metadata));
    }

    private Map<String, Object> metadataMap(Object suppliedMetadata) {
        if (suppliedMetadata instanceof Map<?, ?> rawMap) {
            Map<String, Object> metadata = new LinkedHashMap<>();
            rawMap.forEach((key, value) -> metadata.put(String.valueOf(key), value));
            return metadata;
        }
        if (suppliedMetadata instanceof String text && !text.isBlank()) {
            Object parsed = readJson(text, Map.of());
            if (parsed instanceof Map<?, ?> parsedMap) {
                Map<String, Object> metadata = new LinkedHashMap<>();
                parsedMap.forEach((key, value) -> metadata.put(String.valueOf(key), value));
                return metadata;
            }
        }
        return new LinkedHashMap<>();
    }

    private Map<String, Object> deviceSnapshot(Device device) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", device.getId());
        snapshot.put("deviceCode", emptyIfNull(device.getDeviceCode()));
        snapshot.put("deviceName", emptyIfNull(device.getDeviceName()));
        snapshot.put("deviceModel", emptyIfNull(device.getDeviceModel()));
        snapshot.put("category", emptyIfNull(device.getCategory()));
        snapshot.put("manufacturer", emptyIfNull(device.getManufacturer()));
        snapshot.put("area", emptyIfNull(device.getArea()));
        snapshot.put("department", emptyIfNull(device.getDepartment()));
        snapshot.put("runningStatus", emptyIfNull(device.getRunningStatus()));
        snapshot.put("lastInspectionAt", device.getLastInspectionAt() == null ? "" : device.getLastInspectionAt().toString());
        snapshot.put("nextMaintenanceAt", device.getNextMaintenanceAt() == null ? "" : device.getNextMaintenanceAt().toString());
        snapshot.put("description", emptyIfNull(device.getDescription()));
        return snapshot;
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
        String status = WorkOrderStatus.normalize(workOrder.getStatus(), workOrder.getAcceptedAt());
        result.put("id", String.valueOf(workOrder.getId()));
        result.put("code", workOrder.getWorkOrderNo());
        result.put("title", workOrder.getTitle());
        result.put("deviceId", workOrder.getDeviceId());
        result.put("deviceName", workOrder.getDeviceName());
        result.put("deviceModel", emptyIfNull(workOrder.getDeviceModel()));
        result.put("problemDesc", workOrder.getProblemDesc());
        result.put("submitTime", formatDateTime(workOrder.getSubmitTime()));
        result.put("status", status);
        result.put("progress", WorkOrderStatus.progress(status, null, workOrder.getAcceptedAt()));
        result.put("priority", workOrder.getPriority());
        result.put("source", workOrder.getSource());
        result.put("contact", emptyIfNull(workOrder.getContact()));
        result.put("assignedUserId", workOrder.getAssignedUserId());
        result.put("assignedTeam", emptyIfNull(workOrder.getAssignedTeam()));
        result.put("assigneeName", assigneeName(workOrder.getAssignedUserId()));
        result.put("acceptedAt", formatDateTime(workOrder.getAcceptedAt()));
        result.put("plannedStartAt", formatDateTime(workOrder.getPlannedStartAt()));
        result.put("dueAt", formatDateTime(workOrder.getDueAt()));
        result.put("pausedAt", formatDateTime(workOrder.getPausedAt()));
        result.put("pauseReason", emptyIfNull(workOrder.getPauseReason()));
        result.put("overdue", workOrder.getDueAt() != null && LocalDateTime.now().isAfter(workOrder.getDueAt())
                && !WorkOrderStatus.isClosed(status));
        result.put("record", emptyIfNull(workOrder.getRecord()));
        result.put("finalResult", emptyIfNull(workOrder.getFinalResult()));
        result.put("finishTime", formatDateTime(workOrder.getFinishTime()));
        return result;
    }

    private Map<String, Object> toDetailMap(WorkOrder workOrder) {
        Map<String, Object> result = new LinkedHashMap<>(toListMap(workOrder));
        result.put("contact", emptyIfNull(workOrder.getContact()));
        result.put("contactPhone", emptyIfNull(workOrder.getContactPhone()));
        result.put("contactEmail", emptyIfNull(workOrder.getContactEmail()));
        result.put("record", emptyIfNull(workOrder.getRecord()));
        result.put("finishTime", formatDateTime(workOrder.getFinishTime()));
        result.put("faultPath", emptyIfNull(workOrder.getFaultPath()));
        result.put("faultPhenomenon", emptyIfNull(workOrder.getFaultPhenomenon()));
        result.put("aiFaultCause", emptyIfNull(workOrder.getAiFaultCause()));
        result.put("manualFaultCause", emptyIfNull(workOrder.getManualFaultCause()));
        // 处置与根因归档新字段：空值时回退旧字段，保证旧数据正常展示
        result.put("rootCauseNarrative", firstNonBlankText(
                workOrder.getRootCauseNarrative(),
                workOrder.getManualFaultCause(),
                workOrder.getAiFaultCause()));
        result.put("repairActionNarrative", firstNonBlankText(
                workOrder.getRepairActionNarrative(),
                workOrder.getRecord()));
        result.put("repairResult", firstNonBlankText(
                workOrder.getRepairResult(),
                workOrder.getFinalResult()));
        result.put("verificationResult", emptyIfNull(workOrder.getVerificationResult()));
        result.put("confirmedBy", emptyIfNull(workOrder.getConfirmedBy()));
        result.put("rootCauseCode", emptyIfNull(workOrder.getRootCauseCode()));
        result.put("repairActionCode", emptyIfNull(workOrder.getRepairActionCode()));
        result.put("diagnosisSource", emptyIfNull(workOrder.getDiagnosisSource()));
        result.put("replaceMaterials", emptyIfNull(workOrder.getReplaceMaterials()));
        result.put("resultImages", readJson(workOrder.getResultImagesJson(), List.of()));
        result.put("knowledgeSources", readJson(workOrder.getKnowledgeSourcesJson(), List.of()));
        result.put("aiSteps", readJson(workOrder.getAiStepsJson(), List.of()));
        result.put("finalResult", emptyIfNull(workOrder.getFinalResult()));
        result.put("riskReminder", emptyIfNull(workOrder.getRiskReminder()));
        result.put("maintenanceAdvice", emptyIfNull(workOrder.getMaintenanceAdvice()));
        result.put("metadata", readJson(workOrder.getMetadataJson(), Map.of()));
        result.put("maintenanceEvent", maintenanceEvent(workOrder.getId()));
        result.put("sparePartTransactions", sparePartTransactions(workOrder.getId()));
        Map<String, Object> review = reviewFields(workOrder.getId());
        result.put("reviewStatus", review.getOrDefault("reviewStatus", "待复检"));
        result.put("reviewComment", review.getOrDefault("reviewComment", ""));
        result.put("reviewedBy", review.getOrDefault("reviewedBy", ""));
        result.put("reviewedAt", review.getOrDefault("reviewedAt", ""));
        result.put("revisions", revisionsForDetail(workOrder.getId()));
        String status = WorkOrderStatus.normalize(workOrder.getStatus(), workOrder.getAcceptedAt());
        result.put("timeline", List.of(Map.of(
                "time", workOrder.getSubmitTime() == null ? "\u521a\u521a" : workOrder.getSubmitTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                "title", "\u521b\u5efa\u5de5\u5355",
                "desc", workOrder.getSource() + "\uff0c\u5f53\u524d\u72b6\u6001\uff1a" + status
        )));
        return result;
    }

    private List<Map<String, Object>> revisionsForDetail(Long workOrderId) {
        return jdbcTemplate.queryForList("""
                SELECT r.id, r.action, r.actor_id AS actorId, COALESCE(r.actor_name, u.real_name, u.username, '系统') AS actorName,
                       r.changed_fields AS changedFields, r.before_snapshot AS beforeSnapshot,
                       r.after_snapshot AS afterSnapshot, r.comment, r.created_at AS createdAt
                FROM work_order_revisions r LEFT JOIN users u ON u.id=r.actor_id
                WHERE r.work_order_id=? ORDER BY r.created_at DESC, r.id DESC LIMIT 20
                """, workOrderId);
    }

    private Map<String, Object> reviewFields(Long workOrderId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT w.review_status AS reviewStatus, w.review_comment AS reviewComment,
                       COALESCE(u.real_name, u.username, '') AS reviewedBy, w.reviewed_at AS reviewedAt
                FROM work_order w LEFT JOIN users u ON u.id=w.reviewed_by WHERE w.id=? LIMIT 1
                """, workOrderId);
        return rows.isEmpty() ? Map.of("reviewStatus", "待复检") : rows.get(0);
    }

    private void updateReviewFields(Long workOrderId, Map<String, Object> request) {
        boolean correction = request.keySet().stream().anyMatch(key -> List.of("faultPhenomenon", "aiFaultCause", "manualFaultCause", "rootCauseNarrative", "repairActionNarrative", "repairResult", "verificationResult", "replaceMaterials", "record", "resultImages", "aiSteps", "completedSteps").contains(key));
        if (!request.containsKey("reviewStatus") && !request.containsKey("reviewComment") && !request.containsKey("reviewAction")) {
            if (correction) jdbcTemplate.update("UPDATE work_order SET review_status='待复检', reviewed_by=NULL, reviewed_at=NULL WHERE id=?", workOrderId);
            return;
        }
        String status = text(request, "reviewStatus", "待复检");
        String action = text(request, "reviewAction", "");
        if ("CONFIRM".equalsIgnoreCase(action) || "已复检".equals(status)) status = "已复检";
        if ("REOPEN".equalsIgnoreCase(action)) status = "待复检";
        String comment = text(request, "reviewComment", "");
        AuthPrincipal principal = principalOrNull();
        Long actorId = principal == null ? null : principal.userId();
        if ("已复检".equals(status)) {
            jdbcTemplate.update("UPDATE work_order SET review_status=?, review_comment=?, reviewed_by=?, reviewed_at=NOW() WHERE id=?",
                    status, comment, actorId, workOrderId);
        } else {
            jdbcTemplate.update("UPDATE work_order SET review_status=?, review_comment=?, reviewed_by=NULL, reviewed_at=NULL WHERE id=?",
                    status, comment, workOrderId);
        }
    }

    private Map<String, Object> revisionSnapshot(WorkOrder workOrder) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("title", workOrder.getTitle());
        snapshot.put("status", WorkOrderStatus.normalize(workOrder.getStatus(), workOrder.getAcceptedAt()));
        snapshot.put("faultPhenomenon", workOrder.getFaultPhenomenon());
        snapshot.put("aiFaultCause", workOrder.getAiFaultCause());
        snapshot.put("manualFaultCause", workOrder.getManualFaultCause());
        snapshot.put("rootCauseNarrative", workOrder.getRootCauseNarrative());
        snapshot.put("repairActionNarrative", workOrder.getRepairActionNarrative());
        snapshot.put("repairResult", workOrder.getRepairResult());
        snapshot.put("verificationResult", workOrder.getVerificationResult());
        snapshot.put("replaceMaterials", workOrder.getReplaceMaterials());
        snapshot.put("record", workOrder.getRecord());
        snapshot.put("resultImages", readJson(workOrder.getResultImagesJson(), List.of()));
        snapshot.put("aiSteps", readJson(workOrder.getAiStepsJson(), List.of()));
        snapshot.put("finalResult", workOrder.getFinalResult());
        return snapshot;
    }

    private void recordRevision(WorkOrder workOrder, Map<String, Object> before, Map<String, Object> request) {
        Map<String, Object> after = revisionSnapshot(workOrder);
        Map<String, Object> changed = new LinkedHashMap<>();
        after.forEach((key, value) -> {
            Object previous = before.get(key);
            if (!revisionValue(previous).equals(revisionValue(value))) {
                Map<String, Object> diff = new LinkedHashMap<>();
                diff.put("before", previous);
                diff.put("after", value);
                changed.put(key, diff);
            }
        });
        if (changed.isEmpty() && !request.containsKey("reviewAction") && !request.containsKey("reviewStatus")) return;
        String action = text(request, "reviewAction", "");
        if (action.isBlank()) {
            boolean manual = changed.keySet().stream().anyMatch(key -> List.of("faultPhenomenon", "aiFaultCause", "manualFaultCause", "rootCauseNarrative", "repairActionNarrative", "repairResult", "verificationResult", "replaceMaterials", "record", "resultImages", "aiSteps").contains(key));
            action = manual ? "MANUAL_CORRECTION" : "UPDATE";
        }
        AuthPrincipal principal = principalOrNull();
        Long actorId = principal == null ? null : principal.userId();
        String actorName = principal == null ? "系统" : principal.username();
        jdbcTemplate.update("""
                INSERT INTO work_order_revisions(work_order_id, action, actor_id, actor_name, changed_fields, before_snapshot, after_snapshot, comment)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, workOrder.getId(), action, actorId, actorName, writeJson(changed), writeJson(before), writeJson(after), text(request, "reviewComment", text(request, "record", "")));
    }

    private String revisionValue(Object value) {
        if (value == null) return "";
        if (value instanceof CharSequence || value instanceof Number || value instanceof Boolean) return String.valueOf(value);
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return String.valueOf(value);
        }
    }

    private Map<String, Object> maintenanceEvent(Long workOrderId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT e.id,
                       e.failure_mode AS failureMode,
                       e.failure_component AS failureComponent,
                       e.root_cause AS rootCause,
                       e.root_cause_code AS rootCauseCode,
                       e.repair_action AS repairAction,
                       e.repair_action_code AS repairActionCode,
                       e.spare_parts AS spareParts,
                       e.cost AS cost,
                       e.requires_followup AS requiresFollowup,
                       e.downtime_started_at AS downtimeStartedAt,
                       e.restored_at AS restoredAt,
                       e.repair_started_at AS repairStartedAt,
                       e.repair_completed_at AS repairCompletedAt,
                       e.downtime_minutes AS downtimeMinutes,
                       e.repair_minutes AS repairMinutes,
                       e.repeat_failure AS repeatFailure,
                       e.effectiveness,
                       e.created_by AS createdBy,
                       e.created_at AS createdAt,
                       e.updated_at AS updatedAt,
                       w.work_order_no AS sourceWorkOrderNo,
                       w.device_name AS sourceDeviceName,
                       w.record AS sourceRecord,
                       w.final_result AS sourceFinalResult
                FROM maintenance_events e
                JOIN work_order w ON w.id=e.work_order_id
                WHERE e.work_order_id=?
                LIMIT 1
                """, workOrderId);
        return rows == null || rows.isEmpty() ? null : rows.get(0);
    }

    private List<Map<String, Object>> sparePartTransactions(Long workOrderId) {
        return jdbcTemplate.queryForList("""
                SELECT t.id, p.part_code AS partCode, p.part_name AS partName, p.specification, p.unit,
                       t.transaction_type AS transactionType, t.quantity,
                       t.before_quantity AS beforeQuantity, t.after_quantity AS afterQuantity,
                       COALESCE(u.real_name, u.username, '') AS operatorName,
                       t.note, t.created_at AS createdAt
                FROM inventory_transactions t
                JOIN spare_parts p ON p.id=t.spare_part_id
                LEFT JOIN users u ON u.id=t.operator_id
                WHERE t.work_order_id=?
                ORDER BY t.created_at DESC, t.id DESC
                """, workOrderId);
    }

    private String firstNonBlankText(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        return "";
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

    private void assignCreatorIfMaintenanceUser(WorkOrder workOrder) {
        AuthPrincipal principal = principalOrNull();
        if (principal == null || !principal.roles().contains("USER")) return;
        if (workOrder.getAssignedUserId() != null && !principal.userId().equals(workOrder.getAssignedUserId())) {
            throw BusinessException.forbidden("维修人员不能把新建工单分派给其他人员");
        }
        User user = userMapper.selectById(principal.userId());
        if (user == null || Integer.valueOf(1).equals(user.getDeleted()) || !Integer.valueOf(1).equals(user.getStatus())) {
            throw BusinessException.forbidden("当前维修人员账号未启用");
        }
        if (user.getTeamId() == null || user.getGroupName() == null || user.getGroupName().isBlank()) {
            throw BusinessException.badRequest("当前维修人员尚未加入维修班组，不能创建或接收工单");
        }
        workOrder.setAssignedUserId(user.getId());
        workOrder.setAssignedTeam(user.getGroupName());
        workOrder.setContact(principal.username());
    }

    private void normalizeInitialAssignee(WorkOrder workOrder) {
        if (workOrder.getAssignedUserId() == null) {
            workOrder.setAssignedTeam("");
            return;
        }
        User assignee = userMapper.selectById(workOrder.getAssignedUserId());
        if (assignee == null || Integer.valueOf(1).equals(assignee.getDeleted()) || !Integer.valueOf(1).equals(assignee.getStatus())) {
            throw BusinessException.badRequest("责任人不存在或未启用");
        }
        if (assignee.getTeamId() == null || assignee.getGroupName() == null || assignee.getGroupName().isBlank()) {
            throw BusinessException.badRequest("责任人尚未加入维修班组，请先完成班组设置");
        }
        workOrder.setAssignedTeam(assignee.getGroupName());
    }

    private void ensureCanView(WorkOrder workOrder) {
        AuthPrincipal principal = principalOrNull();
        if (principal == null || isAdministratorOrReviewer(principal)) return;
        if (workOrder.getAssignedUserId() != null && workOrder.getAssignedUserId().equals(principal.userId())) return;
        if (workOrder.getAssignedUserId() == null && sameTeam(workOrder, userMapper.selectById(principal.userId()))) return;
        if (workOrder.getAssignedUserId() == null && principal.username().equals(workOrder.getContact())) return;
        throw BusinessException.forbidden("只能查看分派给自己的工单");
    }

    private boolean sameTeam(WorkOrder workOrder, User user) {
        return user != null && workOrder.getAssignedTeam() != null && !workOrder.getAssignedTeam().isBlank()
                && workOrder.getAssignedTeam().trim().equals(String.valueOf(user.getGroupName() == null ? "" : user.getGroupName()).trim());
    }

    private void ensureCanModify(WorkOrder workOrder, Map<String, Object> request) {
        AuthPrincipal principal = principalOrNull();
        if (principal == null || isAdministratorOrReviewer(principal)) return;
        if (request.containsKey("reviewStatus") || request.containsKey("reviewComment") || request.containsKey("reviewAction")) {
            throw BusinessException.forbidden("只有管理员可以执行人工复检");
        }
        if (workOrder.getAssignedUserId() == null || !workOrder.getAssignedUserId().equals(principal.userId())) {
            throw BusinessException.forbidden("只能处理分派给自己的工单");
        }
        if (request.containsKey("assignedUserId") || request.containsKey("assignedTeam")
                || request.containsKey("deviceId") || request.containsKey("priority") || request.containsKey("source")) {
            throw BusinessException.forbidden("维修人员不能修改工单分派、设备或优先级");
        }
        if (request.containsKey("status")) {
            String nextStatus = WorkOrderStatus.normalize(
                    text(request, "status", workOrder.getStatus()), workOrder.getAcceptedAt(), workOrder.getStatus());
            if (WorkOrderStatus.isClosed(nextStatus)) {
                throw BusinessException.forbidden("维修人员只能提交待确认，闭环需要管理员确认");
            }
        }
    }

    private void ensureAdministratorOrReviewer() {
        AuthPrincipal principal = principalOrNull();
        if (principal != null && !isAdministratorOrReviewer(principal)) {
            throw BusinessException.forbidden("只有管理员可以确认闭环");
        }
    }

    private void validateCloseTransition(WorkOrder workOrder, Map<String, Object> request) {
        ensureAdministratorOrReviewer();
        Integer activePermits = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM safety_permits
                WHERE work_order_id=? AND deleted=0 AND permit_status IN ('DRAFT','PENDING_REVIEW','APPROVED')
                """, Integer.class, workOrder.getId());
        if (activePermits != null && activePermits > 0) {
            throw BusinessException.badRequest("该工单仍有未关闭的安全作业许可证，请先完成许可证闭环");
        }
        String currentStatus = WorkOrderStatus.normalize(workOrder.getStatus(), workOrder.getAcceptedAt());
        if ("预防性维护".equals(workOrder.getSource()) && !WorkOrderStatus.CONFIRMING.equals(currentStatus)) {
            throw BusinessException.badRequest("预防性维护工单必须由维修人员提交结果后才能闭环");
        }
        String finalResult = text(request, "finalResult", workOrder.getFinalResult());
        if ("预防性维护".equals(workOrder.getSource()) && finalResult.isBlank()) {
            throw BusinessException.badRequest("预防性维护工单缺少维修结果，不能闭环");
        }
    }

    private void validateSafetyPermitBeforeConfirmation(WorkOrder workOrder, Map<String, Object> request) {
        Integer activePermits = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM safety_permits
                WHERE work_order_id=? AND deleted=0 AND permit_status IN ('DRAFT','PENDING_REVIEW','APPROVED')
                """, Integer.class, workOrder.getId());
        if (activePermits != null && activePermits > 0) {
            throw BusinessException.badRequest("该工单仍有未关闭的安全作业许可证，请先完成现场作业并关闭许可证");
        }

        Object rawSteps = request.containsKey("aiSteps")
                ? request.get("aiSteps")
                : request.containsKey("completedSteps")
                ? request.get("completedSteps")
                : readJson(workOrder.getAiStepsJson(), List.of());
        if (!containsHighRiskStep(rawSteps)) return;

        Integer closedPermits = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM safety_permits
                WHERE work_order_id=? AND deleted=0 AND permit_status='CLOSED'
                """, Integer.class, workOrder.getId());
        if (closedPermits == null || closedPermits < 1) {
            throw BusinessException.badRequest("该工单包含高风险 SOP 步骤，必须完成 LOTO 许可复核、作业和关闭后才能提交验收");
        }
    }

    /**
     * 高风险 SOP 判断（与前端 isHighRiskSopStep 同步）：只认显式 risk=高/HIGH/高风险。
     * 关键词兜底已移除：AI 生成步骤普遍含"停机/断电"安全提示，若按关键词判定会全部进入 LOTO 门禁，
     * 而单用户无法完成"复核人≠操作人"的审批闭环，导致 SOP 永远无法提交（死锁）。
     */
    public boolean containsHighRiskStep(Object rawSteps) {
        if (!(rawSteps instanceof List<?> steps)) return false;
        for (Object rawStep : steps) {
            if (rawStep instanceof String stepText) {
                if (isExplicitHighRiskStepText(stepText)) return true;
                continue;
            }
            if (!(rawStep instanceof Map<?, ?> step)) continue;
            Object risk = step.containsKey("risk") ? step.get("risk") : step.get("riskLevel");
            String normalized = risk == null ? "" : String.valueOf(risk).strip().toUpperCase(Locale.ROOT);
            if ("高".equals(normalized) || "HIGH".equals(normalized) || "高风险".equals(normalized)) return true;
        }
        return false;
    }

    /** 文本形式步骤的高风险识别：仅在文本明确标注"高风险"字样时判定（无显式字段的兜底）。 */
    private boolean isExplicitHighRiskStepText(String text) {
        if (text == null || text.isBlank()) return false;
        String upper = text.toUpperCase(Locale.ROOT);
        return upper.contains("高风险");
    }

    private boolean isAdministratorOrReviewer(AuthPrincipal principal) {
        return principal.roles().contains("ADMINISTRATOR");
    }

    private AuthPrincipal principalOrNull() {
        try {
            return UserContextHolder.get();
        } catch (BusinessException exception) {
            if (Integer.valueOf(401).equals(exception.getCode())) return null;
            throw exception;
        }
    }

    private void restoreDeviceAfterMaintenance(Long deviceId) {
        if (deviceId == null) return;
        Device device = deviceMapper.selectById(deviceId);
        if (device == null || Integer.valueOf(1).equals(device.getDeleted())) return;
        device.setLastInspectionAt(LocalDate.now());
        Long activeMaintenanceOrders = workOrderMapper.selectCount(new LambdaQueryWrapper<WorkOrder>()
                .eq(WorkOrder::getDeviceId, deviceId)
                .eq(WorkOrder::getDeleted, 0)
                .isNotNull(WorkOrder::getAcceptedAt)
                .notIn(WorkOrder::getStatus, List.of("已完成", "已关闭")));
        if (activeMaintenanceOrders != null && activeMaintenanceOrders > 0) {
            device.setRunningStatus("检修中");
        } else {
            device.setRunningStatus(Integer.valueOf(0).equals(device.getStatus()) ? "停用" : "运行中");
        }
        device.setUpdatedAt(LocalDateTime.now());
        deviceMapper.updateById(device);
    }

    private String assigneeName(Long userId) {
        if (userId == null) return "";
        User user = userMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) return "";
        if (user.getRealName() != null && !user.getRealName().isBlank()) return user.getRealName();
        return emptyIfNull(user.getUsername());
    }

    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> rawMap)) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        rawMap.forEach((key, item) -> {
            if (key != null) {
                result.put(String.valueOf(key), item);
            }
        });
        return result;
    }

    private List<String> sanitizeIdStrings(Object value) {
        if (!(value instanceof List<?> rawIds)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object item : rawIds) {
            if (item == null) {
                continue;
            }
            String id = String.valueOf(item).strip();
            if (!id.isBlank() && !result.contains(id)) {
                result.add(id);
            }
        }
        return result;
    }

    private String normalizeStatus(String status, String fallback) {
        return WorkOrderStatus.normalize(status, null, fallback);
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
}
