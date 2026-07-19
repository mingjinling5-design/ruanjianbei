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
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
        int max = limit == null || limit < 1 ? 100 : Math.min(limit, 500);
        LambdaQueryWrapper<KnowledgeGraphEntity> wrapper = new LambdaQueryWrapper<KnowledgeGraphEntity>()
                .eq(KnowledgeGraphEntity::getDeleted, 0)
                .orderByDesc(KnowledgeGraphEntity::getConfidence)
                .last("LIMIT " + max);
        if (documentId != null) wrapper.eq(KnowledgeGraphEntity::getDocumentId, documentId);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(q -> q.like(KnowledgeGraphEntity::getEntityName, keyword.strip()).or().like(KnowledgeGraphEntity::getNormalizedName, normalize(keyword)));
        }
        List<KnowledgeGraphEntity> nodes = entityMapper.selectList(wrapper);
        Set<Long> ids = nodes.stream().map(KnowledgeGraphEntity::getId).collect(java.util.stream.Collectors.toSet());
        List<KnowledgeGraphRelation> edges = ids.isEmpty() ? List.of() : relationMapper.selectList(new LambdaQueryWrapper<KnowledgeGraphRelation>()
                .eq(KnowledgeGraphRelation::getDeleted, 0)
                .in(KnowledgeGraphRelation::getSubjectEntityId, ids)
                .in(KnowledgeGraphRelation::getObjectEntityId, ids));
        List<Map<String, Object>> nodeViews = nodes.stream().map(n -> Map.<String, Object>of("id", n.getId(), "type", n.getEntityType(), "name", n.getEntityName(), "documentId", n.getDocumentId(), "confidence", n.getConfidence())).toList();
        List<Map<String, Object>> edgeViews = edges.stream().map(e -> Map.<String, Object>of("id", e.getId(), "source", e.getSubjectEntityId(), "target", e.getObjectEntityId(), "predicate", e.getPredicate(), "documentId", e.getDocumentId(), "confidence", e.getConfidence())).toList();
        return Map.of("nodes", nodeViews, "edges", edgeViews, "totalNodes", nodeViews.size(), "totalEdges", edgeViews.size());
    }

    public List<RagEvidence> searchEvidence(String query, Long deviceId, int limit) {
        String normalizedQuery = normalize(query);
        if (normalizedQuery.isBlank()) return List.of();
        List<KnowledgeGraphEntity> candidates = entityMapper.selectList(new LambdaQueryWrapper<KnowledgeGraphEntity>()
                .eq(KnowledgeGraphEntity::getDeleted, 0)
                .orderByDesc(KnowledgeGraphEntity::getConfidence)
                .last("LIMIT 300"));
        List<KnowledgeGraphEntity> matches = candidates.stream()
                .filter(entity -> normalizedQuery.contains(entity.getNormalizedName())
                        || entity.getNormalizedName().contains(normalizedQuery)
                        || querySignals(query).contains(entity.getNormalizedName()))
                .limit(Math.min(Math.max(limit, 1), 20))
                .toList();
        List<RagEvidence> results = new ArrayList<>();
        for (KnowledgeGraphEntity match : matches) {
            KnowledgeDocument document = documentMapper.selectById(match.getDocumentId());
            if (document == null || !"APPROVED".equalsIgnoreCase(document.getReviewStatus())) continue;
            if (deviceId != null && !deviceId.equals(document.getDeviceId())) continue;
            List<KnowledgeGraphRelation> relations = relationMapper.selectList(new LambdaQueryWrapper<KnowledgeGraphRelation>()
                    .eq(KnowledgeGraphRelation::getDeleted, 0)
                    .and(q -> q.eq(KnowledgeGraphRelation::getSubjectEntityId, match.getId()).or().eq(KnowledgeGraphRelation::getObjectEntityId, match.getId()))
                    .orderByDesc(KnowledgeGraphRelation::getConfidence)
                    .last("LIMIT 5"));
            if (relations.isEmpty()) {
                results.add(evidence(document, match, null));
            } else {
                for (KnowledgeGraphRelation relation : relations) {
                    Long otherId = match.getId().equals(relation.getSubjectEntityId()) ? relation.getObjectEntityId() : relation.getSubjectEntityId();
                    KnowledgeGraphEntity other = entityMapper.selectById(otherId);
                    if (other != null) results.add(evidence(document, match, relation.getPredicate() + " → " + other.getEntityName()));
                }
            }
        }
        return results.stream().limit(Math.min(Math.max(limit, 1), 20)).toList();
    }

    private RagEvidence evidence(KnowledgeDocument document, KnowledgeGraphEntity entity, String relation) {
        String content = relation == null ? "知识图谱命中实体：" + entity.getEntityName() : "知识图谱关系：" + entity.getEntityName() + " " + relation;
        return new RagEvidence(RagEvidenceType.TEXT, document.getId(), entity.getSourceChunkId(), null, document.getTitle(), content, null, null, 0.62D,
                Map.of("source", "knowledge_graph", "entityType", entity.getEntityType(), "entityName", entity.getEntityName(), "graphRelation", relation == null ? "" : relation));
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
