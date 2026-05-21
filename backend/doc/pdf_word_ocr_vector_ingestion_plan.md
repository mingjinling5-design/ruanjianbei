# PDF/Word/OCR 文本入库与向量检索方案说明

> 日期：2026-05-21  
> 范围：后端知识库文档上传、解析、清洗、审核、分块、向量化、检索与 RAG 接入。  
> 结论先行：当前项目已经具备“文件上传元数据落库、审核流、TXT/AI 反馈文本分块、检索接口、Embedding 能力”的基础骨架，但 PDF/Word/OCR 全文解析和真实向量库写入还没有打通。现阶段更接近“知识库入库流程原型”，还不是完整可用的 RAG 知识库生产链路。

## 1. 当前完成情况

### 1.1 已完成的能力

1. 知识文档上传入口已经存在：`POST /api/knowledge/documents`
   - 接收 `title`、`sourceType`、`deviceId`、`file`。
   - 文件会保存到本地 `aifix.storage.upload-dir`，默认 `storage/uploads`。
   - 文档元数据会写入 `knowledge_documents`。
   - 初始状态为 `review_status=PENDING`、`parse_status=UPLOADED`、`vector_status=NOT_INDEXED`。

2. 知识文档审核入口已经存在：
   - `GET /api/knowledge/documents?reviewStatus=PENDING`
   - `POST /api/knowledge/documents/{id}/approve`
   - `POST /api/knowledge/documents/{id}/reject`
   - 审核通过后会创建 `vector_index_tasks` 任务，并同步调用 `DocumentIndexingService.processDocument(documentId)`。

3. 知识库相关表已经存在：
   - `knowledge_documents`：文档主表。
   - `knowledge_document_chunks`：文档分块表。
   - `vector_index_tasks`：向量化任务表。
   - `audit_records`：文档审核记录表。

4. TXT 文本分块能力已经存在：
   - `DocumentIndexingService` 当前按 `CHUNK_SIZE=800`、`CHUNK_OVERLAP=120` 做字符级滑窗分块。
   - TXT 文件会读取真实内容。
   - AI 反馈审核通过后，会生成 TXT 文档并进入同一套分块/索引流程。

5. Embedding 模型能力已经存在：
   - `POST /api/ai/embedding`
   - 后端通过 DashScope `TextEmbedding` 调用 `text-embedding-v4`。
   - 依赖 `DASHSCOPE_API_KEY`。

6. 知识检索接口已经存在：
   - `POST /api/knowledge/search`
   - 支持 `text`、`deviceModel`、`topK`、可选图片 `image`。
   - `POST /api/knowledge/search` with `Content-Type: application/json`
   - 支持 JSON 字段 `text`、`deviceModel`/`model`、`topK`。

7. 图片辅助检索已经有初步能力：
   - 检索时上传图片后，后端会保存图片并调用视觉模型提取设备型号、故障现象、铭牌文字等信息。
   - 视觉识别结果会拼进检索 query。

### 1.2 尚未真正完成的能力

1. PDF 全文解析未完成。
   - 当前 PDF 审核通过后不会解析 PDF 内容。
   - 只会生成一段“标题、文件名、文件类型、说明”的占位文本。

2. Word 全文解析未完成。
   - `.doc`、`.docx` 当前只识别为 `file_type=WORD`。
   - 没有接 Apache POI、Tika 或 LibreOffice 转换链路。

3. OCR 文本入库未完成。
   - 图片检索时可以调用视觉模型提取图片信息，但“文档入库时对扫描 PDF/图片做 OCR”还没有正式链路。
   - 没有 OCR 任务状态、页码级 OCR 结果、置信度、人工修正字段。

4. 真实向量库写入未完成。
   - `MilvusVectorStoreService.upsertChunks()` 当前只是给分块写入 `vector_id=local-{documentId}-{chunkIndex}`，并把状态标为 `INDEXED`。
   - `VectorStoreService.search(queryVector, ...)` 当前直接返回空列表。
   - 真正起作用的是兜底 `searchByText()`，按字符串包含关系做简单匹配，不是语义向量检索。

5. 向量任务是同步执行，不是可靠后台任务。
   - 审核通过后在请求线程内直接处理。
   - `vector_index_tasks` 表已有，但没有定时调度、重试、死信、并发锁、任务恢复机制。

6. 清洗链路未拆分。
   - 当前没有单独的“抽取文本、清洗文本、切块预览、审核后入向量库”阶段。
   - 一旦后续接入 PDF/Word/OCR，如果直接自动入库，容易把页眉页脚、目录、乱码、表格错列、OCR 误识别内容写入知识库。

