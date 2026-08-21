package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.KnowledgeSearchHighlight;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.dto.RagSourceLocation;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchRequest;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchResponse;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchResult;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class UnifiedKnowledgeSearchService {

    private static final Pattern TECHNICAL_TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_./:#\\-+\\u00d7\\u00b7]*");
    private static final Pattern NUMERIC_UNIT_PATTERN = Pattern.compile(
            "(?i)(\\d+(?:\\.\\d+)?\\s*(?:mm|cm|m|n\\s*[\\u00b7.]?\\s*m|nm|v|a|kw|w|mpa|bar|psi|rpm|r/min|%|\\u6beb\\u7c73|\\u5398\\u7c73|\\u4f0f|\\u5b89|\\u5343\\u74e6|\\u725b\\u7c73|\\u8f6c/\\u5206|\\u2103))"
    );
    private static final Pattern CHINESE_SEQUENCE_PATTERN = Pattern.compile("[\\u4E00-\\u9FFF]{2,}");
    private static final int SNIPPET_LENGTH = 220;

    private final HybridRetrievalService hybridRetrievalService;
    private final DeviceMapper deviceMapper;

    public UnifiedKnowledgeSearchService(HybridRetrievalService hybridRetrievalService, DeviceMapper deviceMapper) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.deviceMapper = deviceMapper;
    }

    public UnifiedKnowledgeSearchResponse search(UnifiedKnowledgeSearchRequest request) {
        if (request == null || request.query() == null || request.query().isBlank()) {
            throw BusinessException.badRequest("query must not be blank");
        }
        String query = request.query().strip();
        String mode = normalizeMode(request.mode());
        List<String> searchTypes = resolveSearchTypes(mode, request.searchTypes());
        RetrievalSearchOptions options = toOptions(searchTypes);
        Device device = resolveDevice(request.deviceModel());
        VectorSearchFilter filter = VectorSearchFilter.of(
                device == null ? null : device.getId(),
                request.effectiveDocumentIds(),
                request.effectiveFileTypes(),
                request.effectiveSourceType()
        );

        HybridRetrievalResponse retrieval = hybridRetrievalService.retrieve(
                query,
                filter,
                request.normalizedTopK(),
                request.normalizedImageTopK(),
                options
        );
        List<String> highlightTerms = highlightTerms(query);
        List<RagEvidence> mergedEvidences = retrieval == null || retrieval.mergedEvidences() == null
                ? List.of()
                : retrieval.mergedEvidences();
        List<UnifiedKnowledgeSearchResult> results = mergedEvidences.stream()
                .limit(request.normalizedTopK())
                .map(evidence -> toResult(evidence, request.highlightsEnabled(), highlightTerms))
                .toList();

        return new UnifiedKnowledgeSearchResponse(
                query,
                mode,
                searchTypes,
                request.normalizedTopK(),
                results.size(),
                results
        );
    }

    private Device resolveDevice(String deviceModel) {
        if (deviceModel == null || deviceModel.isBlank()) {
            return null;
        }
        List<Device> devices = deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                        .eq(Device::getDeleted, 0)
                        .eq(Device::getStatus, 1)
                        .and(wrapper -> wrapper.eq(Device::getDeviceModel, deviceModel.strip())
                                .or()
                                .like(Device::getDeviceModel, deviceModel.strip())
                                .or()
                                .eq(Device::getDeviceCode, deviceModel.strip())
                                .or()
                                .like(Device::getDeviceName, deviceModel.strip()))
                        .orderByAsc(Device::getId)
                        .last("LIMIT 1"));
        if (devices == null || devices.isEmpty()) {
            return null;
        }
        return devices.stream()
                .findFirst()
                .orElse(null);
    }

    private UnifiedKnowledgeSearchResult toResult(
            RagEvidence evidence,
            boolean withHighlights,
            List<String> highlightTerms
    ) {
        RagSourceLocation location = evidence.sourceLocation();
        Map<String, Object> metadata = evidence.metadata() == null ? Map.of() : evidence.metadata();
        Map<String, Object> locator = asMap(metadata.get("locator"));
        String snippet = evidence.evidenceType() == RagEvidenceType.IMAGE
                ? "找到相似现场图片，可查看原图并定位相关文档。"
                : buildSnippet(evidence.content(), highlightTerms);
        List<KnowledgeSearchHighlight> highlights = withHighlights
                ? buildHighlights(snippet, highlightTerms)
                : List.of();
        Integer pageNumber = firstNonNull(
                evidence.pageNo(),
                firstNonNull(location == null ? null : location.pageNumber(), asInteger(metadata.get("pageNumber")))
        );
        String sourceType = firstNonBlank(
                location == null ? null : location.sourceType(),
                asString(metadata.get("sourceType")),
                evidence.evidenceType() == RagEvidenceType.IMAGE ? "IMAGE_DESCRIPTION" : null
        );
        String sourceUrl = firstNonBlank(
                location == null ? null : location.sourceUrl(),
                evidence.imageUrl()
        );
        return new UnifiedKnowledgeSearchResult(
                evidence.documentId(),
                evidence.chunkId(),
                evidence.imageId(),
                firstNonNull(location == null ? null : location.chunkIndex(), asInteger(locator.get("chunkIndex"))),
                evidence.title(),
                snippet,
                safeScore(evidence.score()),
                firstNonNull(asDouble(metadata.get("retrievalScore")), safeScore(evidence.score())),
                asDouble(metadata.get("rerankScore")),
                sourceType,
                pageNumber,
                firstNonNull(location == null ? null : location.bbox(), locator.get("bbox")),
                sourceUrl,
                buildViewerUrl(evidence, location, pageNumber, sourceType),
                highlights,
                toDisplayScore(evidence)
        );
    }

    /** 展示匹配度（0-100）：本地 bge-reranker 的 rerankScore 是 logits（实测相关 0.99~4.46、不相关 -7~-9），
     * 直接 ×100 或当百分比显示都会失真（2.85 显示 3%、0 分显示 0%）；logits 转 sigmoid 后 0 分即"中性"50%。
     * 词法重排/余弦分（0-1）直接 ×100，keyword 强命中分（2-3.4）封顶 100。 */
    private double toDisplayScore(RagEvidence evidence) {
        if (evidence == null) {
            return 0.0D;
        }
        Map<String, Object> metadata = evidence.metadata();
        Double rerankScore = metadata == null ? null : asDouble(metadata.get("rerankScore"));
        boolean lexicalMode = metadata != null && "lexical".equals(asString(metadata.get("rerankMode")));
        if (rerankScore != null && !Double.isNaN(rerankScore) && !lexicalMode) {
            return round1(100.0D / (1.0D + Math.exp(-rerankScore)));
        }
        return round1(Math.max(0.0D, Math.min(1.0D, safeScore(evidence.score()))) * 100.0D);
    }

    private double round1(double value) {
        return Math.round(value * 10.0D) / 10.0D;
    }

    private String normalizeMode(String mode) {
        String normalized = mode == null || mode.isBlank() ? "hybrid" : mode.strip().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "vector", "keyword", "exact", "hybrid" -> normalized;
            default -> throw BusinessException.badRequest("Unsupported search mode: " + mode);
        };
    }

    private List<String> resolveSearchTypes(String mode, List<String> requestedTypes) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        if (requestedTypes != null) {
            for (String requestedType : requestedTypes) {
                String normalized = requestedType == null ? "" : requestedType.strip().toLowerCase(Locale.ROOT);
                if (normalized.isBlank()) {
                    continue;
                }
                if (!Set.of("vector", "keyword", "exact").contains(normalized)) {
                    throw BusinessException.badRequest("Unsupported search type: " + requestedType);
                }
                values.add(normalized);
            }
        }
        if (!values.isEmpty()) {
            return List.copyOf(values);
        }
        return switch (mode) {
            case "vector" -> List.of("vector");
            case "keyword" -> List.of("keyword");
            case "exact" -> List.of("exact");
            default -> List.of("vector", "keyword", "exact");
        };
    }

    private RetrievalSearchOptions toOptions(List<String> searchTypes) {
        Set<String> values = new LinkedHashSet<>(searchTypes);
        return new RetrievalSearchOptions(
                values.contains("vector"),
                values.contains("keyword"),
                values.contains("exact")
        );
    }

    private String buildSnippet(String content, List<String> terms) {
        String text = content == null ? "" : content.replaceAll("\\s+", " ").strip();
        if (text.length() <= SNIPPET_LENGTH) {
            return text;
        }
        int matchIndex = firstMatchIndex(text, terms);
        int start = matchIndex < 0 ? 0 : Math.max(0, matchIndex - 70);
        int end = Math.min(text.length(), start + SNIPPET_LENGTH);
        if (end - start < SNIPPET_LENGTH) {
            start = Math.max(0, end - SNIPPET_LENGTH);
        }
        String prefix = start > 0 ? "..." : "";
        String suffix = end < text.length() ? "..." : "";
        return prefix + text.substring(start, end) + suffix;
    }

    private int firstMatchIndex(String text, List<String> terms) {
        String normalizedText = normalize(text);
        int result = -1;
        for (String term : terms) {
            int index = normalizedText.indexOf(normalize(term));
            if (index >= 0 && (result < 0 || index < result)) {
                result = index;
            }
        }
        return result;
    }

    private List<KnowledgeSearchHighlight> buildHighlights(String snippet, List<String> terms) {
        if (snippet == null || snippet.isBlank() || terms.isEmpty()) {
            return List.of();
        }
        String normalizedSnippet = normalize(snippet);
        List<KnowledgeSearchHighlight> highlights = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String term : terms) {
            String normalizedTerm = normalize(term);
            if (normalizedTerm.isBlank()) {
                continue;
            }
            int start = normalizedSnippet.indexOf(normalizedTerm);
            if (start < 0) {
                continue;
            }
            String key = start + ":" + normalizedTerm;
            if (seen.add(key)) {
                highlights.add(new KnowledgeSearchHighlight("snippet", term, start, start + normalizedTerm.length()));
            }
            if (highlights.size() >= 8) {
                break;
            }
        }
        return highlights;
    }

    private List<String> highlightTerms(String query) {
        LinkedHashSet<String> terms = new LinkedHashSet<>();
        String rawQuery = query == null ? "" : query.strip();
        Matcher numericUnitMatcher = NUMERIC_UNIT_PATTERN.matcher(rawQuery);
        while (numericUnitMatcher.find()) {
            addTerm(terms, numericUnitMatcher.group());
        }
        Matcher technicalMatcher = TECHNICAL_TOKEN_PATTERN.matcher(rawQuery);
        while (technicalMatcher.find()) {
            addTerm(terms, technicalMatcher.group());
        }
        Matcher chineseMatcher = CHINESE_SEQUENCE_PATTERN.matcher(rawQuery);
        while (chineseMatcher.find()) {
            addTerm(terms, chineseMatcher.group());
        }
        addTerm(terms, rawQuery.length() <= 80 ? rawQuery : null);
        return terms.stream()
                .sorted((left, right) -> Integer.compare(right.length(), left.length()))
                .toList();
    }

    private String buildViewerUrl(RagEvidence evidence, RagSourceLocation location, Integer pageNumber, String sourceType) {
        Map<String, String> params = new LinkedHashMap<>();
        putParam(params, "documentId", evidence.documentId());
        putParam(params, "page", pageNumber);
        putParam(params, "chunkId", evidence.chunkId());
        putParam(params, "imageId", evidence.imageId());
        putParam(params, "sourceType", sourceType);
        if (params.isEmpty()) {
            return location == null ? null : location.viewerUrl();
        }
        StringBuilder builder = new StringBuilder("/knowledge/viewer");
        int index = 0;
        for (Map.Entry<String, String> entry : params.entrySet()) {
            builder.append(index == 0 ? "?" : "&")
                    .append(urlEncode(entry.getKey()))
                    .append("=")
                    .append(urlEncode(entry.getValue()));
            index++;
        }
        return builder.toString();
    }

    private void putParam(Map<String, String> params, String key, Object value) {
        if (value != null && !String.valueOf(value).isBlank()) {
            params.put(key, String.valueOf(value));
        }
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private void addTerm(Set<String> terms, String term) {
        if (term != null && !term.isBlank()) {
            terms.add(term.strip());
        }
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replace('\u00d7', 'x')
                .replace('\u00b7', '.')
                .replaceAll("\\s+", " ")
                .strip();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Map.of();
    }

    private Integer asInteger(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private Double asDouble(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Double.valueOf(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String asString(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? null : text;
    }

    private double safeScore(Double value) {
        return value == null ? 0.0D : value;
    }

    private <T> T firstNonNull(T first, T second) {
        return first == null ? second : first;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
