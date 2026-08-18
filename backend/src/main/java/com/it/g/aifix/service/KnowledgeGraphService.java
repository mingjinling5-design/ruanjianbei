package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeGraphEntity;
import com.it.g.aifix.entity.KnowledgeGraphRelation;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.KnowledgeGraphEntityMapper;
import com.it.g.aifix.mapper.KnowledgeGraphRelationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 轻量知识图谱：使用 MySQL 实体/关系表，避免比赛部署环境额外依赖图数据库。
 * 抽取采用可重复的词典和共现规则，审核后的文档可通过索引任务自动生成，也可手动重建。
 */
@Service
public class KnowledgeGraphService {
    private static final Pattern MODEL_PATTERN = Pattern.compile("\\b[A-Z]{2,8}[-_][A-Z0-9]{2,12}\\b");
    private static final List<String> FAULT_TERMS = List.of("异响", "振动", "温升", "过热", "漏油", "压力不足", "启动失败", "报警", "短路", "断路", "卡滞", "故障");
    private static final List<String> COMPONENT_TERMS = List.of("轴承", "风扇", "滤网", "传感器", "电机", "变频器", "断路器", "水泵", "阀", "齿轮", "皮带", "线圈", "火花塞", "润滑油");
    private static final List<String> ACTION_TERMS = List.of("检查", "更换", "清理", "紧固", "润滑", "复位", "测试", "校准", "断电", "排气", "复测");
    private static final List<String> GRAPH_TYPE_ORDER = List.of("DOCUMENT", "DEVICE", "FAULT", "COMPONENT", "ACTION");

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;
    private final DeviceMapper deviceMapper;
    private final KnowledgeGraphEntityMapper entityMapper;
    private final KnowledgeGraphRelationMapper relationMapper;

    public KnowledgeGraphService(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            DeviceMapper deviceMapper,
            KnowledgeGraphEntityMapper entityMapper,
            KnowledgeGraphRelationMapper relationMapper
    ) {
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.deviceMapper = deviceMapper;
        this.entityMapper = entityMapper;
        this.relationMapper = relationMapper;
    }

    @Transactional
    public Map<String, Object> rebuildDocument(Long documentId) {
        KnowledgeDocument document = documentMapper.selectById(documentId);
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            throw new BusinessException("知识文档不存在");
        }
        if (!"APPROVED".equalsIgnoreCase(document.getReviewStatus())) {
            throw new BusinessException("只有审核通过的知识文档才能生成知识图谱");
        }
        relationMapper.delete(new LambdaQueryWrapper<KnowledgeGraphRelation>().eq(KnowledgeGraphRelation::getDocumentId, documentId));
        entityMapper.delete(new LambdaQueryWrapper<KnowledgeGraphEntity>().eq(KnowledgeGraphEntity::getDocumentId, documentId));

        Map<String, KnowledgeGraphEntity> entities = new LinkedHashMap<>();
        KnowledgeGraphEntity documentEntity = entity(documentId, null, "DOCUMENT", document.getTitle(), 1.0D);
        entityMapper.insert(documentEntity);
        entities.put(key(documentEntity), documentEntity);

