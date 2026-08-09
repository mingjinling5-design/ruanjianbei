package com.it.g.aifix.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.it.g.aifix.entity.KnowledgeGraphEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface KnowledgeGraphEntityMapper extends BaseMapper<KnowledgeGraphEntity> {

    /**
     * 图谱只面向仍然有效且已审核通过的知识文档。
     * 过滤放在 SQL 层，避免图谱接口把被驳回/软删除文档的旧实体带回前端。
     */
    @Select("""
            <script>
            SELECT e.*
            FROM knowledge_graph_entities e
            INNER JOIN knowledge_documents d ON d.id = e.document_id
            WHERE e.deleted = 0
              AND d.deleted = 0
              AND d.review_status = 'APPROVED'
            <if test="documentId != null">
              AND e.document_id = #{documentId}
            </if>
            <if test="keyword != null and keyword != ''">
              AND (
                e.entity_name LIKE CONCAT('%', #{keyword}, '%') ESCAPE '\\\\'
                OR e.normalized_name LIKE CONCAT('%', #{normalizedKeyword}, '%') ESCAPE '\\\\'
              )
            </if>
            ORDER BY e.confidence DESC, e.id ASC
            </script>
            """)
    List<KnowledgeGraphEntity> selectApprovedEntities(
            @Param("documentId") Long documentId,
            @Param("keyword") String keyword,
            @Param("normalizedKeyword") String normalizedKeyword
    );
}
