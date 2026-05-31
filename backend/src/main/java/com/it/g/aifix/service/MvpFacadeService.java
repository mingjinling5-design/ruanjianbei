package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.AiFeedbackStatus;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchRequest;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchResponse;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchResult;
import com.it.g.aifix.dto.response.AuditListItemResponse;
import com.it.g.aifix.entity.AiFeedback;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.Role;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.entity.TaskAlert;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.entity.UserRole;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.AiFeedbackMapper;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.RoleMapper;
import com.it.g.aifix.mapper.SopTemplateMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.UserRoleMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.service.model.LanguageModelService;
import com.it.g.aifix.service.PromptTemplateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MvpFacadeService extends MvpFacadeSupport {
    private static final Logger log = LoggerFactory.getLogger(MvpFacadeService.class);
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MM-dd");

    private final KnowledgeDocumentService knowledgeDocumentService;
    private final RagOrchestratorService ragOrchestratorService;
    private final WorkOrderService workOrderService;
    private final WorkOrderMapper workOrderMapper;
    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final DeviceMapper deviceMapper;
    private final TaskAlertMapper taskAlertMapper;
    private final AiFeedbackMapper aiFeedbackMapper;
    private final UnifiedKnowledgeSearchService unifiedKnowledgeSearchService;
    private final AiFeedbackService aiFeedbackService;
    private final SopTemplateMapper sopTemplateMapper;
    private final UserMapper userMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleMapper roleMapper;
    private final LanguageModelService languageModelService;
    private final ObjectMapper objectMapper;
    private final PromptTemplateService promptTemplateService;

    public MvpFacadeService(
            KnowledgeDocumentService knowledgeDocumentService,
            RagOrchestratorService ragOrchestratorService,
            WorkOrderService workOrderService,
            WorkOrderMapper workOrderMapper,
            KnowledgeDocumentMapper knowledgeDocumentMapper,
            DeviceMapper deviceMapper,
            TaskAlertMapper taskAlertMapper,
            AiFeedbackMapper aiFeedbackMapper,
            UnifiedKnowledgeSearchService unifiedKnowledgeSearchService,
            AiFeedbackService aiFeedbackService,
            SopTemplateMapper sopTemplateMapper,
            UserMapper userMapper,
            UserRoleMapper userRoleMapper,
            RoleMapper roleMapper,
            LanguageModelService languageModelService,
            ObjectMapper objectMapper,
            PromptTemplateService promptTemplateService
    ) {
        this.knowledgeDocumentService = knowledgeDocumentService;
        this.ragOrchestratorService = ragOrchestratorService;
        this.workOrderService = workOrderService;
        this.workOrderMapper = workOrderMapper;
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.deviceMapper = deviceMapper;
        this.taskAlertMapper = taskAlertMapper;
        this.aiFeedbackMapper = aiFeedbackMapper;
        this.unifiedKnowledgeSearchService = unifiedKnowledgeSearchService;
        this.aiFeedbackService = aiFeedbackService;
        this.sopTemplateMapper = sopTemplateMapper;
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
        this.roleMapper = roleMapper;
        this.languageModelService = languageModelService;
        this.objectMapper = objectMapper;
        this.promptTemplateService = promptTemplateService;
    }

    public Map<String, Object> dashboard() {
        // stats
        long pendingWorkOrders = workOrderMapper.selectCount(
                new LambdaQueryWrapper<WorkOrder>()
                        .ne(WorkOrder::getStatus, "已完成")
                        .eq(WorkOrder::getDeleted, 0));
        long totalDocuments = knowledgeDocumentMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeDocument>()
                        .eq(KnowledgeDocument::getDeleted, 0));
        long highRiskDevices = deviceMapper.selectCount(
                new LambdaQueryWrapper<Device>()
                        .eq(Device::getStatus, 1)
                        .eq(Device::getDeleted, 0));

        List<Map<String, String>> stats = List.of(
                Map.of("label", "待处理工单", "value", String.valueOf(pendingWorkOrders), "trend", ""),
                Map.of("label", "知识文档", "value", String.valueOf(totalDocuments), "trend", ""),
                Map.of("label", "平均响应", "value", "0s", "trend", ""),
                Map.of("label", "高风险设备", "value", String.valueOf(highRiskDevices), "trend", ""));

        // todos
        Object todos = auditList("all");

        // bars & days - 最近7天每日工单数
        LocalDate today = LocalDate.now();
        List<String> days = new ArrayList<>();
        List<Integer> bars = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            days.add(date.format(DATE_FORMATTER));
            LocalDateTime dayStart = LocalDateTime.of(date, LocalTime.MIN);
            LocalDateTime dayEnd = LocalDateTime.of(date, LocalTime.MAX);
            Long count = workOrderMapper.selectCount(
                    new LambdaQueryWrapper<WorkOrder>()
                            .ge(WorkOrder::getCreatedAt, dayStart)
                            .le(WorkOrder::getCreatedAt, dayEnd)
                            .eq(WorkOrder::getDeleted, 0));
            bars.add(count.intValue());
        }

        // assets - top 3 devices
        List<Device> topDevices = deviceMapper.selectList(
                new LambdaQueryWrapper<Device>()
                        .eq(Device::getDeleted, 0)
                        .orderByAsc(Device::getId)
                        .last("LIMIT 3"));
        List<Map<String, Object>> assets = topDevices.stream()
                .map(d -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", d.getDeviceName());
                    m.put("site", d.getCategory() != null ? d.getCategory() : "未分配");
                    m.put("health", 80);
                    return m;
                })
                .toList();

        // risks - from recent high-priority work orders or task alerts
        List<Map<String, Object>> risks = new ArrayList<>();
        List<WorkOrder> riskOrders = workOrderMapper.selectList(
                new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getDeleted, 0)
                        .eq(WorkOrder::getPriority, "高")
                        .orderByDesc(WorkOrder::getCreatedAt)
                        .last("LIMIT 2"));
        for (WorkOrder wo : riskOrders) {
            risks.add(Map.of(
                    "level", "high",
                    "levelText", "高",
                    "title", wo.getTitle() != null ? wo.getTitle() : "未知风险",
                    "desc", wo.getProblemDesc() != null ? wo.getProblemDesc() : ""));
        }
        if (risks.isEmpty()) {
            List<TaskAlert> alerts = taskAlertMapper.selectList(
                    new LambdaQueryWrapper<TaskAlert>()
                            .eq(TaskAlert::getDeleted, 0)
                            .eq(TaskAlert::getStatus, "OPEN")
                            .orderByDesc(TaskAlert::getCreatedAt)
                            .last("LIMIT 2"));
            for (TaskAlert alert : alerts) {
                risks.add(Map.of(
                        "level", "high",
                        "levelText", "高",
                        "title", alert.getAlertType() != null ? alert.getAlertType() : "系统告警",
                        "desc", alert.getMessage() != null ? alert.getMessage() : ""));
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("todos", todos);
        result.put("days", days);
        result.put("bars", bars);
        result.put("assets", assets);
        result.put("risks", risks);
        return result;
    }

    public List<Map<String, Object>> workOrders(String status, String keyword) {
        return workOrderService.list(status, keyword);
    }

    public List<Map<String, Object>> myWorkOrders(String status, String keyword) {
        com.it.g.aifix.security.AuthPrincipal principal = com.it.g.aifix.security.UserContextHolder.get();
        String userDisplayName = principal.username();
        return workOrderService.listByUser(userDisplayName, status, keyword);
    }

    public Map<String, Object> workOrderDetail(String id) {
        return workOrderService.detail(id);
    }

    public Map<String, Object> createWorkOrder(Map<String, Object> body) {
        return workOrderService.create(body);
    }

    public Map<String, Object> updateWorkOrder(String id, Map<String, Object> body) {
        return workOrderService.update(id, body);
    }

    public Map<String, Object> closeWorkOrder(String id, Map<String, Object> body) {
        return workOrderService.close(id, body);
    }

    public List<Map<String, String>> equipmentModels() {
        List<Device> devices = deviceMapper.selectList(
                new LambdaQueryWrapper<Device>()
                        .eq(Device::getDeleted, 0)
                        .orderByAsc(Device::getId));
        Set<String> seen = new LinkedHashSet<>();
        List<Map<String, String>> result = new ArrayList<>();
        for (Device d : devices) {
            String code = d.getDeviceCode();
            if (code == null || code.isBlank() || !seen.add(code)) {
                continue;
            }
            result.add(Map.of(
                    "label", d.getDeviceName() != null ? d.getDeviceName() : code,
                    "value", code,
                    "type", d.getCategory() != null ? d.getCategory() : "",
                    "level", "A"));
        }
        return result;
    }

    public List<Map<String, Object>> search(String text, String deviceModel, Integer topK) {
        String keyword = (text == null || text.isBlank()) ? "设备异常" : text;
        int effectiveTopK = (topK == null || topK <= 0) ? 10 : Math.min(topK, 20);
        try {
            UnifiedKnowledgeSearchRequest request = new UnifiedKnowledgeSearchRequest(
                    keyword, "hybrid", null, deviceModel,
                    null, null, null, null, null, null,
                    effectiveTopK, null, null);
            UnifiedKnowledgeSearchResponse response = unifiedKnowledgeSearchService.search(request);
            if (response.results() == null) {
                return List.of();
            }
            return response.results().stream()
                    .map(r -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("title", r.title() != null ? r.title() : "");
                        String snippet = r.snippet() != null ? r.snippet() : "";
                        item.put("desc", snippet.length() > 200 ? snippet.substring(0, 200) : snippet);
                        item.put("tags", List.of());
                        return item;
                    })
                    .toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    public Object chat(Map<String, String> request) {
        request = request == null ? Map.of() : request;
        String question = firstNonBlank(request.get("question"), request.get("prompt"));
        String topic = question == null || question.isBlank() ? "当前设备故障" : question;
        var result = ragOrchestratorService.chat(request.get("conversationId"), topic, parseLong(request.get("deviceId")), parseOptionalBoolean(request.get("useKnowledge")), parseInteger(request.get("topK")), parseInteger(request.get("imageTopK")));
        if (parseBoolean(request.get("returnEvidence")) || parseBoolean(request.get("includeImages"))) {
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("answer", result.answer());
            response.put("images", result.images());
            response.put("retrieval", result.retrieval());
            return response;
        }
        return result.answer();
    }

    public List<Map<String, String>> repairSteps() {
        List<SopTemplate> templates = sopTemplateMapper.selectList(
                new LambdaQueryWrapper<SopTemplate>()
                        .eq(SopTemplate::getDeleted, 0)
                        .eq(SopTemplate::getTemplateStatus, 1)
                        .orderByAsc(SopTemplate::getId));
        if (templates.isEmpty()) {
            return List.of();
        }
        List<Map<String, String>> steps = new ArrayList<>();
        for (SopTemplate template : templates) {
            List<Map<String, Object>> contentSteps = parseContentJson(template.getContentJson());
            if (contentSteps.isEmpty()) {
                Map<String, String> step = new LinkedHashMap<>();
                step.put("title", template.getTitle() != null ? template.getTitle() : "");
                step.put("risk", template.getInspectionLevel() != null ? template.getInspectionLevel() : "中");
                step.put("content", "SOP模板: " + template.getTemplateCode());
                step.put("tip", "");
                steps.add(step);
            } else {
                for (Map<String, Object> cs : contentSteps) {
                    Map<String, String> step = new LinkedHashMap<>();
                    step.put("title", String.valueOf(cs.getOrDefault("title", template.getTitle())));
                    step.put("risk", String.valueOf(cs.getOrDefault("risk", template.getInspectionLevel() != null ? template.getInspectionLevel() : "中")));
                    step.put("content", String.valueOf(cs.getOrDefault("content", "")));
                    step.put("tip", String.valueOf(cs.getOrDefault("tip", "")));
                    steps.add(step);
                }
            }
        }
        return steps;
    }

    public List<Map<String, Object>> generateGuide(Map<String, Object> body) {
        String basis = body == null ? "" : String.valueOf(body.getOrDefault("basis", "设备故障"));
        String deviceModel = body == null ? "" : String.valueOf(body.getOrDefault("deviceModel", ""));

        String prompt = "你是一名工业设备检修专家。请根据以下故障信息，生成标准化维修指南步骤，以JSON数组格式返回。\n" +
                "每步包含字段：title（步骤标题）、risk（风险等级：高/中/低）、content（详细操作内容）、tip（安全提示）。\n" +
                "返回4-6步，只返回JSON数组，不要其他文字。\n\n" +
                "故障描述：" + basis + "\n" +
                "设备型号：" + deviceModel;

        try {
            String llmResult = languageModelService.chat(null, prompt);
            List<Map<String, Object>> steps = parseGuideSteps(llmResult, basis);
            if (!steps.isEmpty()) {
                return steps;
            }
        } catch (Exception e) {
            log.warn("generateGuide LLM调用失败: {}", e.getMessage());
        }

        List<Map<String, Object>> fallback = new ArrayList<>();
        Map<String, Object> step1 = new LinkedHashMap<>();
        step1.put("id", "guide-1");
        step1.put("index", 1);
        step1.put("title", "停机断电");
        step1.put("risk", "高");
        step1.put("content", "先执行停机断电并挂牌上锁。依据：" + basis);
        step1.put("tip", "禁止带电开盖。");
        step1.put("status", "current");
        fallback.add(step1);

        Map<String, Object> step2 = new LinkedHashMap<>();
        step2.put("id", "guide-2");
        step2.put("index", 2);
        step2.put("title", "故障码复核");
        step2.put("risk", "中");
        step2.put("content", "复核报警记录与设备运行参数。");
        step2.put("tip", "保留原始日志。");
        step2.put("status", "locked");
        fallback.add(step2);

        Map<String, Object> step3 = new LinkedHashMap<>();
        step3.put("id", "guide-3");
        step3.put("index", 3);
        step3.put("title", "关键部件检查");
        step3.put("risk", "中");
        step3.put("content", "检查风扇、滤网、轴承和温度传感器。");
        step3.put("tip", "先外观后测量。");
        step3.put("status", "locked");
        fallback.add(step3);

        Map<String, Object> step4 = new LinkedHashMap<>();
        step4.put("id", "guide-4");
        step4.put("index", 4);
        step4.put("title", "试运行归档");
        step4.put("risk", "低");
        step4.put("content", "复位后试运行并记录结果。");
        step4.put("tip", "连续观察不少于 10 分钟。");
        step4.put("status", "locked");
        fallback.add(step4);

        return fallback;
    }

    public Map<String, Object> workOrderSummary(Map<String, Object> body) {
        Map<String, Object> result = new LinkedHashMap<>();
        String deviceName = String.valueOf(body.getOrDefault("deviceName", "未知设备"));
        String deviceModel = String.valueOf(body.getOrDefault("deviceModel", "未知型号"));
        String faultPhenomenon = String.valueOf(body.getOrDefault("faultPhenomenon", "待补充"));
        result.put("deviceName", deviceName);
        result.put("deviceModel", deviceModel);
        result.put("faultPhenomenon", faultPhenomenon);
        result.put("knowledgeSources", body.getOrDefault("knowledgeSources", List.of()));
        result.put("completedSteps", body.getOrDefault("completedSteps", List.of()));

        String prompt = "你是一名工业设备检修专家。请根据以下工单信息，生成维修总结，以JSON格式返回。\n" +
                "包含字段：aiJudgement（AI故障判断）、finalResult（最终处理结果）、riskReminder（风险提醒）、maintenanceAdvice（后续维护建议）。\n" +
                "只返回JSON对象，不要其他文字。\n\n" +
                "设备名称：" + deviceName + "\n" +
                "设备型号：" + deviceModel + "\n" +
                "故障现象：" + faultPhenomenon;

        try {
            String llmResult = languageModelService.chat(null, prompt);
            Map<String, String> parsed = parseSummaryFromLlm(llmResult);
            result.put("aiJudgement", parsed.getOrDefault("aiJudgement", "AI判断待生成"));
            result.put("finalResult", parsed.getOrDefault("finalResult", "已按标准流程完成排查，等待现场复核确认。"));
            result.put("riskReminder", parsed.getOrDefault("riskReminder", "高温与带电环境存在风险，必须确认停机断电和挂牌上锁。"));
            result.put("maintenanceAdvice", parsed.getOrDefault("maintenanceAdvice", "建议后续巡检重点关注风扇、滤网、轴承润滑与温度传感器。"));
        } catch (Exception e) {
            log.warn("workOrderSummary LLM调用失败: {}", e.getMessage());
            result.put("aiJudgement", "AI 生成失败，请人工填写");
            result.put("finalResult", "已按标准流程完成排查，等待现场复核确认。");
            result.put("riskReminder", "高温与带电环境存在风险，必须确认停机断电和挂牌上锁。");
            result.put("maintenanceAdvice", "建议后续巡检重点关注风扇、滤网、轴承润滑与温度传感器。");
        }

        result.put("handler", String.valueOf(body.getOrDefault("handler", "当前用户")));
        result.put("contactPhone", String.valueOf(body.getOrDefault("contactPhone", "")));
        result.put("submitTime", LocalDateTime.now().format(DATE_TIME_FORMATTER));
        result.put("status", "待确认");
        return result;
    }

    public Map<String, Object> smartSubmitWorkOrder(Map<String, Object> body) {
        return workOrderService.smartSubmit(body);
    }

    public Map<String, String> uploadKnowledge(Map<String, Object> body) {
        String title = String.valueOf(body.getOrDefault("title", "新知识文档"));
        String sourceType = String.valueOf(body.getOrDefault("type", "PDF"));
        KnowledgeDocument document = knowledgeDocumentService.createPendingTextDocument(title, sourceType, null, null, null, null);
        return Map.of("id", String.valueOf(document.getId()), "title", document.getTitle(), "device", "通用设备", "type", document.getSourceType(), "status", "待审核");
    }

    public Map<String, String> uploadCase(Map<String, Object> body) {
        String title = String.valueOf(body.getOrDefault("title", "现场检修案例"));
        String description = String.valueOf(body.getOrDefault("description", ""));
        KnowledgeDocument document = knowledgeDocumentService.createPendingTextDocument(title, "CASE", null, null, description, null);
        Map<String, String> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(document.getId()));
        result.put("title", document.getTitle());
        result.put("type", "案例");
        result.put("submitter", "维修人员");
        result.put("time", LocalDateTime.now().format(DATE_TIME_FORMATTER));
        result.put("status", "待审核");
        return result;
    }

    public Map<String, String> submitFeedback(String id, Map<String, Object> body) {
        Long feedbackId = parseLong(id);
        if (feedbackId == null) {
            throw BusinessException.badRequest("反馈ID无效");
        }
        AiFeedback feedback = aiFeedbackService.updateFeedback(feedbackId, body);
        return Map.of("id", String.valueOf(feedback.getId()), "status", AiFeedbackStatus.labelOf(feedback.getFeedbackStatus()));
    }

    public List<AuditListItemResponse> auditList(String type) {
        return knowledgeDocumentService.listPendingForAudit(type);
    }

    public Map<String, String> approveAudit(Long id, String remark) {
        KnowledgeDocument document = knowledgeDocumentService.approve(id, remark);
        return Map.of("id", String.valueOf(document.getId()), "status", "已通过");
    }

    public Map<String, String> rejectAudit(Long id, String reason, String remark) {
        String finalReason = reason == null || reason.isBlank() ? "未通过审核" : reason.strip();
        KnowledgeDocument document = knowledgeDocumentService.reject(id, finalReason, remark);
        return Map.of("id", String.valueOf(document.getId()), "status", "已驳回");
    }

    public List<Map<String, String>> feedbackList() {
        List<AiFeedback> feedbacks = aiFeedbackMapper.selectList(
                new LambdaQueryWrapper<AiFeedback>()
                        .eq(AiFeedback::getDeleted, 0)
                        .orderByDesc(AiFeedback::getCreatedAt));
        List<Map<String, String>> result = new ArrayList<>();
        for (AiFeedback fb : feedbacks) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(fb.getId()));
            item.put("question", fb.getQuestionText() != null ? fb.getQuestionText() : "");
            item.put("answer", fb.getOriginalAnswer() != null ? fb.getOriginalAnswer() : "");
            item.put("fixed", fb.getCorrectedAnswer() != null ? fb.getCorrectedAnswer() : "");
            item.put("feedbackType", fb.getFeedbackType() != null ? fb.getFeedbackType() : "OTHER");
            item.put("severity", fb.getSeverity() != null ? fb.getSeverity() : "MEDIUM");
            item.put("status", AiFeedbackStatus.labelOf(fb.getFeedbackStatus()));
            result.add(item);
        }
        return result;
    }

    public List<Map<String, String>> users() {
        List<User> userList = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .eq(User::getDeleted, 0)
                        .orderByAsc(User::getId));
        List<Map<String, String>> result = new ArrayList<>();
        for (User user : userList) {
            List<UserRole> userRoles = userRoleMapper.selectList(
                    new LambdaQueryWrapper<UserRole>()
                            .eq(UserRole::getUserId, user.getId()));
            StringBuilder roleNames = new StringBuilder();
            for (UserRole ur : userRoles) {
                Role role = roleMapper.selectById(ur.getRoleId());
                if (role != null) {
                    if (roleNames.length() > 0) {
                        roleNames.append(", ");
                    }
                    roleNames.append(role.getRoleName());
                }
            }
            Map<String, String> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(user.getId()));
            item.put("name", user.getRealName() != null ? user.getRealName() : user.getUsername());
            item.put("role", roleNames.length() > 0 ? roleNames.toString() : "未分配");
            item.put("status", Integer.valueOf(1).equals(user.getStatus()) ? "启用" : "停用");
            result.add(item);
        }
        return result;
    }

    // ──────────── private helpers ────────────

    private List<Map<String, Object>> parseContentJson(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(contentJson, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            log.debug("SOP contentJson解析失败: {}", e.getMessage());
            return List.of();
        }
    }

    private List<Map<String, Object>> parseGuideSteps(String llmResult, String basis) {
        if (llmResult == null || llmResult.isBlank()) {
            return List.of();
        }
        try {
            String json = extractJsonArray(llmResult);
            List<Map<String, Object>> rawSteps = objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
            List<Map<String, Object>> steps = new ArrayList<>();
            for (int i = 0; i < rawSteps.size(); i++) {
                Map<String, Object> raw = rawSteps.get(i);
                Map<String, Object> step = new LinkedHashMap<>();
                step.put("id", "guide-" + (i + 1));
                step.put("index", i + 1);
                step.put("title", String.valueOf(raw.getOrDefault("title", "步骤" + (i + 1))));
                step.put("risk", String.valueOf(raw.getOrDefault("risk", "中")));
                step.put("content", String.valueOf(raw.getOrDefault("content", "")));
                step.put("tip", String.valueOf(raw.getOrDefault("tip", "")));
                step.put("status", i == 0 ? "current" : "locked");
                steps.add(step);
            }
            return steps;
        } catch (Exception e) {
            log.debug("generateGuide LLM结果解析失败: {}", e.getMessage());
            return List.of();
        }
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
            log.debug("workOrderSummary LLM结果解析失败: {}", e.getMessage());
        }
        return result;
    }

    private String extractJsonArray(String text) {
        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }

    private String extractJsonObject(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }
}