## 2. 目标实现链路

建议把完整链路拆成 8 个阶段：

1. 上传原始文件
   - 保存原文件。
   - 写入 `knowledge_documents`。
   - 计算 `content_hash` 做去重。
   - 状态为 `PENDING` 或 `UPLOADED`。

2. 文件类型识别
   - 不只看扩展名，也要看 MIME 和文件头。
   - 支持 PDF、DOC、DOCX、TXT、图片、扫描 PDF。

3. 文本抽取
   - TXT：直接读取 UTF-8，必要时检测编码。
   - PDF：优先用 PDFBox/Tika 提取文本层。
   - DOCX：用 Apache POI 或 Tika 提取段落、表格、标题。
   - DOC：用 POI HWPF 或通过 LibreOffice 转 DOCX/PDF 后解析。
   - 图片/扫描 PDF：调用 OCR 服务。

4. 自动清洗
   - 去页眉页脚、页码、目录噪声、重复空白。
   - 合并断行、修复段落。
   - 删除低价值模板文本。
   - 保留表格结构，转为 Markdown 表或 key-value 文本。
   - 输出清洗报告，包括原始长度、清洗后长度、疑似乱码比例、OCR 低置信片段数。

5. 分块
   - 按标题、章节、段落优先切分。
   - 超长段落再按 token 滑窗切分。
   - 每块保留 metadata：`documentId`、`chunkIndex`、页码、标题路径、设备型号、来源文件、清洗版本。

6. 人工审核
   - 审核对象不应只是原文件元数据，还应包含“抽取/清洗后的文本预览”和“分块预览”。
   - 审核通过后才允许写向量库。
   - 审核驳回时记录原因，并允许重新解析或重新上传。

7. 向量化与入库
   - 对每个 chunk 调用 `EmbeddingModelService.embedText()`。
   - 将 embedding、chunk 文本、metadata 写入 Milvus/DashVector。
   - MySQL chunk 表保存 `vector_id`、`vector_status`。
   - 文档主表保存 `vector_status=INDEXED`、`chunk_count`、`vector_collection`。

8. 检索与 RAG
   - 用户 query 先向量化。
   - 到向量库按相似度召回 topK。
   - 可叠加设备型号过滤、审核状态过滤、关键词重排。
   - 将召回片段拼进 Prompt，再调用 `/api/ai/chat` 或内部 `LanguageModelService` 生成答案。

## 3. 推荐接入的接口

### 3.1 前端已经可以先接的接口

1. 上传知识文档

```http
POST /api/knowledge/documents
Content-Type: multipart/form-data
Authorization: Bearer <JWT>
```

字段：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| title | String | 是 | 文档标题 |
| sourceType | String | 否 | 默认 `UPLOAD` |
| deviceId | Long | 否 | 关联设备 ID |
| file | File | 是 | PDF/Word/TXT/图片文件 |

当前注意点：此接口现在只完成文件保存和元数据落库；PDF/Word/OCR 的真实文本入库还没有完成。

2. 查询知识文档

```http
GET /api/knowledge/documents?reviewStatus=PENDING
Authorization: Bearer <JWT>
```

3. 审核通过

```http
POST /api/knowledge/documents/{id}/approve?remark=审核备注
Authorization: Bearer <JWT>
```

当前注意点：审核通过会触发分块和索引，但 PDF/Word/图片只是占位文本分块，不是原文全文。

4. 审核驳回

```http
POST /api/knowledge/documents/{id}/reject
Content-Type: application/json
Authorization: Bearer <JWT>
```

```json
{
  "reason": "文档内容不完整",
  "remark": "请重新上传清晰版本"
}
```

5. 知识检索

```http
POST /api/knowledge/search
Content-Type: application/json
Authorization: Bearer <JWT>
```

```json
{
  "text": "变频器 E03 报警如何处理",
  "deviceModel": "DX-2025",
  "topK": 5
}
```

当前注意点：目前语义向量检索还未生效，会先尝试 embedding，但向量搜索返回空，最后走本地文本包含匹配。

### 3.2 建议后续新增或强化的接口

1. 文档解析状态查询

```http
GET /api/knowledge/documents/{id}/index-status
```

返回建议：

```json
{
  "documentId": 12,
  "reviewStatus": "PENDING",
  "parseStatus": "PARSED",
  "vectorStatus": "NOT_INDEXED",
  "chunkCount": 18,
  "taskStatus": "SUCCESS",
  "errorMessage": null
}
```

