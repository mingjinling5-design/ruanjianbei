package com.it.g.aifix.service;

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
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeGraphServiceTest {
    @Test
    void rebuildExtractsDeviceFaultComponentAndActionRelations() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        KnowledgeGraphEntityMapper entityMapper = mock(KnowledgeGraphEntityMapper.class);
        KnowledgeGraphRelationMapper relationMapper = mock(KnowledgeGraphRelationMapper.class);

        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("DX-2025 电机检修手册");
        document.setDeviceId(3L);
        document.setReviewStatus("APPROVED");
        document.setDeleted(0);
        when(documentMapper.selectById(10L)).thenReturn(document);

        Device device = new Device();
        device.setId(3L);
        device.setDeviceModel("DX-2025");
        when(deviceMapper.selectById(3L)).thenReturn(device);

        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(20L);
        chunk.setDocumentId(10L);
        chunk.setChunkIndex(0);
        chunk.setChunkText("DX-2025 电机轴承出现温升和振动，应先断电检查，必要时更换轴承并复测。");
        when(chunkMapper.selectList(any())).thenReturn(List.of(chunk));
        when(relationMapper.selectOne(any())).thenReturn(null);

        AtomicLong entityId = new AtomicLong(1L);
        List<KnowledgeGraphEntity> entities = new ArrayList<>();
        doAnswer(invocation -> {
            KnowledgeGraphEntity value = invocation.getArgument(0);
            value.setId(entityId.getAndIncrement());
            entities.add(value);
            return 1;
        }).when(entityMapper).insert(any(KnowledgeGraphEntity.class));

        AtomicLong relationId = new AtomicLong(1L);
        List<KnowledgeGraphRelation> relations = new ArrayList<>();
        doAnswer(invocation -> {
            KnowledgeGraphRelation value = invocation.getArgument(0);
            value.setId(relationId.getAndIncrement());
            relations.add(value);
            return 1;
        }).when(relationMapper).insert(any(KnowledgeGraphRelation.class));
        when(relationMapper.selectCount(any())).thenAnswer(invocation -> (long) relations.size());

        KnowledgeGraphService service = new KnowledgeGraphService(documentMapper, chunkMapper, deviceMapper, entityMapper, relationMapper);
        var result = service.rebuildDocument(10L);

        assertThat(entities).extracting(KnowledgeGraphEntity::getEntityType)
                .contains("DOCUMENT", "DEVICE", "FAULT", "COMPONENT", "ACTION");
        assertThat(entities).extracting(KnowledgeGraphEntity::getEntityName)
                .contains("DX-2025 电机检修手册", "DX-2025", "温升", "振动", "轴承", "检查", "更换", "复测");
        assertThat(relations).extracting(KnowledgeGraphRelation::getPredicate)
                .contains("APPLIES_TO", "DESCRIBES", "RELATED_COMPONENT", "RECOMMENDS_ACTION");
        assertThat(result.get("entityCount")).isEqualTo(entities.size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void graphFiltersUnapprovedDocumentsAndAggregatesSameTypeAndNameAcrossDocuments() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        KnowledgeGraphEntityMapper entityMapper = mock(KnowledgeGraphEntityMapper.class);
        KnowledgeGraphRelationMapper relationMapper = mock(KnowledgeGraphRelationMapper.class);

        KnowledgeDocument approvedOne = document(1L, "Approved one", "APPROVED", 0);
        KnowledgeDocument approvedTwo = document(2L, "Approved two", "APPROVED", 0);
        KnowledgeDocument rejected = document(3L, "Rejected", "REJECTED", 0);
        Map<Long, KnowledgeDocument> documents = Map.of(
                1L, approvedOne,
                2L, approvedTwo,
                3L, rejected
        );
        when(documentMapper.selectBatchIds(any())).thenAnswer(invocation -> {
            Collection<Long> ids = invocation.getArgument(0);
            return ids.stream().map(documents::get).filter(java.util.Objects::nonNull).toList();
        });

        List<KnowledgeGraphEntity> entities = List.of(
                entity(11L, 1L, "DOCUMENT", "??????????", 1.0D),
                entity(12L, 1L, "FAULT", "overheat", 0.78D),
                entity(13L, 1L, "COMPONENT", "bearing", 0.78D),
                entity(21L, 2L, "DOCUMENT", "Approved two", 1.0D),
                entity(22L, 2L, "FAULT", "overheat", 0.81D),
                entity(23L, 2L, "COMPONENT", "bearing", 0.84D),
                entity(31L, 3L, "FAULT", "rejected fault", 0.99D)
        );
        when(entityMapper.selectApprovedEntities(null, null, null)).thenReturn(entities);

        List<KnowledgeGraphRelation> relations = List.of(
                relation(101L, 1L, 11L, "DESCRIBES", 12L, 0.82D),
                relation(102L, 1L, 12L, "RELATED_COMPONENT", 13L, 0.72D),
                relation(103L, 2L, 21L, "DESCRIBES", 22L, 0.83D),
                relation(104L, 2L, 22L, "RELATED_COMPONENT", 23L, 0.73D),
                relation(105L, 3L, 31L, "DESCRIBES", 31L, 0.99D)
        );
        when(relationMapper.selectApprovedRelations(null)).thenReturn(relations);

        KnowledgeGraphService service = new KnowledgeGraphService(documentMapper, chunkMapper, deviceMapper, entityMapper, relationMapper);
        Map<String, Object> result = service.graph(null, null, 9999);
        List<Map<String, Object>> nodes = (List<Map<String, Object>>) result.get("nodes");
        List<Map<String, Object>> edges = (List<Map<String, Object>>) result.get("edges");

        assertThat(nodes).extracting(node -> node.get("name"))
                .contains("Approved one", "Approved two", "overheat", "bearing")
                .doesNotContain("rejected fault");
        assertThat(nodes).filteredOn(node -> "COMPONENT".equals(node.get("type"))
                        && "bearing".equals(node.get("name")))
                .hasSize(1);
        assertThat(nodes).filteredOn(node -> "FAULT".equals(node.get("type"))
                        && "overheat".equals(node.get("name")))
                .hasSize(1);
        assertThat(edges).filteredOn(edge -> "RELATED_COMPONENT".equals(edge.get("predicate")))
                .hasSize(1);
        assertThat(result.get("availableNodes")).isEqualTo(4);
        verify(entityMapper).selectApprovedEntities(null, null, null);
        verify(relationMapper).selectApprovedRelations(null);
    }

    private static KnowledgeDocument document(Long id, String title, String status, int deleted) {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(id);
        document.setTitle(title);
        document.setReviewStatus(status);
        document.setDeleted(deleted);
        return document;
    }

    private static KnowledgeGraphEntity entity(Long id, Long documentId, String type, String name, double confidence) {
        KnowledgeGraphEntity entity = new KnowledgeGraphEntity();
        entity.setId(id);
        entity.setDocumentId(documentId);
        entity.setEntityType(type);
        entity.setEntityName(name);
        entity.setNormalizedName(name);
        entity.setConfidence(confidence);
        entity.setDeleted(0);
        return entity;
    }

    private static KnowledgeGraphRelation relation(
            Long id,
            Long documentId,
            Long subjectId,
            String predicate,
            Long objectId,
            double confidence
    ) {
        KnowledgeGraphRelation relation = new KnowledgeGraphRelation();
        relation.setId(id);
        relation.setDocumentId(documentId);
        relation.setSubjectEntityId(subjectId);
        relation.setPredicate(predicate);
        relation.setObjectEntityId(objectId);
        relation.setConfidence(confidence);
        relation.setDeleted(0);
        return relation;
    }
}