        if (document.getDeviceId() != null) {
            Device device = deviceMapper.selectById(document.getDeviceId());
            if (device != null && device.getDeviceModel() != null) {
                KnowledgeGraphEntity deviceEntity = findOrInsert(entities, documentId, null, "DEVICE", device.getDeviceModel(), 1.0D);
                relation(documentId, null, documentEntity, "APPLIES_TO", deviceEntity, 1.0D);
            }
        }

        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId)
                .orderByAsc(KnowledgeDocumentChunk::getChunkIndex));
        for (KnowledgeDocumentChunk chunk : chunks) {
            String text = chunk.getChunkText() == null ? "" : chunk.getChunkText();
            if (text.isBlank()) continue;
            List<KnowledgeGraphEntity> faults = extract(entities, documentId, chunk.getId(), "FAULT", FAULT_TERMS, text);
            List<KnowledgeGraphEntity> components = extract(entities, documentId, chunk.getId(), "COMPONENT", COMPONENT_TERMS, text);
            List<KnowledgeGraphEntity> actions = extract(entities, documentId, chunk.getId(), "ACTION", ACTION_TERMS, text);
            for (KnowledgeGraphEntity fault : faults) {
                relation(documentId, chunk.getId(), documentEntity, "DESCRIBES", fault, 0.82D);
                for (KnowledgeGraphEntity component : components) relation(documentId, chunk.getId(), fault, "RELATED_COMPONENT", component, 0.72D);
                for (KnowledgeGraphEntity action : actions) relation(documentId, chunk.getId(), fault, "RECOMMENDS_ACTION", action, 0.68D);
            }
            for (KnowledgeGraphEntity component : components) relation(documentId, chunk.getId(), documentEntity, "MENTIONS", component, 0.70D);
            for (KnowledgeGraphEntity action : actions) relation(documentId, chunk.getId(), documentEntity, "CONTAINS_ACTION", action, 0.70D);
            Matcher matcher = MODEL_PATTERN.matcher(text);
            while (matcher.find()) {
                KnowledgeGraphEntity model = findOrInsert(entities, documentId, chunk.getId(), "DEVICE", matcher.group(), 0.90D);
                relation(documentId, chunk.getId(), documentEntity, "APPLIES_TO", model, 0.90D);
            }
        }
        return Map.of("documentId", documentId, "entityCount", entities.size(), "relationCount", relationMapper.selectCount(new LambdaQueryWrapper<KnowledgeGraphRelation>().eq(KnowledgeGraphRelation::getDocumentId, documentId)));
    }

    @Transactional
    public void deleteByDocumentId(Long documentId) {
        relationMapper.delete(new LambdaQueryWrapper<KnowledgeGraphRelation>()
                .eq(KnowledgeGraphRelation::getDocumentId, documentId));
        entityMapper.delete(new LambdaQueryWrapper<KnowledgeGraphEntity>()
                .eq(KnowledgeGraphEntity::getDocumentId, documentId));
    }

    public Map<String, Object> graph(Long documentId, String keyword, Integer limit) {
        int max = boundedLimit(limit, 100, 500);
        String cleanKeyword = keyword == null ? "" : keyword.strip();
        String escapedKeyword = cleanKeyword.isBlank() ? null : escapeLike(cleanKeyword);
        String normalizedKeyword = cleanKeyword.isBlank() ? null : escapeLike(normalize(cleanKeyword));
        List<KnowledgeGraphEntity> rawEntities = safeList(entityMapper.selectApprovedEntities(documentId, escapedKeyword, normalizedKeyword));
        Map<Long, KnowledgeDocument> documents = loadApprovedDocuments(rawEntities.stream()
                .map(KnowledgeGraphEntity::getDocumentId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet()));

        Map<String, GraphNodeAggregate> aggregates = new LinkedHashMap<>();
        Map<Long, String> entityGroupById = new HashMap<>();
        for (KnowledgeGraphEntity entity : rawEntities) {
            if (entity == null || entity.getId() == null || !documents.containsKey(entity.getDocumentId())) continue;
            KnowledgeDocument document = documents.get(entity.getDocumentId());
            String resolvedName = graphDisplayName(entity, document);
            String normalizedCandidate = normalize(resolvedName);
            if (normalizedCandidate.isBlank()) normalizedCandidate = normalize(entity.getEntityName());
            String normalizedName = normalizedCandidate;
            String groupKey = graphKey(entity.getEntityType(), normalizedName);
            GraphNodeAggregate aggregate = aggregates.computeIfAbsent(groupKey,
                    ignored -> new GraphNodeAggregate(groupKey, entity.getEntityType(), normalizedName));
            aggregate.add(entity, document, resolvedName);
            entityGroupById.put(entity.getId(), groupKey);
        }

        List<GraphNodeAggregate> selectedNodes = selectWithTypeQuotas(aggregates.values(), max);
        Set<String> selectedKeys = selectedNodes.stream().map(GraphNodeAggregate::key).collect(java.util.stream.Collectors.toSet());
        Map<String, GraphEdgeAggregate> edgeAggregates = new LinkedHashMap<>();
        for (KnowledgeGraphRelation relation : safeList(relationMapper.selectApprovedRelations(documentId))) {
            String sourceKey = entityGroupById.get(relation.getSubjectEntityId());
            String targetKey = entityGroupById.get(relation.getObjectEntityId());
            if (sourceKey == null || targetKey == null || sourceKey.equals(targetKey)
                    || !selectedKeys.contains(sourceKey) || !selectedKeys.contains(targetKey)) continue;
            String edgeKey = sourceKey + "|" + relation.getPredicate() + "|" + targetKey;
            edgeAggregates.computeIfAbsent(edgeKey, ignored -> new GraphEdgeAggregate(edgeKey, sourceKey, targetKey, relation.getPredicate()))
                    .add(relation, documents.get(relation.getDocumentId()));
        }

        List<Map<String, Object>> nodeViews = selectedNodes.stream().map(GraphNodeAggregate::toView).toList();
        List<Map<String, Object>> edgeViews = edgeAggregates.values().stream().map(GraphEdgeAggregate::toView).toList();
        return Map.of(
                "nodes", nodeViews,
                "edges", edgeViews,
                "totalNodes", nodeViews.size(),
                "totalEdges", edgeViews.size(),
                "availableNodes", aggregates.size(),
                "availableEdges", edgeAggregates.size()
        );
    }

    /**
     * 文档根节点的展示名必须来自审核文档本身。
     *
     * 历史图谱重建任务曾在字符集不一致时把中文标题写成字面量问号，
     * 但 knowledge_documents.title 仍然是可靠的原始标题。图谱查询时
     * 以文档标题为准，避免旧数据继续把根节点显示成“??????????”。
     */
    private String graphDisplayName(KnowledgeGraphEntity entity, KnowledgeDocument document) {
        if (entity != null
                && "DOCUMENT".equalsIgnoreCase(entity.getEntityType())
                && document != null
                && document.getTitle() != null
                && !document.getTitle().isBlank()) {
            return document.getTitle().strip();
        }
        return entity == null || entity.getEntityName() == null ? "" : entity.getEntityName().strip();
    }

    public List<RagEvidence> searchEvidence(String query, Long deviceId, int limit) {
        String normalizedQuery = normalize(query);
        if (normalizedQuery.isBlank()) return List.of();
        int resultLimit = limit < 1 ? 20 : Math.min(limit, 20);
        List<KnowledgeGraphEntity> candidates = safeList(entityMapper.selectApprovedEntities(null, null, null));
        Map<Long, KnowledgeDocument> documents = loadApprovedDocuments(candidates.stream()
                .map(KnowledgeGraphEntity::getDocumentId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet()));
        Map<Long, KnowledgeGraphEntity> entitiesById = candidates.stream()
                .filter(entity -> entity != null && entity.getId() != null)
                .collect(Collectors.toMap(KnowledgeGraphEntity::getId, entity -> entity, (left, right) -> left, LinkedHashMap::new));
        Map<Long, List<KnowledgeGraphRelation>> relationsByEntity = new HashMap<>();
        for (KnowledgeGraphRelation relation : safeList(relationMapper.selectApprovedRelations(null))) {
            relationsByEntity.computeIfAbsent(relation.getSubjectEntityId(), ignored -> new ArrayList<>()).add(relation);
            relationsByEntity.computeIfAbsent(relation.getObjectEntityId(), ignored -> new ArrayList<>()).add(relation);
        }
        List<KnowledgeGraphEntity> matches = candidates.stream()
                .filter(entity -> entity != null && documents.containsKey(entity.getDocumentId()))
                .filter(entity -> {
                    String normalizedName = normalize(entity.getNormalizedName());
                    return !normalizedName.isBlank() && (normalizedQuery.contains(normalizedName)
                            || normalizedName.contains(normalizedQuery)
                            || querySignals(query).contains(normalizedName));
                })
                .filter(entity -> deviceId == null || deviceId.equals(documents.get(entity.getDocumentId()).getDeviceId()))
                .limit(Math.min(Math.max(resultLimit * 4, 20), 300))
                .toList();
        List<RagEvidence> results = new ArrayList<>();
        for (KnowledgeGraphEntity match : matches) {
            KnowledgeDocument document = documents.get(match.getDocumentId());
            List<KnowledgeGraphRelation> relations = relationsByEntity.getOrDefault(match.getId(), List.of()).stream()
                    .sorted(Comparator.comparing(KnowledgeGraphRelation::getConfidence, Comparator.nullsLast(Comparator.reverseOrder())))
                    .limit(5)
                    .toList();
            if (relations.isEmpty()) {
                results.add(evidence(document, match, null));
            } else {
                for (KnowledgeGraphRelation relation : relations) {
                    Long otherId = match.getId().equals(relation.getSubjectEntityId()) ? relation.getObjectEntityId() : relation.getSubjectEntityId();
                    KnowledgeGraphEntity other = entitiesById.get(otherId);
                    if (other != null) results.add(evidence(document, match, relation.getPredicate() + " → " + other.getEntityName()));
                }
            }
        }
        return results.stream().limit(resultLimit).toList();
    }

    private RagEvidence evidence(KnowledgeDocument document, KnowledgeGraphEntity entity, String relation) {
        String content = relation == null ? "知识图谱命中实体：" + entity.getEntityName() : "知识图谱关系：" + entity.getEntityName() + " " + relation;
        return new RagEvidence(RagEvidenceType.TEXT, document.getId(), entity.getSourceChunkId(), null, document.getTitle(), content, null, null, 0.62D,
                Map.of("source", "knowledge_graph", "supplemental", true, "entityType", entity.getEntityType(), "entityName", entity.getEntityName(), "graphRelation", relation == null ? "" : relation));
    }

    private Map<Long, KnowledgeDocument> loadApprovedDocuments(Collection<Long> documentIds) {
        if (documentIds == null || documentIds.isEmpty()) return Map.of();
        List<KnowledgeDocument> documents = safeList(documentMapper.selectBatchIds(documentIds));
        return documents.stream()
                .filter(document -> document != null && Integer.valueOf(0).equals(document.getDeleted())
                        && "APPROVED".equalsIgnoreCase(document.getReviewStatus()))
                .collect(Collectors.toMap(KnowledgeDocument::getId, document -> document, (left, right) -> left, LinkedHashMap::new));
    }

    private List<GraphNodeAggregate> selectWithTypeQuotas(Collection<GraphNodeAggregate> candidates, int max) {
        Map<String, List<GraphNodeAggregate>> byType = new LinkedHashMap<>();
        GRAPH_TYPE_ORDER.forEach(type -> byType.put(type, new ArrayList<>()));
        candidates.forEach(candidate -> byType.computeIfAbsent(candidate.type(), ignored -> new ArrayList<>()).add(candidate));
        byType.values().forEach(values -> values.sort(Comparator.comparingDouble(GraphNodeAggregate::confidence).reversed()
                .thenComparing(GraphNodeAggregate::displayName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))));

        List<GraphNodeAggregate> selected = new ArrayList<>();
        Map<String, Integer> offsets = new HashMap<>();
        boolean added;
        do {
            added = false;
            for (Map.Entry<String, List<GraphNodeAggregate>> entry : byType.entrySet()) {
                int offset = offsets.getOrDefault(entry.getKey(), 0);
                if (offset >= entry.getValue().size() || selected.size() >= max) continue;
                selected.add(entry.getValue().get(offset));
                offsets.put(entry.getKey(), offset + 1);
                added = true;
            }
        } while (added && selected.size() < max);
        return selected;
    }

    private String graphKey(String type, String normalizedName) {
        return (type == null ? "UNKNOWN" : type.strip().toUpperCase(Locale.ROOT)) + ":" + normalize(normalizedName);
    }

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private int boundedLimit(Integer value, int defaultValue, int max) {
        return value == null || value < 1 ? defaultValue : Math.min(value, max);
    }

    private <T> List<T> safeList(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static final class GraphNodeAggregate {
        private final String key;
        private final String type;
        private final String normalizedName;
        private final Set<Long> entityIds = new LinkedHashSet<>();
        private final Set<Long> documentIds = new LinkedHashSet<>();
        private final Set<String> documentTitles = new LinkedHashSet<>();
        private String displayName;
        private Long primaryDocumentId;
        private String primaryDocumentTitle;
        private double confidence = 0.0D;

        private GraphNodeAggregate(String key, String type, String normalizedName) {
            this.key = key;
            this.type = type == null ? "UNKNOWN" : type;
            this.normalizedName = normalizedName;
        }

        private void add(KnowledgeGraphEntity entity, KnowledgeDocument document, String resolvedName) {
            entityIds.add(entity.getId());
            if (document != null) {
                documentIds.add(document.getId());
                if (document.getTitle() != null && !document.getTitle().isBlank()) documentTitles.add(document.getTitle());
            }
            double candidateConfidence = entity.getConfidence() == null ? 0.0D : entity.getConfidence();
            String candidateName = resolvedName == null || resolvedName.isBlank() ? entity.getEntityName() : resolvedName;
            if (displayName == null || candidateConfidence > confidence || (candidateConfidence == confidence && preferName(candidateName, displayName))) {
                displayName = candidateName;
                confidence = candidateConfidence;
                primaryDocumentId = entity.getDocumentId();
                primaryDocumentTitle = document == null ? null : document.getTitle();
            }
        }

        private boolean preferName(String candidate, String current) {
            return candidate != null && current != null && containsChinese(candidate) && !containsChinese(current);
        }

        private boolean containsChinese(String value) {
            return value != null && value.codePoints().anyMatch(codePoint -> codePoint >= 0x4E00 && codePoint <= 0x9FFF);
        }

        private Map<String, Object> toView() {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("id", id());
            view.put("type", type);
            view.put("name", displayName == null || displayName.isBlank() ? normalizedName : displayName);
            view.put("normalizedName", normalizedName);
            view.put("documentId", primaryDocumentId);
            view.put("documentIds", new ArrayList<>(documentIds));
            view.put("documentTitle", primaryDocumentTitle);
            view.put("documentTitles", new ArrayList<>(documentTitles));
            view.put("confidence", confidence);
            view.put("sourceEntityCount", entityIds.size());
            return view;
        }

        private String id() { return "entity:" + key; }
        private String key() { return key; }
        private String type() { return type; }
        private String displayName() { return displayName == null ? "" : displayName; }
        private double confidence() { return confidence; }
    }

    private static final class GraphEdgeAggregate {
        private final String key;
        private final String source;
        private final String target;
        private final String predicate;
        private final Set<Long> documentIds = new LinkedHashSet<>();
        private final Set<String> documentTitles = new LinkedHashSet<>();
        private double confidence;

        private GraphEdgeAggregate(String key, String source, String target, String predicate) {
            this.key = key;
            this.source = source;
            this.target = target;
            this.predicate = predicate;
        }

        private void add(KnowledgeGraphRelation relation, KnowledgeDocument document) {
            if (document != null) {
                documentIds.add(document.getId());
                if (document.getTitle() != null && !document.getTitle().isBlank()) documentTitles.add(document.getTitle());
            }
            confidence = Math.max(confidence, relation.getConfidence() == null ? 0.0D : relation.getConfidence());
        }

        private Map<String, Object> toView() {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("id", "edge:" + key);
            view.put("source", "entity:" + source);
            view.put("target", "entity:" + target);
            view.put("predicate", predicate);
            view.put("documentIds", new ArrayList<>(documentIds));
            view.put("documentTitles", new ArrayList<>(documentTitles));
            view.put("confidence", confidence);
            return view;
        }
    }

    private List<KnowledgeGraphEntity> extract(Map<String, KnowledgeGraphEntity> entities, Long documentId, Long chunkId, String type, List<String> terms, String text) {
        List<KnowledgeGraphEntity> found = new ArrayList<>();
        for (String term : terms) if (text.contains(term)) found.add(findOrInsert(entities, documentId, chunkId, type, term, 0.78D));
        return found;
    }

    private KnowledgeGraphEntity findOrInsert(Map<String, KnowledgeGraphEntity> entities, Long documentId, Long chunkId, String type, String name, double confidence) {
        String normalized = normalize(name);
        String key = type + ":" + normalized;
        KnowledgeGraphEntity existing = entities.get(key);
        if (existing != null) return existing;
        KnowledgeGraphEntity entity = entity(documentId, chunkId, type, name, confidence);
        entityMapper.insert(entity);
        entities.put(key(entity), entity);
        return entity;
    }

    private KnowledgeGraphEntity entity(Long documentId, Long chunkId, String type, String name, double confidence) {
        KnowledgeGraphEntity entity = new KnowledgeGraphEntity();
        entity.setDocumentId(documentId);
        entity.setSourceChunkId(chunkId);
        entity.setEntityType(type);
        entity.setEntityName(name);
        entity.setNormalizedName(normalize(name));
        entity.setConfidence(confidence);
        entity.setMetadataJson("{}");
        entity.setDeleted(0);
        return entity;
    }

    private void relation(Long documentId, Long chunkId, KnowledgeGraphEntity subject, String predicate, KnowledgeGraphEntity object, double confidence) {
        if (subject == null || object == null || subject.getId() == null || object.getId() == null || subject.getId().equals(object.getId())) return;
        KnowledgeGraphRelation existing = relationMapper.selectOne(new LambdaQueryWrapper<KnowledgeGraphRelation>()
                .eq(KnowledgeGraphRelation::getDocumentId, documentId)
                .eq(KnowledgeGraphRelation::getSubjectEntityId, subject.getId())
                .eq(KnowledgeGraphRelation::getPredicate, predicate)
                .eq(KnowledgeGraphRelation::getObjectEntityId, object.getId()));
        if (existing != null) return;
        KnowledgeGraphRelation relation = new KnowledgeGraphRelation();
        relation.setDocumentId(documentId);
        relation.setSourceChunkId(chunkId);
        relation.setSubjectEntityId(subject.getId());
        relation.setPredicate(predicate);
        relation.setObjectEntityId(object.getId());
        relation.setConfidence(confidence);
        relation.setDeleted(0);
        relationMapper.insert(relation);
    }

    private String key(KnowledgeGraphEntity entity) { return entity.getEntityType() + ":" + entity.getNormalizedName(); }

    private Set<String> querySignals(String query) {
        Set<String> signals = new LinkedHashSet<>();
        String text = query == null ? "" : query;
        for (String term : FAULT_TERMS) if (text.contains(term)) signals.add(normalize(term));
        for (String term : COMPONENT_TERMS) if (text.contains(term)) signals.add(normalize(term));
        for (String term : ACTION_TERMS) if (text.contains(term)) signals.add(normalize(term));
        Matcher matcher = MODEL_PATTERN.matcher(text.toUpperCase(Locale.ROOT));
        while (matcher.find()) signals.add(normalize(matcher.group()));
        return signals;
    }

    private String normalize(String value) {
        return value == null ? "" : Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("\\s+", "").strip();
    }
}