2. 解析文本预览

```http
GET /api/knowledge/documents/{id}/parsed-text
```

用途：给审核员看抽取和清洗后的文本，而不是只看文件名。

3. 分块预览

```http
GET /api/knowledge/documents/{id}/chunks
```

用途：确认每个 chunk 是否完整、有无乱码、有无无意义内容。

4. 重新解析

```http
POST /api/knowledge/documents/{id}/reparse
```

用途：OCR 参数、清洗规则或解析器升级后，对同一原文件重新抽取文本。

5. 重新向量化

```http
POST /api/knowledge/documents/{id}/reindex
```

用途：Embedding 模型、向量库 collection、chunk 规则变更后重建索引。

6. 清洗结果人工修正

```http
PUT /api/knowledge/documents/{id}/parsed-text
Content-Type: application/json
```

```json
{
  "cleanedText": "人工修正后的可入库文本"
}
```

用途：低质量 OCR 或表格错乱时，由审核员修正后再入库。

## 4. PDF/Word/OCR 如何实现

### 4.1 Java 侧解析器建议

1. PDF 文本层解析
   - 推荐：Apache PDFBox 或 Apache Tika。
   - 处理逻辑：先提取文本层；如果文本为空、乱码率高或每页字符数过低，再判定为扫描 PDF，进入 OCR。

2. Word 解析
   - DOCX：Apache POI XWPF 或 Tika。
   - DOC：Apache POI HWPF，或用 LibreOffice headless 统一转 DOCX/PDF 后再解析。
   - 表格：不要直接拼成一行，建议转为 Markdown 表或“字段：值”格式。

3. OCR
   - 方案 A：阿里云 OCR/通义视觉模型，适合和当前 DashScope 技术栈保持一致。
   - 方案 B：PaddleOCR 服务，适合私有化和离线部署。
   - 方案 C：Tesseract，部署简单但中文和工业现场图片效果通常不如前两者。

4. 扫描 PDF
   - 先用 PDFBox 渲染每页为图片。
   - 对每页调用 OCR。
   - OCR 输出按页保存，并保留页码。

### 4.2 数据表建议

当前表能支撑 MVP，但为了生产可控，建议后续补充字段或表：

1. `knowledge_documents`
   - `raw_text_url`：原始抽取文本存储路径。
   - `cleaned_text_url`：清洗后文本存储路径。
   - `clean_status`：清洗状态。
   - `ocr_status`：OCR 状态。
   - `quality_score`：文本质量评分。
   - `parser_version`：解析器版本。
   - `cleaner_version`：清洗规则版本。

2. `knowledge_document_chunks`
   - `page_no`：来源页码。
   - `section_title`：章节标题。
   - `metadata_json`：扩展元数据。
   - `embedding_model`：向量模型名。
   - `embedding_dimension`：向量维度。

3. 新增 `document_parse_tasks`
   - 区分解析任务和向量任务。
   - 支持失败重试、错误定位、耗时统计。

### 4.3 向量库建议

当前类名是 `MilvusVectorStoreService`，但 `soul.md` 中目标技术栈写的是 DashVector。二者需要统一选择：

1. 如果继续用 Milvus：
   - 引入 Milvus Java SDK。
   - collection 字段建议包含 `vector_id`、`document_id`、`chunk_id`、`device_id`、`text`、`metadata_json`、`embedding`。
   - `search(queryVector, deviceId, topK)` 要真正调用 Milvus search。

2. 如果改用 DashVector：
   - 引入 DashVector SDK 或 HTTP API。
   - collection 名继续复用 `aifix_knowledge_chunks`。
   - 每条向量写入 id：`doc_{documentId}_chunk_{chunkIndex}`。
   - metadata 保存 `documentId`、`chunkId`、`deviceId`、`title`、`fileUrl`、`reviewStatus`。

3. 不管用哪个向量库，都需要保证：
   - 只索引 `review_status=APPROVED` 的文档。
   - 删除或驳回时同步删除向量或将向量标记不可检索。
   - 向量库写入成功后再把 MySQL chunk 状态置为 `INDEXED`。
   - MySQL 和向量库之间要允许补偿重试，不能只靠一次请求内成功。

## 5. 自动清洗如何做且尽量不出问题

自动清洗的原则不是“尽可能改写”，而是“保守标准化 + 可追溯 + 可人工覆盖”。建议规则如下：

