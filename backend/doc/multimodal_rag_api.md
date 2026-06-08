# 多模态 RAG 当前接口文档

更新时间：2026-06-06  
适用范围：维修手册图片资产、文本/图片描述混合检索、前后端联调与 Postman/Apifox 调试。  
完整 4 大核心域接口以 `doc/ai_core_api_contract.md` 为准，本文件只展开多模态 RAG 细节。

## 1. 通用约定

- 统一响应：`ApiResponse<T>`。
- 鉴权：请求携带 `Authorization: Bearer <JWT>`。
- 图片资产接口返回 `KnowledgeDocumentImageResponse`，不直接暴露数据库实体。
- 文本 chunk 与图片描述分 collection：
  - `MILVUS_COLLECTION` 默认 `aifix_knowledge_chunks_text_embedding_v4_1024`
  - `MILVUS_IMAGE_COLLECTION` 默认 `aifix_knowledge_images_text_embedding_v4_1024`
- 当前实现只对维修手册图片的 `description/searchableText` 做文本向量化检索，不做原始图片视觉向量。
- embedding 默认模型为 `text-embedding-v4`，维度默认 `1024`。

## 2. 图片资产接口

### 2.1 查询文档图片列表

`GET /api/knowledge/documents/{documentId}/images`

响应：

```json
{
  "code": 200,
  "message": "成功",
  "data": [
    {
      "id": 1,
      "documentId": 12,
      "chunkId": 34,
      "imageKey": "doc-12-page-3-img-1",
      "imageUrl": "/files/document-images/doc-12/page-3-img-1.png",
      "fileName": "page-3-img-1.png",
      "pageNo": 3,
      "imageIndex": 1,
      "chapterTitle": null,
      "sectionTitle": null,
      "imageType": "MARKING_DIAGRAM",
      "description": "图片描述...",
      "searchableText": "用于检索的图片描述文本...",
      "relatedChunkIdsJson": "[34]",
      "metadataJson": "{}",
      "vectorId": "img-1",
      "vectorStatus": "INDEXED",
      "parseStatus": "PARSED",
      "errorMessage": null,
      "createdAt": "2026-05-21T10:00:00",
      "updatedAt": "2026-05-21T10:01:00"
    }
  ]
}
```

### 2.2 查询图片详情

`GET /api/knowledge/images/{imageId}`

`data` 为单个 `KnowledgeDocumentImageResponse`。

### 2.3 重新生成图片描述

`POST /api/knowledge/images/{imageId}/describe`

角色：`REVIEWER` 或 `ADMINISTRATOR`

行为：

- 读取已存储图片资产。
- 调用当前配置的图片描述模型。
- 刷新 `description`、`imageType`、`searchableText`、`parseStatus`。
- 将 `vectorStatus` 置回待索引状态，等待或手动执行 reindex。

### 2.4 重新索引图片描述向量

`POST /api/knowledge/images/{imageId}/reindex`

角色：`REVIEWER` 或 `ADMINISTRATOR`

行为：

- 优先使用 `searchableText`，为空时回退到 `description`。
- 使用 `text-embedding-v4` 生成向量。
- upsert 到图片描述向量集合。
- 更新 `vectorId`、`vectorStatus`、`errorMessage`。

## 3. 混合检索接口

### 3.1 请求

`POST /api/knowledge/search/hybrid`

角色：`USER`、`REVIEWER`、`ADMINISTRATOR`

```json
{
  "text": "凸轮轴正时标记怎么对齐，注意哪些扭矩值？",
  "deviceModel": "DX-2025",
  "topK": 5,
  "imageTopK": 3
}
```

字段：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `text` | String | 是 | 检索问题，不能为空 |
| `deviceModel` | String | 否 | 设备型号过滤；后端会尝试匹配真实 `devices` 表 |
| `topK` | Integer | 否 | 文本证据数量，默认 5，最大 20 |
| `imageTopK` | Integer | 否 | 图片证据数量，默认 3，最大 20 |

