# Multimodal RAG API

This document describes phase 9 backend APIs for knowledge-document image assets and text-image RAG retrieval debugging.

## Common Rules

- Base response: `ApiResponse<T>`
- Auth: same as existing `/api/knowledge/**` APIs. Requests must carry `Authorization: Bearer <token>` unless explicitly excluded by the global auth interceptor.
- Image asset APIs return DTOs, not database entities.
- Image vectors use the image collection configured by `MILVUS_IMAGE_COLLECTION`, default `aifix_knowledge_images`.

## 1. List Document Images

`GET /api/knowledge/documents/{documentId}/images`

Path parameters:

| Name | Type | Required | Description |
| --- | --- | --- | --- |
| `documentId` | Long | Yes | Knowledge document id |

Response:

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
      "description": "...",
      "searchableText": "...",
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

## 2. Get Image Detail

`GET /api/knowledge/images/{imageId}`

Path parameters:

| Name | Type | Required | Description |
| --- | --- | --- | --- |
| `imageId` | Long | Yes | Image asset id |

Response `data` is one `KnowledgeDocumentImageResponse`.

## 3. Regenerate Image Description

`POST /api/knowledge/images/{imageId}/describe`

Role requirement: `REVIEWER` or `ADMINISTRATOR`.

Behavior:

- Reads the stored image asset.
- Calls the configured `ImageDescriptionService`.
- Refreshes `description`, `imageType`, `searchableText`, `parseStatus`.
- Sets `vectorStatus` back to `NOT_INDEXED` so the asset can be reindexed.

Response `data` is the updated `KnowledgeDocumentImageResponse`.

## 4. Reindex One Image

`POST /api/knowledge/images/{imageId}/reindex`

Role requirement: `REVIEWER` or `ADMINISTRATOR`.

Behavior:

- Embeds `searchableText`, falling back to `description`.
- Upserts the vector into the configured image vector collection.
- Updates `vectorId`, `vectorStatus`, and `errorMessage`.

Response `data` is the updated `KnowledgeDocumentImageResponse`.

## 5. Hybrid Text-Image Retrieval Debug

`POST /api/knowledge/search/hybrid`

Role requirement: `USER`, `REVIEWER`, or `ADMINISTRATOR`.

Request:

```json
{
  "text": "凸轮轴正时标记怎么对齐",
  "deviceModel": "xxx",
  "topK": 5,
  "imageTopK": 3
}
```

Response:

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "queryText": "凸轮轴正时标记怎么对齐\ndeviceModel: xxx",
    "textEvidences": [],
    "imageEvidences": [],
    "mergedEvidences": []
  }
}
```

`RagEvidence.metadata.retrievalScore` keeps the retrieval fusion score. `RagEvidence.metadata.rerankScore` is only used for rerank display when the rerank provider returns a score.
