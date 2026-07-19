package com.it.g.aifix.service.eval;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.QualityRunIngestRequest;
import com.it.g.aifix.dto.response.QualityRunResponse;
import com.it.g.aifix.entity.EvalRun;
import com.it.g.aifix.entity.EvalRunItem;
import com.it.g.aifix.mapper.EvalRunItemMapper;
import com.it.g.aifix.mapper.EvalRunMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class QualityRunService {

    private static final BigDecimal DEFAULT_MIN_PASS_RATE = new BigDecimal("0.8000");
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() { };

    private final EvalRunMapper runMapper;
    private final EvalRunItemMapper itemMapper;
    private final ObjectMapper objectMapper;

    public QualityRunService(EvalRunMapper runMapper, EvalRunItemMapper itemMapper, ObjectMapper objectMapper) {
        this.runMapper = runMapper;
        this.itemMapper = itemMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public QualityRunResponse ingest(QualityRunIngestRequest request) {
        List<QualityRunIngestRequest.QualityRunItemRequest> cases = request.cases();
        int total = cases.size();
        int passed = (int) cases.stream().filter(item -> Boolean.TRUE.equals(item.passed())).count();
        int failed = total - passed;
        BigDecimal passRate = total == 0
                ? BigDecimal.ZERO.setScale(4)
                : BigDecimal.valueOf(passed).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
        BigDecimal minPassRate = normalizeRate(
                request.thresholds() == null ? null : request.thresholds().minPassRate(),
                DEFAULT_MIN_PASS_RATE
        );
        String status = resolveStatus(request.status(), total, passRate, minPassRate);
        LocalDateTime now = LocalDateTime.now();

        EvalRun run = findRun(request.runId());
        boolean insert = run == null;
        if (insert) {
            run = new EvalRun();
            run.setRunId(request.runId().strip());
            run.setCreatedAt(now);
            run.setDeleted(0);
        }
        run.setStatus(status);
        run.setCaseSource(trim(request.caseSource(), 500));
        run.setTotal(total);
        run.setPassed(passed);
        run.setFailed(failed);
        run.setPassRate(passRate);
        run.setMinPassRate(minPassRate);
        run.setThresholdsJson(writeJson(thresholdMap(request.thresholds(), minPassRate)));
        run.setSummaryJson(writeJson(summaryMap(request.summary(), total, passed, failed, passRate, status)));
        run.setReportJsonPath(trim(request.reportJsonPath(), 500));
        run.setReportMdPath(trim(request.reportMdPath(), 500));
        run.setFailureReason(trim(request.failureReason(), 1000));
        run.setStartedAt(parseTime(request.generatedAt(), now));
        run.setFinishedAt(now);
        run.setUpdatedAt(now);
        if (insert) {
            runMapper.insert(run);
        } else {
            runMapper.updateById(run);
            itemMapper.delete(new LambdaQueryWrapper<EvalRunItem>().eq(EvalRunItem::getRunId, run.getRunId()));
        }

        for (QualityRunIngestRequest.QualityRunItemRequest itemRequest : cases) {
            EvalRunItem item = new EvalRunItem();
            item.setRunId(run.getRunId());
            item.setCaseId(itemRequest.caseId().strip());
            item.setTitle(trim(itemRequest.title(), 255));
            item.setQueryText(itemRequest.queryText());
            item.setActualAnswer(itemRequest.actualAnswer());
            item.setActualSourcesJson(writeJson(itemRequest.actualSources()));
            item.setScoresJson(writeJson(itemRequest.scores()));
            item.setPassed(Boolean.TRUE.equals(itemRequest.passed()) ? 1 : 0);
            item.setFailureReason(trim(itemRequest.failureReason(), 1000));
            item.setLatencyMs(itemRequest.latencyMs());
            item.setCreatedAt(now);
            item.setUpdatedAt(now);
            item.setDeleted(0);
            itemMapper.insert(item);
        }
        return toResponse(run);
    }

    public List<QualityRunResponse> list(int requestedLimit) {
        int limit = Math.max(1, Math.min(requestedLimit, 100));
        return runMapper.selectList(new LambdaQueryWrapper<EvalRun>()
                        .eq(EvalRun::getDeleted, 0)
                        .orderByDesc(EvalRun::getCreatedAt)
                        .last("LIMIT " + limit))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public QualityRunResponse latest() {
        return list(1).stream().findFirst().orElse(null);
    }

    public QualityRunResponse.Detail detail(String runId) {
        EvalRun run = findRun(runId);
        if (run == null) {
            throw new BusinessException(404, "质量回归记录不存在");
        }
        List<QualityRunResponse.Item> items = itemMapper.selectList(new LambdaQueryWrapper<EvalRunItem>()
                        .eq(EvalRunItem::getRunId, run.getRunId())
                        .eq(EvalRunItem::getDeleted, 0)
                        .orderByAsc(EvalRunItem::getId))
                .stream()
                .map(this::toItemResponse)
                .toList();
        return new QualityRunResponse.Detail(toResponse(run), items);
    }

    private EvalRun findRun(String runId) {
        if (runId == null || runId.isBlank()) {
            return null;
        }
        return runMapper.selectOne(new LambdaQueryWrapper<EvalRun>()
                .eq(EvalRun::getRunId, runId.strip())
                .eq(EvalRun::getDeleted, 0)
                .last("LIMIT 1"));
    }

    private QualityRunResponse toResponse(EvalRun run) {
        return new QualityRunResponse(
                run.getRunId(),
                run.getStatus(),
                run.getCaseSource(),
                value(run.getTotal()),
                value(run.getPassed()),
                value(run.getFailed()),
                rate(run.getPassRate()),
                rate(run.getMinPassRate()),
                readMap(run.getThresholdsJson()),
                readMap(run.getSummaryJson()),
                run.getFailureReason(),
                run.getStartedAt(),
                run.getFinishedAt(),
                run.getCreatedAt(),
                run.getUpdatedAt()
        );
    }

    private QualityRunResponse.Item toItemResponse(EvalRunItem item) {
        return new QualityRunResponse.Item(
                item.getCaseId(),
                item.getTitle(),
                item.getQueryText(),
                item.getActualAnswer(),
                readJson(item.getActualSourcesJson()),
                readMap(item.getScoresJson()),
                Integer.valueOf(1).equals(item.getPassed()),
                item.getFailureReason(),
                item.getLatencyMs(),
                item.getCreatedAt()
        );
    }

    private Map<String, Object> thresholdMap(
            QualityRunIngestRequest.QualityThresholds thresholds,
            BigDecimal minPassRate
    ) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("minPassRate", minPassRate);
        if (thresholds != null) {
            result.put("defaultMinKeywordCoverage", thresholds.defaultMinKeywordCoverage());
            result.put("defaultMinCitationCoverage", thresholds.defaultMinCitationCoverage());
        }
        return result;
    }

    private Map<String, Object> summaryMap(
            QualityRunIngestRequest.QualitySummary supplied,
            int total,
            int passed,
            int failed,
            BigDecimal passRate,
            String status
    ) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("passed", passed);
        result.put("failed", failed);
        result.put("pass_rate", passRate);
        result.put("status", status);
        if (supplied != null) {
            result.put("responseOkCases", supplied.responseOkCases());
            result.put("responseSuccessRate", normalizeRate(supplied.responseSuccessRate(), BigDecimal.ZERO));
            result.put("averageKeywordCoverage", normalizeRate(supplied.averageKeywordCoverage(), BigDecimal.ZERO));
            result.put("averageCitationCoverage", normalizeRate(supplied.averageCitationCoverage(), BigDecimal.ZERO));
        }
        return result;
    }

    private String resolveStatus(String suppliedStatus, int total, BigDecimal passRate, BigDecimal minPassRate) {
        if ("ERROR".equalsIgnoreCase(suppliedStatus)) {
            return "ERROR";
        }
        if (total == 0) {
            return "ERROR";
        }
        return passRate.compareTo(minPassRate) >= 0 ? "PASS" : "FAIL";
    }

    private BigDecimal normalizeRate(BigDecimal value, BigDecimal fallback) {
        BigDecimal result = value == null ? fallback : value;
        if (result.compareTo(BigDecimal.ZERO) < 0 || result.compareTo(BigDecimal.ONE) > 0) {
            throw new BusinessException("质量指标必须在 0 到 1 之间");
        }
        return result.setScale(4, RoundingMode.HALF_UP);
    }

    private LocalDateTime parseTime(String value, LocalDateTime fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return OffsetDateTime.parse(value).toLocalDateTime();
        } catch (Exception ignored) {
            try {
                return LocalDateTime.parse(value);
            } catch (Exception ignoredAgain) {
                return fallback;
            }
        }
    }

    private String writeJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw BusinessException.badRequest("质量回归报告包含无法序列化的数据");
        }
    }

    private Object readJson(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(value, Object.class);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private Map<String, Object> readMap(String value) {
        if (value == null || value.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(value, MAP_TYPE);
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private BigDecimal rate(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(4) : value;
    }

    private String trim(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String result = value.strip();
        return result.length() <= maxLength ? result : result.substring(0, maxLength);
    }
}
