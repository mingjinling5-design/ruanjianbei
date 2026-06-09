package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.CreateDeviceRequest;
import com.it.g.aifix.dto.DeviceBatchRequest;
import com.it.g.aifix.dto.response.DeviceListItemResponse;
import com.it.g.aifix.dto.response.DeviceStatisticsResponse;
import com.it.g.aifix.dto.response.PageResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class DeviceService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_BATCH_SIZE = 500;
    private static final long MAX_ATTACHMENT_BYTES = 20L * 1024L * 1024L;
    private static final Set<String> ATTACHMENT_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp", ".pdf", ".doc", ".docx", ".xls", ".xlsx", ".txt", ".md"
    );

    private final DeviceMapper deviceMapper;
    private final FileStorageService fileStorageService;

    public DeviceService(DeviceMapper deviceMapper, FileStorageService fileStorageService) {
        this.deviceMapper = deviceMapper;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public Device create(CreateDeviceRequest request) {
        String code = required(request.deviceCode(), "设备编号不能为空");
        String name = required(request.deviceName(), "设备名称不能为空");
        String type = required(request.category(), "设备类型不能为空");
        String area = required(firstText(request.area(), request.manufacturer()), "所属区域不能为空");
        ensureUniqueCode(code, null);

        Device device = new Device();
        device.setDeviceCode(code);
        device.setDeviceName(name);
        device.setDeviceModel(text(request.deviceModel(), "--"));
        device.setCategory(type);
        device.setManufacturer(text(request.manufacturer(), area));
        device.setArea(area);
        device.setDepartment(text(request.department(), ""));
        device.setRunningStatus(normalizeRunningStatus(request.runningStatus(), 1));
        device.setLastInspectionAt(parseDate(request.lastInspectionAt(), "最近检修日期格式应为 yyyy-MM-dd"));
        device.setNextMaintenanceAt(parseDate(request.nextMaintenanceAt(), "下次保养日期格式应为 yyyy-MM-dd"));
        device.setDescription(text(request.description(), ""));
        device.setStatus(deviceStatusFromRunning(device.getRunningStatus()));
        device.setDeleted(0);
        deviceMapper.insert(device);
        return device;
    }

    public List<DeviceListItemResponse> list(String keyword) {
        return listPage(queryParams(keyword, null, null, null, null, null, null, null, null, 1, MAX_PAGE_SIZE))
                .records();
    }

    public PageResponse<DeviceListItemResponse> listPage(Map<String, Object> params) {
        int page = positiveInt(params.get("page"), 1, 1, 100_000);
        int pageSize = positiveInt(params.get("pageSize"), 10, 1, MAX_PAGE_SIZE);
        LambdaQueryWrapper<Device> countWrapper = buildQuery(params);
        long total = deviceMapper.selectCount(countWrapper);
        LambdaQueryWrapper<Device> dataWrapper = buildQuery(params)
                .orderByDesc(Device::getId)
                .last("LIMIT " + ((page - 1) * pageSize) + "," + pageSize);
        List<DeviceListItemResponse> records = deviceMapper.selectList(dataWrapper).stream()
                .map(this::toListItem)
                .toList();
        return PageResponse.of(records, total, page, pageSize);
    }

    public Device getById(Long id) {
        Device device = deviceMapper.selectById(id);
        if (device == null || Integer.valueOf(1).equals(device.getDeleted())) {
            throw new BusinessException("设备不存在");
        }
        return device;
    }

    @Transactional
    public Device update(Long id, Map<String, Object> body) {
        Device device = getById(id);
        applyUpdates(device, body == null ? Map.of() : body, false);
        device.setUpdatedAt(LocalDateTime.now());
        deviceMapper.updateById(device);
        return device;
    }

    @Transactional
    public Map<String, Object> delete(Long id) {
        Device device = getById(id);
        device.setDeleted(1);
        device.setUpdatedAt(LocalDateTime.now());
        deviceMapper.updateById(device);
        return Map.of("id", id, "deleted", true);
    }

    @Transactional
    public Map<String, Object> batch(DeviceBatchRequest request) {
        if (request == null || request.action() == null || request.action().isBlank()) {
            throw new BusinessException("批量操作类型不能为空");
        }
        List<Long> ids = sanitizeIds(request.ids());
        if (ids.isEmpty()) throw new BusinessException("请选择要操作的设备");
        if (ids.size() > MAX_BATCH_SIZE) throw new BusinessException("单次批量操作不能超过 " + MAX_BATCH_SIZE + " 台设备");

        String action = request.action().trim().toLowerCase(Locale.ROOT);
        int affected = 0;
        for (Long id : ids) {
            Device device = getById(id);
            if ("delete".equals(action)) {
                device.setDeleted(1);
            } else if ("status".equals(action) || "update_status".equals(action)) {
                String status = normalizeRunningStatus(value(request.payload(), "runningStatus", "status"), device.getStatus());
                device.setRunningStatus(status);
                device.setStatus(deviceStatusFromRunning(status));
            } else if ("edit".equals(action) || "update".equals(action)) {
                applyUpdates(device, request.payload() == null ? Map.of() : request.payload(), true);
            } else {
                throw new BusinessException("不支持的批量操作：" + request.action());
            }
            device.setUpdatedAt(LocalDateTime.now());
            affected += deviceMapper.updateById(device);
        }
        return Map.of("action", action, "affected", affected, "ids", ids);
    }

    public DeviceStatisticsResponse statistics(Map<String, Object> params) {
        List<DeviceListItemResponse> rows = deviceMapper.selectList(buildQuery(params)).stream()
                .map(this::toListItem)
                .toList();
        long total = rows.size();
        long running = rows.stream().filter(row -> "运行中".equals(row.runningStatus())).count();
        long repairing = rows.stream().filter(row -> "检修中".equals(row.runningStatus())).count();
        long abnormal = rows.stream().filter(row -> "异常".equals(row.runningStatus()) || "停用".equals(row.runningStatus())).count();
        long due = rows.stream().filter(row -> maintenanceDays(row.nextMaintenanceAt()) >= 0 && maintenanceDays(row.nextMaintenanceAt()) <= 15).count();

        Map<String, Long> cards = new LinkedHashMap<>();
        cards.put("total", total);
        cards.put("running", running);
        cards.put("repairing", repairing);
        cards.put("abnormalOrStopped", abnormal);
        cards.put("maintenanceDue", due);

        return new DeviceStatisticsResponse(
                cards,
                List.of(
                        stat("运行中", running),
                        stat("检修中", repairing),
                        stat("异常/停用", abnormal)
                ),
                grouped(rows, DeviceListItemResponse::type),
                List.of(
                        stat("0-7天", rows.stream().filter(row -> betweenMaintenance(row.nextMaintenanceAt(), 0, 7)).count()),
                        stat("8-15天", rows.stream().filter(row -> betweenMaintenance(row.nextMaintenanceAt(), 8, 15)).count()),
                        stat("16-30天", rows.stream().filter(row -> betweenMaintenance(row.nextMaintenanceAt(), 16, 30)).count()),
                        stat("30天以上", rows.stream().filter(row -> maintenanceDays(row.nextMaintenanceAt()) > 30).count())
                )
        );
    }

    public ExportFile export(Map<String, Object> params) {
        String format = String.valueOf(params.getOrDefault("format", "csv")).toLowerCase(Locale.ROOT);
        List<DeviceListItemResponse> rows = deviceMapper.selectList(buildQuery(params).orderByAsc(Device::getId)).stream()
                .map(this::toListItem)
                .toList();
        if ("xlsx".equals(format)) {
            return exportXlsx(rows);
        }
        return exportCsv(rows);
    }

    @Transactional
    public Device uploadAttachment(Long id, MultipartFile file) {
        Device device = getById(id);
        validateAttachment(file);
        String url = fileStorageService.store(file);
        device.setAttachmentOriginalName(file.getOriginalFilename());
        device.setAttachmentUrl(url);
        device.setUpdatedAt(LocalDateTime.now());
        deviceMapper.updateById(device);
        return device;
    }

    public Map<String, Object> health(Long id) {
        Device device = getById(id);
        int score = Integer.valueOf(1).equals(device.getStatus()) ? 92 : 48;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("deviceId", device.getId());
        payload.put("deviceCode", device.getDeviceCode());
        payload.put("deviceName", device.getDeviceName());
        payload.put("score", score);
        payload.put("status", score >= 80 ? "HEALTHY" : "ATTENTION");
        payload.put("riskLevel", score >= 80 ? "low" : "medium");
        payload.put("indicators", List.of(
                Map.of("name", "runningStatus", "value", runningStatus(device), "score", score),
                Map.of("name", "inspectionAdvice", "value", score >= 80 ? "scheduled inspection" : "review device status", "score", score)
        ));
        return payload;
    }

    public List<Map<String, String>> listEquipmentModels() {
        List<Device> devices = deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                .eq(Device::getDeleted, 0)
                .orderByAsc(Device::getId));
        Set<String> seen = new LinkedHashSet<>();
        return devices.stream()
                .filter(device -> device.getDeviceCode() != null && !device.getDeviceCode().isBlank())
                .filter(device -> seen.add(device.getDeviceCode()))
                .map(device -> Map.of(
                        "label", device.getDeviceName() != null ? device.getDeviceName() : device.getDeviceCode(),
                        "value", device.getDeviceCode(),
                        "type", device.getCategory() != null ? device.getCategory() : "",
                        "level", Integer.valueOf(1).equals(device.getStatus()) ? "A" : "B"
                ))
                .toList();
    }

    private LambdaQueryWrapper<Device> buildQuery(Map<String, Object> params) {
        LambdaQueryWrapper<Device> wrapper = new LambdaQueryWrapper<Device>()
                .eq(Device::getDeleted, 0);
        if (params == null) return wrapper;
        String keyword = textValue(params.get("keyword"));
        if (!keyword.isBlank()) {
            if (keyword.length() > 80) throw new BusinessException("设备名称/编号关键字不能超过 80 个字符");
            wrapper.and(condition -> condition
                    .like(Device::getDeviceName, keyword)
                    .or()
                    .like(Device::getDeviceModel, keyword)
                    .or()
                    .like(Device::getDeviceCode, keyword));
        }
        likeIfPresent(wrapper, Device::getCategory, params.get("type"));
        likeIfPresent(wrapper, Device::getArea, params.get("area"));
        likeIfPresent(wrapper, Device::getDepartment, params.get("department"));
        String runningStatus = textValue(firstValue(params, "runningStatus", "status"));
        if (!runningStatus.isBlank()) {
            wrapper.eq(Device::getRunningStatus, normalizeRunningStatus(runningStatus, null));
        }
        String deviceStatus = textValue(params.get("deviceStatus"));
        if (!deviceStatus.isBlank()) {
            wrapper.eq(Device::getStatus, statusValue(deviceStatus, null));
        }
        LocalDate lastStart = parseDate(textValue(params.get("lastInspectionStart")), "最近检修开始日期格式应为 yyyy-MM-dd");
        LocalDate lastEnd = parseDate(textValue(params.get("lastInspectionEnd")), "最近检修结束日期格式应为 yyyy-MM-dd");
        LocalDate nextStart = parseDate(textValue(params.get("nextMaintenanceStart")), "下次保养开始日期格式应为 yyyy-MM-dd");
        LocalDate nextEnd = parseDate(textValue(params.get("nextMaintenanceEnd")), "下次保养结束日期格式应为 yyyy-MM-dd");
        if (lastStart != null && lastEnd != null && lastStart.isAfter(lastEnd)) throw new BusinessException("最近检修开始日期不能晚于结束日期");
        if (nextStart != null && nextEnd != null && nextStart.isAfter(nextEnd)) throw new BusinessException("下次保养开始日期不能晚于结束日期");
        if (lastStart != null) wrapper.ge(Device::getLastInspectionAt, lastStart);
        if (lastEnd != null) wrapper.le(Device::getLastInspectionAt, lastEnd);
        if (nextStart != null) wrapper.ge(Device::getNextMaintenanceAt, nextStart);
        if (nextEnd != null) wrapper.le(Device::getNextMaintenanceAt, nextEnd);
        return wrapper;
    }

    private void applyUpdates(Device device, Map<String, Object> body, boolean partialBatch) {
        if (body.containsKey("deviceCode") || body.containsKey("code")) {
            String nextCode = required(firstValue(body, "deviceCode", "code"), "设备编号不能为空");
            ensureUniqueCode(nextCode, device.getId());
            device.setDeviceCode(nextCode);
        }
        if (body.containsKey("deviceName") || body.containsKey("name")) {
            device.setDeviceName(required(firstValue(body, "deviceName", "name"), "设备名称不能为空"));
        }
        if (body.containsKey("deviceModel") || body.containsKey("model")) {
            device.setDeviceModel(text(firstValue(body, "deviceModel", "model"), device.getDeviceModel()));
        }
        if (body.containsKey("category") || body.containsKey("type")) {
            device.setCategory(required(firstValue(body, "category", "type"), "设备类型不能为空"));
        }
        if (body.containsKey("manufacturer")) {
            device.setManufacturer(text(body.get("manufacturer"), device.getManufacturer()));
        }
        if (body.containsKey("area")) {
            String area = required(body.get("area"), "所属区域不能为空");
            device.setArea(area);
            if (device.getManufacturer() == null || device.getManufacturer().isBlank()) device.setManufacturer(area);
        }
        if (body.containsKey("department") || body.containsKey("dept")) {
            device.setDepartment(text(firstValue(body, "department", "dept"), device.getDepartment()));
        }
        if (body.containsKey("runningStatus") || body.containsKey("status")) {
            String status = normalizeRunningStatus(firstValue(body, "runningStatus", "status"), device.getStatus());
            device.setRunningStatus(status);
            device.setStatus(deviceStatusFromRunning(status));
        }
        if (body.containsKey("lastInspectionAt") || body.containsKey("lastRepair")) {
            device.setLastInspectionAt(parseDate(textValue(firstValue(body, "lastInspectionAt", "lastRepair")), "最近检修日期格式应为 yyyy-MM-dd"));
        }
        if (body.containsKey("nextMaintenanceAt") || body.containsKey("nextMaintenance")) {
            device.setNextMaintenanceAt(parseDate(textValue(firstValue(body, "nextMaintenanceAt", "nextMaintenance")), "下次保养日期格式应为 yyyy-MM-dd"));
        }
        if (body.containsKey("description")) {
            device.setDescription(text(body.get("description"), device.getDescription()));
        }
        if (!partialBatch) {
            required(device.getDeviceName(), "设备名称不能为空");
            required(device.getDeviceCode(), "设备编号不能为空");
            required(device.getCategory(), "设备类型不能为空");
            required(area(device), "所属区域不能为空");
        }
    }

    private DeviceListItemResponse toListItem(Device device) {
        return new DeviceListItemResponse(
                device.getId(),
                device.getDeviceCode(),
                device.getDeviceName(),
                text(device.getDeviceModel(), "--"),
                text(device.getCategory(), "设备"),
                device.getManufacturer(),
                Integer.valueOf(1).equals(device.getStatus()) ? "A" : "B",
                device.getStatus(),
                area(device),
                text(device.getDepartment(), ""),
                runningStatus(device),
                device.getLastInspectionAt() == null ? "" : device.getLastInspectionAt().toString(),
                device.getNextMaintenanceAt() == null ? "" : device.getNextMaintenanceAt().toString(),
                text(device.getAttachmentOriginalName(), ""),
                text(device.getAttachmentUrl(), "")
        );
    }

    private ExportFile exportCsv(List<DeviceListItemResponse> rows) {
        List<String> lines = new ArrayList<>();
        lines.add(csvLine(headers()));
        rows.forEach(row -> lines.add(csvLine(rowValues(row))));
        byte[] bytes = ("\uFEFF" + String.join("\n", lines)).getBytes(StandardCharsets.UTF_8);
        return new ExportFile("devices.csv", "text/csv;charset=UTF-8", bytes);
    }

    private ExportFile exportXlsx(List<DeviceListItemResponse> rows) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("设备台账");
            Row header = sheet.createRow(0);
            String[] headers = headers();
            for (int i = 0; i < headers.length; i++) header.createCell(i).setCellValue(headers[i]);
            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                Row sheetRow = sheet.createRow(rowIndex + 1);
                String[] values = rowValues(rows.get(rowIndex));
                for (int i = 0; i < values.length; i++) sheetRow.createCell(i).setCellValue(values[i]);
            }
            for (int i = 0; i < headers.length; i++) sheet.autoSizeColumn(i);
            workbook.write(output);
            return new ExportFile("devices.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", output.toByteArray());
        } catch (Exception exception) {
            throw new BusinessException("导出 XLSX 失败");
        }
    }

    private String[] headers() {
        return new String[]{"设备编号", "设备名称", "设备类型", "规格型号", "所属区域", "使用部门", "运行状态", "最近检修", "下次保养"};
    }

    private String[] rowValues(DeviceListItemResponse row) {
        return new String[]{
                text(row.deviceCode(), ""),
                text(row.deviceName(), ""),
                text(row.type(), ""),
                text(row.model(), ""),
                text(row.area(), ""),
                text(row.department(), ""),
                text(row.runningStatus(), ""),
                text(row.lastInspectionAt(), ""),
                text(row.nextMaintenanceAt(), "")
        };
    }

    private String csvLine(String[] values) {
        List<String> escaped = new ArrayList<>();
        for (String value : values) {
            escaped.add("\"" + text(value, "").replace("\"", "\"\"") + "\"");
        }
        return String.join(",", escaped);
    }

    private Map<String, Object> stat(String name, long value) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", name);
        row.put("value", value);
        return row;
    }

    private List<Map<String, Object>> grouped(List<DeviceListItemResponse> rows, java.util.function.Function<DeviceListItemResponse, String> getter) {
        Map<String, Long> counts = new LinkedHashMap<>();
        rows.forEach(row -> counts.merge(text(getter.apply(row), "未分类"), 1L, Long::sum));
        return counts.entrySet().stream().map(entry -> stat(entry.getKey(), entry.getValue())).toList();
    }

    private boolean betweenMaintenance(String date, int min, int max) {
        long days = maintenanceDays(date);
        return days >= min && days <= max;
    }

    private long maintenanceDays(String date) {
        LocalDate value = parseDate(date, "下次保养日期格式应为 yyyy-MM-dd");
        if (value == null) return Long.MIN_VALUE;
        return ChronoUnit.DAYS.between(LocalDate.now(), value);
    }

    private String area(Device device) {
        return firstText(device.getArea(), device.getManufacturer(), "未登记区域");
    }

    private String runningStatus(Device device) {
        return normalizeRunningStatus(device.getRunningStatus(), device.getStatus());
    }

    private Integer deviceStatusFromRunning(String runningStatus) {
        return "停用".equals(runningStatus) ? 0 : 1;
    }

    private String normalizeRunningStatus(Object value, Integer fallbackStatus) {
        String text = textValue(value);
        if (text.isBlank()) return Integer.valueOf(0).equals(fallbackStatus) ? "停用" : "运行中";
        String normalized = text.toLowerCase(Locale.ROOT);
        if (text.contains("运行") || "running".equals(normalized) || "active".equals(normalized) || "1".equals(text)) return "运行中";
        if (text.contains("检修") || "repairing".equals(normalized) || "maintenance".equals(normalized)) return "检修中";
        if (text.contains("异常") || "abnormal".equals(normalized) || "fault".equals(normalized)) return "异常";
        if (text.contains("停用") || "stopped".equals(normalized) || "disabled".equals(normalized) || "inactive".equals(normalized) || "0".equals(text)) return "停用";
        throw new BusinessException("运行状态仅支持：运行中、检修中、异常、停用");
    }

    private Integer statusValue(String value, Integer fallback) {
        if (value == null || value.isBlank()) return fallback;
        if (value.matches("-?\\d+")) return Integer.parseInt(value);
        return deviceStatusFromRunning(normalizeRunningStatus(value, fallback));
    }

    private void ensureUniqueCode(String code, Long currentId) {
        Device exists = deviceMapper.selectOne(new LambdaQueryWrapper<Device>()
                .eq(Device::getDeviceCode, code)
                .eq(Device::getDeleted, 0)
                .last("LIMIT 1"));
        if (exists != null && (currentId == null || !currentId.equals(exists.getId()))) {
            throw new BusinessException("设备编号已存在");
        }
    }

    private void validateAttachment(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BusinessException("上传附件不能为空");
        if (file.getSize() > MAX_ATTACHMENT_BYTES) throw new BusinessException("附件不能超过 20MB");
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int index = name.lastIndexOf('.');
        String extension = index >= 0 ? name.substring(index).toLowerCase(Locale.ROOT) : "";
        if (!ATTACHMENT_EXTENSIONS.contains(extension)) {
            throw new BusinessException("附件仅支持图片、PDF、Office、TXT、MD 文件");
        }
    }

    private void likeIfPresent(LambdaQueryWrapper<Device> wrapper, com.baomidou.mybatisplus.core.toolkit.support.SFunction<Device, ?> column, Object value) {
        String text = textValue(value);
        if (!text.isBlank()) {
            if (text.length() > 60) throw new BusinessException("筛选项不能超过 60 个字符");
            wrapper.eq(column, text);
        }
    }

    private List<Long> sanitizeIds(List<Long> ids) {
        if (ids == null) return List.of();
        return ids.stream().filter(id -> id != null && id > 0).distinct().toList();
    }

    private LocalDate parseDate(String value, String errorMessage) {
        if (value == null || value.isBlank() || "--".equals(value)) return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception exception) {
            throw new BusinessException(errorMessage);
        }
    }

    private int positiveInt(Object raw, int fallback, int min, int max) {
        if (raw == null || String.valueOf(raw).isBlank()) return fallback;
        try {
            int value = Integer.parseInt(String.valueOf(raw));
            if (value < min || value > max) throw new BusinessException("分页参数超出范围");
            return value;
        } catch (NumberFormatException exception) {
            throw new BusinessException("分页参数必须是数字");
        }
    }

    private Map<String, Object> queryParams(String keyword, String type, String area, String department, String runningStatus,
                                            String lastInspectionStart, String lastInspectionEnd, String nextMaintenanceStart,
                                            String nextMaintenanceEnd, int page, int pageSize) {
        Map<String, Object> params = new HashMap<>();
        params.put("keyword", keyword);
        params.put("type", type);
        params.put("area", area);
        params.put("department", department);
        params.put("runningStatus", runningStatus);
        params.put("lastInspectionStart", lastInspectionStart);
        params.put("lastInspectionEnd", lastInspectionEnd);
        params.put("nextMaintenanceStart", nextMaintenanceStart);
        params.put("nextMaintenanceEnd", nextMaintenanceEnd);
        params.put("page", page);
        params.put("pageSize", pageSize);
        return params;
    }

    private String required(Object value, String message) {
        String text = textValue(value);
        if (text.isBlank()) throw new BusinessException(message);
        if (text.length() > 120) throw new BusinessException(message.replace("不能为空", "不能超过 120 个字符"));
        return text;
    }

    private String text(Object value, String fallback) {
        String text = textValue(value);
        return text.isBlank() ? fallback : text;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value.trim();
        }
        return "";
    }

    private Object firstValue(Map<String, Object> body, String... keys) {
        if (body == null) return null;
        for (String key : keys) {
            if (body.containsKey(key)) return body.get(key);
        }
        return null;
    }

    private Object value(Map<String, Object> body, String... keys) {
        return firstValue(body == null ? Map.of() : body, keys);
    }

    private String textValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    public record ExportFile(String filename, String contentType, byte[] bytes) {
    }
}
