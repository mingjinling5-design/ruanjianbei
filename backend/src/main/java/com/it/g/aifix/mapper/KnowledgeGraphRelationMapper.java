package com.it.g.aifix.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.it.g.aifix.entity.KnowledgeGraphRelation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface KnowledgeGraphRelationMapper extends BaseMapper<KnowledgeGraphRelation> {

    /**
     * 关系自身、起点实体、终点实体及其来源文档都必须是有效的已审核数据。
     */
    @Select("""
            <script>
            SELECT r.*
            FROM knowledge_graph_relations r
            INNER JOIN knowledge_documents rd ON rd.id = r.document_id
            INNER JOIN knowledge_graph_entities s ON s.id = r.subject_entity_id
            INNER JOIN knowledge_graph_entities o ON o.id = r.object_entity_id
            INNER JOIN knowledge_documents sd ON sd.id = s.document_id
            INNER JOIN knowledge_documents od ON od.id = o.document_id
            WHERE r.deleted = 0
              AND rd.deleted = 0
              AND rd.review_status = 'APPROVED'
              AND s.deleted = 0
              AND o.deleted = 0
              AND sd.deleted = 0
              AND sd.review_status = 'APPROVED'
              AND od.deleted = 0
              AND od.review_status = 'APPROVED'
            <if test="documentId != null">
              AND r.document_id = #{documentId}
            </if>
            ORDER BY r.confidence DESC, r.id ASC
            </script>
            """)
    List<KnowledgeGraphRelation> selectApprovedRelations(@Param("documentId") Long documentId);
}
