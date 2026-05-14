package com.it.g.aifix.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class MvpFacadeService {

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
        return "已收到问题：" + topic + "。建议先执行断电挂牌，查看设备报警码与最近一次检修记录，再检查散热、负载和连接端子。";
    }

    public List<Map<String, String>> repairSteps() {
        return List.of(
                Map.of("title", "安全隔离", "risk", "高", "content", "确认停机、断电、挂牌并释放残余能量。", "tip", "双人复核隔离状态。"),
                Map.of("title", "现象确认", "risk", "中", "content", "记录报警码、温度、振动和现场照片。", "tip", "保留原始证据。"),
                Map.of("title", "部件排查", "risk", "中", "content", "按电源、控制、执行机构顺序检查。", "tip", "先外观后测量。"),
                Map.of("title", "复位试运行", "risk", "低", "content", "完成复装后低负载试运行并记录结果。", "tip", "观察不少于 10 分钟。")
        );
    }

    public List<Map<String, String>> knowledgeList(String keyword) {
        return List.of(
                Map.of("id", "K-001", "title", "DX-2025 控制柜维护手册", "device", "DX-2025", "type", "PDF", "status", "已入库"),
                Map.of("id", "K-002", "title", "VF-800 变频器故障案例", "device", "VF-800", "type", "案例", "status", "待审核")
        );
    }

    public Map<String, String> uploadKnowledge() {
        return Map.of("id", "K-NEW", "title", "新知识文档", "device", "通用设备", "type", "PDF", "status", "待审核");
    }

    public Map<String, String> uploadCase() {
        return Map.of("id", "A-NEW", "title", "现场检修案例", "type", "案例", "submitter", "维修人员", "time", "刚刚", "status", "待审核");
    }

    public List<Map<String, String>> auditList(String type) {
        return List.of(
                Map.of("id", "A-001", "title", "VF-800 变频器过载案例", "type", "案例", "submitter", "张工", "time", "09:30", "status", "待审核"),
                Map.of("id", "A-002", "title", "DX-2025 控制柜手册", "type", "文档", "submitter", "李工", "time", "昨天", "status", "待审核")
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