1. 保留原始文本
   - 原始抽取文本必须留档。
   - 清洗后的文本不能覆盖原始文本。
   - 后续出现答案错误时可以追溯是解析问题、清洗问题还是检索问题。

2. 只做确定性清洗
   - 去除重复空行、页码、页眉页脚、不可见字符。
   - 合并明显断行。
   - 修复全角/半角空格。
   - 删除目录点线，例如 `第一章 ........ 3`。
   - 对 OCR 明显噪声做标记，而不是直接删除大段内容。

3. 不让大模型直接改写知识正文
   - 大模型可以做“质量评估”和“结构化摘要建议”。
   - 不建议让大模型自动重写原始知识后直接入库。
   - 原因：设备检修知识对数字、型号、步骤、阈值敏感，自动改写容易制造事实错误。

4. 表格要结构化
   - Word/PDF 表格不要粗暴拼接。
   - 推荐转为 Markdown 表。
   - 如果表格解析失败，至少转为逐行 key-value。

5. 引入质量评分
   - 字符乱码比例。
   - OCR 平均置信度。
   - 清洗后/清洗前长度比例。
   - 超短 chunk 占比。
   - 重复 chunk 占比。
   - 设备型号、故障码、步骤编号等关键信息是否存在。

6. 设置自动通过门槛
   - 文本层 PDF、DOCX，质量高且来源可信，可以进入“待审核预览”。
   - OCR 文档、扫描 PDF、乱码率高、表格多的文档必须人工确认。
   - 自动清洗失败时，状态置为 `PARSE_FAILED` 或 `CLEAN_FAILED`，不能静默入库。

## 6. 是否需要人工审核

需要。至少在当前项目阶段，知识库入库必须保留人工审核。

原因：

1. 设备检修知识属于高风险业务内容。
   - 错误步骤可能导致误修、停机扩大、甚至安全风险。

2. OCR 和 PDF/Word 解析天然不稳定。
   - 扫描件、斜拍、低清晰度、表格、页眉页脚都会产生错误文本。

3. 向量检索会放大脏数据影响。
   - 一条错误 chunk 入库后，后续问答可能反复召回并生成错误答案。

4. 当前系统已经有审核角色和审核表。
   - 应复用 `REVIEWER` / `ADMINISTRATOR` 角色。
   - 审核通过后再向量化，和现有业务契约一致。

建议的审核分级：

| 数据来源 | 是否必须人工审核 | 说明 |
| --- | --- | --- |
| 用户上传 PDF/Word | 是 | 至少审核清洗文本预览和分块预览 |
| 扫描 PDF/OCR 图片 | 是 | OCR 错误率不可忽略 |
| AI 反馈纠错 | 是 | 当前已实现审核后入库，应保留 |
| 管理员维护的标准 TXT | 建议审核 | 可简化审核，但仍应留痕 |
| 系统内置种子知识 | 可跳过 | 前提是随版本发布并经过线下确认 |

## 7. 推荐后续开发顺序

1. 先补解析器接口，不急着接真实向量库。
   - 新建统一 `DocumentTextExtractor` 抽象。
   - 实现 TXT、PDF、DOCX。
   - 扫描 PDF 先标记为 `OCR_REQUIRED`。

2. 再补清洗和预览。
   - 保存原始抽取文本和清洗后文本。
   - 给审核台返回预览。
   - 审核员能看见“将被入库的内容”。

3. 再接真实向量库。
   - 完成 `VectorStoreService.search(queryVector, ...)` 和 `upsertChunks()` 的真实实现。
   - 保留 `searchByText()` 作为降级方案。

4. 最后做后台任务化。
   - 解析、OCR、Embedding、向量入库都改为任务执行。
   - 审核接口只改状态和投递任务，不阻塞等待全部完成。

## 8. 当前可对外说明的话术

当前后端已经完成知识库入库的基础数据模型和接口骨架：支持文件上传、审核、TXT/AI 反馈文本分块、Embedding 模型调用和知识检索接口。PDF、Word、OCR 的真实正文解析尚未接入；向量库目前是本地状态标记和文本匹配兜底，尚未真正写入 Milvus/DashVector。因此如果前端现在接入，应把它定位为“上传审核与知识库流程联调”，不要宣称已经完成完整 PDF/Word/OCR RAG 检索。

要达到完整可用状态，需要补齐三个核心接口能力：文档解析/清洗预览接口、审核后真实向量入库接口、向量检索召回接口。同时建议保留人工审核，尤其是 OCR 和现场上传文档，避免脏数据直接进入向量库后影响 AI 问答质量。