### 3.2 响应

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "queryText": "凸轮轴正时标记怎么对齐，注意哪些扭矩值？\ndeviceModel: DX-2025",
    "textEvidences": [],
    "imageEvidences": [],
    "mergedEvidences": [],
    "confidence": 0.0
  }
}
```

`HybridRetrievalResponse`：

| 字段 | 说明 |
| --- | --- |
| `queryText` | 实际用于检索的文本；传入 `deviceModel` 时会拼接型号信息 |
| `textEvidences` | 文本 chunk 候选，包含向量、关键词、图片关联文本等来源 |
| `imageEvidences` | 图片描述候选，包含图片描述向量、关键词、文本关联图片等来源 |
| `mergedEvidences` | 合并去重后的最终候选；rerank 成功时按 rerank 排序，失败时按召回分排序 |
| `confidence` | top evidence 置信度，取 rerank 或召回分，范围按 0.0-1.0 处理 |

`RagEvidence`：

| 字段 | 说明 |
| --- | --- |
| `evidenceType` | `TEXT` 或 `IMAGE` |
| `documentId` | 知识文档 ID |
| `chunkId` | 文本 chunk ID |
| `imageId` | 图片资产 ID |
| `title` | 知识文档标题 |
| `content` | 文本片段或图片 `description/searchableText` |
| `imageUrl` | 图片访问地址，仅图片证据通常有值 |
| `pageNo` | 手册页码 |
| `score` | 召回融合分，rerank 不覆盖该字段 |
| `sourceLocation` | 前端可点击溯源位置，包含文档、chunk、图片、页码、sourceUrl、viewerUrl 等 |
| `metadata` | 检索元数据 |

常见 `metadata`：

| 字段 | 说明 |
| --- | --- |
| `source` | `text_vector`、`image_vector`、`keyword_text`、`keyword_image`、`text_related_image`、`image_related_text` |
| `retrievalScore` | 召回融合分，与 `score` 语义一致 |
| `candidateId` | rerank 候选 ID，如 `TEXT:34`、`IMAGE:7` |
| `rerankScore` | rerank 分数，仅 rerank provider 成功时出现 |
| `rerankRank` | rerank 名次，仅 rerank provider 成功时出现 |
| `exactMatch` | 精确召回命中标记 |
| `locator` | 文本 chunk 的页码、偏移、bbox、sourceUrl、viewerUrl 等定位信息 |
| `sourceLocation` | 与顶层 `sourceLocation` 对齐的溯源结构 |
| `imageType` | 图片类型 |
| `chapterTitle` | 图片所在章节 |
| `sectionTitle` | 图片所在小节 |

### 3.3 真实检索链路

当前 `HybridRetrievalService` 的主要步骤：

1. 使用 embedding 模型生成 query 向量。
2. 检索文本 chunk 向量集合。
3. 检索图片描述向量集合。
4. 根据命中文本查找关联图片。
5. 根据命中图片查找关联文本。
6. 使用本地/MySQL 关键词召回增强文本和图片候选。
7. 使用精确匹配召回补强型号、扭矩、错误码等确定性证据。
8. 对候选按向量、关键词和精确召回信号融合去重。
9. 根据文本证据页码对图片证据做关联过滤；用户明确问图、位置、示意等时保留更多图片候选。
10. 调用 DashScope/Qwen rerank；失败或关闭时按召回融合分降级。
11. 真实 rerank 置信度低于阈值且没有关键词/精确召回等确定性证据时，返回空证据，避免无依据回答。

关键词召回只作为补充召回，重点增强型号、零件号、扭矩值、标记符号等精确线索，不替代向量检索。

### 3.4 降级行为

- query 为空时返回空证据列表。
- embedding 或向量库调用失败时，文本侧尝试 fallback 搜索。
- 文本向量无结果时，文本侧继续尝试 fallback 搜索。
- 图片向量检索失败时，图片向量候选为空，但不会中断文本检索。
- 关键词检索失败时，对应关键词候选为空，不影响向量候选。
- rerank provider 为 `none`、返回空结果或调用异常时，`mergedEvidences` 按 `score/retrievalScore` 降级排序。
- `RagEvidence.score` 和 `metadata.retrievalScore` 保留召回融合分；`metadata.rerankScore` 只用于展示和解释排序，不能覆盖召回分。
- 真实 rerank 启用且 top confidence 低于 `0.35`，同时没有确定性召回证据时，结果会降级为空证据列表。

## 4. 最小联调样例

```bash
curl -X POST "http://localhost:8080/api/knowledge/search/hybrid" \
  -H "Authorization: Bearer <JWT>" \
  -H "Content-Type: application/json" \
  -d '{
    "text": "DX-2025 控制柜 E03 温升报警先检查哪里？",
    "deviceModel": "DX-2025",
    "topK": 5,
    "imageTopK": 3
  }'
```

验收点：

- `code` 为 `200`。
- `data.queryText` 存在。
- 有知识数据时，`textEvidences`、`imageEvidences` 或 `mergedEvidences` 至少一项有结果。
- 图片证据应包含 `imageId`、`imageUrl`、`content`。
- 可点击溯源时应包含 `sourceLocation.viewerUrl` 或 `sourceLocation.sourceUrl`。
- rerank 成功时 `mergedEvidences[].metadata.rerankScore` 存在；rerank 降级时该字段可以不存在，但结果仍按召回分返回。
