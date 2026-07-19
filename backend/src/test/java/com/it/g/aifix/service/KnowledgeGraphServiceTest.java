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
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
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
                .contains("DX-2025", "温升", "振动", "轴承", "检查", "更换", "复测");
        assertThat(relations).extracting(KnowledgeGraphRelation::getPredicate)
                .contains("APPLIES_TO", "DESCRIBES", "RELATED_COMPONENT", "RECOMMENDS_ACTION");
        assertThat(result.get("entityCount")).isEqualTo(entities.size());
    }
}
