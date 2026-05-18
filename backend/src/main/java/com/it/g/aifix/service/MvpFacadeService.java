package com.it.g.aifix.service;

import com.it.g.aifix.dto.response.AuditListItemResponse;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.service.model.LanguageModelService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MvpFacadeService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final KnowledgeDocumentService knowledgeDocumentService;
    private final LanguageModelService languageModelService;

    public MvpFacadeService(
            KnowledgeDocumentService knowledgeDocumentService,
            LanguageModelService languageModelService
    ) {
        this.knowledgeDocumentService = knowledgeDocumentService;
        this.languageModelService = languageModelService;
    }

    public Map<String, Object> dashboard() {
        return Map.ofEntries(
                Map.entry("stats", List.of(
                        Map.of("label", "待处理工单", "value", "18", "trend", "+4"),
                        Map.of("label", "知识文档", "value", "126", "trend", "+12"),
                        Map.of("label", "平均响应", "value", "2.8s", "trend", "-18%"),
                        Map.of("label", "高风险设备", "value", "3", "trend", "-1")
                )),
                Map.entry("todos", auditList("all")),
                Map.entry("days", List.of("周一", "周二", "周三", "周四", "周五", "周六", "周日")),
                Map.entry("bars", List.of(12, 18, 15, 22, 26, 19, 24)),
                Map.entry("assets", List.of(
                        Map.of("name", "DX-2025 电机控制柜", "site", "东线一号", "health", 88),
                        Map.of("name", "RB-410 机器人关节", "site", "总装车间", "health", 76),
                        Map.of("name", "VF-800 变频器", "site", "能源站", "health", 69)
                )),
                Map.entry("risks", List.of(
                        Map.of("level", "high", "levelText", "高", "title", "变频器温升异常", "desc", "建议复核负载与散热通道。"),
                        Map.of("level", "mid", "levelText", "中", "title", "轴承润滑周期临近", "desc", "48 小时内完成点检。")
                ))
        );
    }

    public List<Map<String, Object>> workOrders(String status, String keyword) {
        List<Map<String, Object>> rows = List.of(
                Map.of(
                        "id", "wo-001",
                        "code", "WO-20260516-001",
                        "title", "DX-2025 控制柜 E03 温升异常",
                        "deviceName", "DX-2025 电机控制柜",
                        "problemDesc", "运行后温升异常，面板报警 E03，风扇有异响。",
                        "submitTime", "2026-05-16 09:20:00",
                        "status", "处理中",
                        "priority", "高",
                        "source", "AI 生成"
                ),
                Map.of(
                        "id", "wo-002",
                        "code", "WO-20260515-014",
                        "title", "GX-420 高压泵站底部渗漏",
                        "deviceName", "GX-420 高压泵站",
                        "problemDesc", "泵体底部有油迹，压力曲线波动。",
                        "submitTime", "2026-05-15 16:35:00",
                        "status", "待确认",
                        "priority", "中",
                        "source", "人工创建"
                ),
                Map.of(
                        "id", "wo-003",
                        "code", "WO-20260513-009",
                        "title", "LS-800 传感模块信号漂移",
                        "deviceName", "LS-800 传感器模块",
                        "problemDesc", "冷链区域传感读数偏移，需要重新标定。",
                        "submitTime", "2026-05-13 11:05:00",
                        "status", "已关闭",
                        "priority", "低",
                        "source", "人工创建"
                )
        );

        return rows.stream()
                .filter(item -> status == null || status.isBlank() || "全部".equals(status) || status.equals(item.get("status")))
                .filter(item -> keyword == null || keyword.isBlank()
                        || String.join("",
                        String.valueOf(item.get("code")),
                        String.valueOf(item.get("title")),
                        String.valueOf(item.get("deviceName")),
                        String.valueOf(item.get("problemDesc")),
                        String.valueOf(item.get("submitTime"))).contains(keyword))
                .toList();
    }

    public Map<String, Object> workOrderDetail(String id) {
        return new LinkedHashMap<>(Map.ofEntries(
                Map.entry("id", id),
                Map.entry("code", "WO-20260516-001"),
                Map.entry("title", "DX-2025 控制柜 E03 温升异常"),
                Map.entry("deviceName", "DX-2025 电机控制柜"),
                Map.entry("problemDesc", "运行后温升异常，面板报警 E03，风扇有异响。"),
                Map.entry("submitTime", "2026-05-16 09:20:00"),
                Map.entry("status", "处理中"),
                Map.entry("priority", "高"),
                Map.entry("source", "AI 生成"),
                Map.entry("contact", "张工"),
                Map.entry("contactPhone", "13800001111"),
                Map.entry("contactEmail", "zhang@example.com"),
                Map.entry("record", "现场已停机断电，等待拆检散热风扇与轴承。"),
                Map.entry("finishTime", ""),
                Map.entry("faultPath", "动力车间 / 3 号线 / 控制柜"),
                Map.entry("faultPhenomenon", "E03 报警、温升异常、风扇异响。"),
                Map.entry("aiFaultCause", "疑似散热不良、轴承润滑不足或温度传感器漂移。"),
                Map.entry("manualFaultCause", "待人工复核确认。"),
                Map.entry("diagnosisSource", "大模型知识库查询"),
                Map.entry("replaceMaterials", "待确认是否更换风扇与润滑脂。"),
                Map.entry("resultImages", List.of("现场照片-控制柜.jpg", "报警日志.csv")),
                Map.entry("timeline", List.of(
                        Map.of("time", "09:20", "title", "创建工单", "desc", "由智能对话自动生成"),
                        Map.of("time", "09:35", "title", "补充诊断", "desc", "匹配控制柜手册与经验案例"),
                        Map.of("time", "10:10", "title", "进入处理", "desc", "维修人员开始现场复核")
                ))
        ));
    }

    public Map<String, Object> createWorkOrder(Map<String, Object> body) {
        String deviceName = String.valueOf(body.getOrDefault("deviceName", "未知设备"));
        String problemDesc = String.valueOf(body.getOrDefault("problemDesc", "待补充问题描述"));
        String priority = String.valueOf(body.getOrDefault("priority", "中"));
        String contact = String.valueOf(body.getOrDefault("contact", "当前用户"));
        String contactPhone = String.valueOf(body.getOrDefault("contactPhone", ""));
        String contactEmail = String.valueOf(body.getOrDefault("contactEmail", ""));
        String source = String.valueOf(body.getOrDefault("source", "人工创建"));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", UUID.randomUUID().toString());
        result.put("code", "WO-" + System.currentTimeMillis());
        result.put("title", deviceName + " 故障工单");
        result.put("deviceName", deviceName);
        result.put("problemDesc", problemDesc);
        result.put("submitTime", LocalDateTime.now().format(DATE_TIME_FORMATTER));
        result.put("status", "处理中");
        result.put("priority", priority);
        result.put("source", source);
        result.put("contact", contact);
        result.put("contactPhone", contactPhone);
        result.put("contactEmail", contactEmail);
        result.put("record", "新建工单，等待处理。");
        result.put("finishTime", "");
        result.put("faultPath", "待补充故障路径");
        result.put("faultPhenomenon", problemDesc);
        result.put("aiFaultCause", "AI 初步判断需结合设备手册与现场继续分析。");
        result.put("manualFaultCause", "待人工填写。");
        result.put("diagnosisSource", "人工诊断");
        result.put("replaceMaterials", "待确认更换零件或耗材。");
        result.put("resultImages", List.of());
        result.put("timeline", List.of(
                Map.of("time", "刚刚", "title", "创建工单", "desc", source + "，等待处理。")
        ));
        return result;
    }

    public List<Map<String, String>> equipmentModels() {
        return List.of(
                Map.of("label", "DX-2025 电机控制柜", "value", "DX-2025", "type", "电气控制柜", "level", "A"),
                Map.of("label", "RB-410 机器人关节", "value", "RB-410", "type", "工业机器人", "level", "B"),
                Map.of("label", "VF-800 变频器", "value", "VF-800", "type", "电气传动", "level", "A")
        );
    }

    public List<Map<String, Object>> search(String text) {
        String keyword = text == null || text.isBlank() ? "设备异常" : text;
        return List.of(
                Map.of(
                        "title", "DX-2025 控制柜 E03 报警排查",
                        "desc", "与“" + keyword + "”相关：优先检查温度传感器、风扇和负载波动。",
                        "tags", List.of("控制柜", "E03", "温升")
                ),
                Map.of(
                        "title", "VF-800 变频器过载处理流程",
                        "desc", "断电挂牌后检查负载端、散热通道和参数设置。",
                        "tags", List.of("变频器", "过载", "安全")
                )
        );
    }

    public String chat(String question) {
        String topic = question == null || question.isBlank() ? "当前设备故障" : question;
        return languageModelService.chat("mvp-chat", topic);
    }

    public List<Map<String, String>> repairSteps() {
        return List.of(
                Map.of("title", "安全隔离", "risk", "高", "content", "确认停机、断电、挂牌并释放残余能量。", "tip", "双人复核隔离状态。"),
                Map.of("title", "现象确认", "risk", "中", "content", "记录报警码、温度、振动和现场照片。", "tip", "保留原始证据。"),
                Map.of("title", "部件排查", "risk", "中", "content", "按电源、控制、执行机构顺序检查。", "tip", "先外观后测量。"),
                Map.of("title", "复位试运行", "risk", "低", "content", "完成复装后低负载试运行并记录结果。", "tip", "观察不少于 10 分钟。")
        );
    }

    public List<Map<String, Object>> generateGuide(Map<String, Object> body) {
        String basis = body == null ? "" : String.valueOf(body.getOrDefault("basis", "设备故障"));
        return List.of(
                Map.of("id", "guide-1", "index", 1, "title", "停机断电", "risk", "高", "content", "先执行停机断电并挂牌上锁。依据：" + basis, "tip", "禁止带电开盖。", "status", "current"),
                Map.of("id", "guide-2", "index", 2, "title", "故障码复核", "risk", "中", "content", "复核报警记录与设备运行参数。", "tip", "保留原始日志。", "status", "locked"),
                Map.of("id", "guide-3", "index", 3, "title", "关键部件检查", "risk", "中", "content", "检查风扇、滤网、轴承和温度传感器。", "tip", "先外观后测量。", "status", "locked"),
                Map.of("id", "guide-4", "index", 4, "title", "试运行归档", "risk", "低", "content", "复位后试运行并记录结果。", "tip", "连续观察不少于 10 分钟。", "status", "locked")
        );
    }

    public Map<String, Object> workOrderSummary(Map<String, Object> body) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deviceName", String.valueOf(body.getOrDefault("deviceName", "未知设备")));
        result.put("deviceModel", String.valueOf(body.getOrDefault("deviceModel", "未知型号")));
        result.put("faultPhenomenon", String.valueOf(body.getOrDefault("faultPhenomenon", "待补充")));
        result.put("aiJudgement", String.valueOf(body.getOrDefault("aiJudgement", "AI 判断待生成")));
        result.put("knowledgeSources", body.getOrDefault("knowledgeSources", List.of()));
        result.put("completedSteps", body.getOrDefault("completedSteps", List.of()));
        result.put("finalResult", String.valueOf(body.getOrDefault("finalResult", "已按标准流程完成排查，等待现场复核确认。")));
        result.put("riskReminder", String.valueOf(body.getOrDefault("riskReminder", "高温与带电环境存在风险，必须确认停机断电和挂牌上锁。")));
        result.put("maintenanceAdvice", String.valueOf(body.getOrDefault("maintenanceAdvice", "建议后续巡检重点关注风扇、滤网、轴承润滑与温度传感器。")));
        result.put("handler", String.valueOf(body.getOrDefault("handler", "当前用户")));
        result.put("contactPhone", String.valueOf(body.getOrDefault("contactPhone", "")));
        result.put("submitTime", LocalDateTime.now().format(DATE_TIME_FORMATTER));
        result.put("status", "待确认");
        return result;
    }

    public Map<String, Object> smartSubmitWorkOrder(Map<String, Object> body) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", UUID.randomUUID().toString());
        result.put("code", "WO-" + System.currentTimeMillis());
        result.put("title", String.valueOf(body.getOrDefault("deviceModel", body.getOrDefault("deviceName", "未知设备"))) + " 智能处理工单");
        result.put("deviceName", String.valueOf(body.getOrDefault("deviceName", "未知设备")));
        result.put("problemDesc", String.valueOf(body.getOrDefault("faultPhenomenon", "待补充")));
        result.put("submitTime", String.valueOf(body.getOrDefault("submitTime", LocalDateTime.now().format(DATE_TIME_FORMATTER))));
        result.put("status", String.valueOf(body.getOrDefault("status", "待确认")));
        result.put("priority", "中");
        result.put("source", "AI 生成");
        result.put("contact", String.valueOf(body.getOrDefault("handler", "当前用户")));
        result.put("contactPhone", String.valueOf(body.getOrDefault("contactPhone", "")));
        result.put("contactEmail", "");
        result.put("record", String.valueOf(body.getOrDefault("finalResult", "已生成智能工单")));
        result.put("finishTime", "");
        result.put("faultPath", String.valueOf(body.getOrDefault("deviceModel", "")));
        result.put("faultPhenomenon", String.valueOf(body.getOrDefault("faultPhenomenon", "")));
        result.put("aiFaultCause", String.valueOf(body.getOrDefault("aiJudgement", "")));
        result.put("manualFaultCause", String.valueOf(body.getOrDefault("finalResult", "")));
        result.put("diagnosisSource", "大模型知识库查询");
        result.put("replaceMaterials", String.valueOf(body.getOrDefault("maintenanceAdvice", "")));
        result.put("resultImages", body.getOrDefault("knowledgeSources", List.of()));
        result.put("timeline", List.of(
                Map.of("time", "刚刚", "title", "智能提交", "desc", "已根据处理总结提交工单")
        ));
        return result;
    }

    public Map<String, String> uploadKnowledge() {
        return Map.of("id", "K-NEW", "title", "新知识文档", "device", "通用设备", "type", "PDF", "status", "待审核");
    }

    public Map<String, String> uploadCase() {
        return Map.of("id", "A-NEW", "title", "现场检修案例", "type", "案例", "submitter", "维修人员", "time", "刚刚", "status", "待审核");
    }

    public List<AuditListItemResponse> auditList(String type) {
        return knowledgeDocumentService.listPendingForAudit(type);
    }

    public Map<String, String> approveAudit(Long id, String remark) {
        KnowledgeDocument document = knowledgeDocumentService.approve(id, remark);
        return Map.of(
                "id", String.valueOf(document.getId()),
                "status", "已通过"
        );
    }

    public Map<String, String> rejectAudit(Long id, String reason, String remark) {
        String finalReason = reason == null || reason.isBlank() ? "未通过审核" : reason.strip();
        KnowledgeDocument document = knowledgeDocumentService.reject(id, finalReason, remark);
        return Map.of(
                "id", String.valueOf(document.getId()),
                "status", "已驳回"
        );
    }

    public List<Map<String, String>> feedbackList() {
        return List.of(
                Map.of("id", "F-001", "question", "控制柜 E03 如何处理？", "answer", "检查温度传感器与散热。", "fixed", "先断电挂牌，再检查温度传感器、风扇、负载与端子。"),
                Map.of("id", "F-002", "question", "变频器过载报警？", "answer", "降低负载。", "fixed", "确认负载曲线、参数设置和散热风道后再复位。")
        );
    }

    public List<Map<String, String>> users() {
        return List.of(
                Map.of("id", "1", "name", "张工", "role", "维修人员", "status", "启用"),
                Map.of("id", "2", "name", "李工", "role", "审核员", "status", "启用"),
                Map.of("id", "3", "name", "管理员", "role", "管理员", "status", "启用")
        );
    }
}
