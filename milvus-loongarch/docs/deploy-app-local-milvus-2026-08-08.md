# 应用部署：后端接入龙芯本机原生 Milvus（2026-08-08）

本文记录把仓库 `frontend` 分支最新版（`a81a04b`）部署到龙芯生产环境，并让后端接入**本机原生编译的 Milvus** 的完整过程与回滚方法。

## 1. 目标环境

| 项 | 值 |
|---|---|
| 机器 | `***REMOVED***`（SSH -p ***REMOVED***），LoongArch64 + 银河麒麟 V11 |
| 应用部署 | `/opt/aifix/current` → `releases/20260808-1145-frontend-latest` |
| 服务 | systemd `aifix.service`（jar，127.0.0.1:8080）+ nginx（127.0.0.1:5173 前端） |
| 本地向量库 | 本机原生 Milvus standalone（19530/9091，POC 实例，未替换/未清数据） |
| 其它本地依赖 | MariaDB（3306）、Redis（6379） |

## 2. 发布流程（已执行）

```bash
# 本地（Windows）
git -C ruanjianbei archive --format=tar.gz --prefix=ruanjianbei/ -o frontend-latest.tar.gz frontend
# SFTP 上传到龙芯 /tmp/ruanjianbei-frontend-a81a04b.tar.gz

# 龙芯
tar -xzf /tmp/ruanjianbei-frontend-a81a04b.tar.gz -C /home/vmuser/ruanjianbei-latest
cd /home/vmuser/ruanjianbei-latest/ruanjianbei/backend
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-17.0.18.8-8.p01.ky11.loongarch64 mvn -DskipTests package
cd ../frontend && npm ci --no-audit --no-fund && VITE_API_BASE_URL=/api VITE_USE_MOCK=false npm run build

# 发布目录 + 切换
TS=$(date +%Y%m%d-%H%M)
REL=/opt/aifix/releases/${TS}-frontend-latest
mkdir -p "$REL/backend" "$REL/frontend"
cp backend/target/Aifix-0.0.1-SNAPSHOT.jar "$REL/backend/"
cp -R frontend/dist/. "$REL/frontend/"
chown -R aifix:aifix "$REL"
ln -sfn "$REL" /opt/aifix/current
systemctl restart aifix
```

## 3. 本地 Milvus 适配（关键环境变量）

`/opt/aifix/shared/aifix.env`（修改前已备份为 `aifix.env.bak-<ts>-pre-local-milvus`，原 Zilliz 配置保留在备份中）：

```ini
MILVUS_URI="http://127.0.0.1:19530"
MILVUS_TOKEN="local-milvus-placeholder"
MILVUS_DATABASE="default"
MILVUS_COLLECTION="aifix_knowledge_chunks_text_embedding_v4_1024"
MILVUS_IMAGE_COLLECTION="aifix_knowledge_images_text_embedding_v4_1024"
MILVUS_AUTO_CREATE_COLLECTION="true"
```

> ⚠️ 为什么有占位 token：`StartupSafetyCheck` 在 prod 环境强校验 `MILVUS_TOKEN` 非空；
> 本机 Milvus 未开启鉴权，会忽略该 token，所以占位值即可通过校验且不影响连接。

## 4. 预建集合（与应用 schema 完全一致）

应用在首次写入时才自动建集合，健康检查会先报 `MISSING`。为让健康直接 `UP`，按 `MilvusVectorStoreService` / `MilvusImageVectorStoreService` 的 `createCollection` 代码用 REST v2 预建：

- 公共字段：`id`(VarChar, 主键, max 128)、`embedding`(FloatVector, **1024 维**)、`document_id`/`chunk_id`/`device_id`(Int64)、`file_name`(255)/`file_type`(30)/`source_type`(50)/`section_title`(255)/`bbox`(1024)/`source_url`(768)/`viewer_url`(768)(VarChar)
- 文本集合额外：`chunk_text`(VarChar 4096)、`chunk_index`(Int64)、`page_number`(Int64)
- 图片集合额外：`image_id`(Int64)、`page_no`(Int64)、`image_url`(1024)、`image_type`(128)、`description`(4096)、`searchable_text`(8192)
- 索引：`embedding` 使用 `AUTOINDEX`，`COSINE`，索引名 `idx_embedding`；`enableDynamicField=true`
- 执行：`POST /v2/vectordb/collections/create` 后 `POST /v2/vectordb/collections/load`

## 5. 验证结果（2026-08-08）

- `GET /api/health`：`status=UP`；`milvusText`/`milvusImage` 均 `UP`，`endpoint=http://127.0.0.1:19530`，`exists=true`
- `curl http://127.0.0.1:5173/`：200，返回前端 index.html
- 本地 Milvus：19530/9091 监听，进程 PID 未变；etcd 前缀 `by-dev-loongarch-connectivity` 键数为新增集合元数据（未删除任何键）
- `rdb_data/`、`milvus-data/` 目录时间戳未变——**未覆盖本地向量数据库**

## 6. 以图搜图（视觉向量）扩展配置（新部署）

在 `/opt/aifix/shared/aifix.env` 增加（密钥复用 `DASHSCOPE_API_KEY`，不新增明文密钥入库）：

```ini
# 以图搜图：DashScope qwen2.5-vl-embedding（HTTP，跨架构；注：官方无 multimodal-embedding-v3，可选 qwen2.5-vl-embedding / qwen3-vl-embedding / multimodal-embedding-v1 等），1024 维独立视觉集合
AIFIX_AI_VISUAL_EMBEDDING_PROVIDER="dashscope"
VISUAL_EMBEDDING_BASE_URL="https://dashscope.aliyuncs.com/api/v1/services/embeddings/multimodal-embedding/multimodal-embedding"
VISUAL_EMBEDDING_MODEL="qwen2.5-vl-embedding"
VISUAL_EMBEDDING_DIMENSIONS="1024"
AIFIX_AI_VISUAL_EMBEDDING_FALLBACK_TO_DESCRIPTION="true"
MILVUS_VISUAL_IMAGE_COLLECTION="aifix_knowledge_images_visual_1024"
```

- 新增**独立视觉集合** `aifix_knowledge_images_visual_1024`（FloatVector 1024 / COSINE / AUTOINDEX / enableDynamicField=true），字段与现有图片集合一致：`id/embedding/document_id/image_id/chunk_id/device_id/page_no/image_url/file_name/file_type/source_type/image_type/section_title/description/searchable_text`。首次视觉索引写入时自动建集合，**不会覆盖/清空**现有描述向量集合与数据。
- 视觉向量与描述文本向量属于不同向量空间，查询接口 `POST /api/knowledge/search/image` 只搜视觉集合；视觉模型不可用或集合为空时按 `AIFIX_AI_VISUAL_EMBEDDING_FALLBACK_TO_DESCRIPTION=true` 自动回退描述向量检索（图片先云视觉描述，再 bge-m3 文本检索）。
- 重解析/reindex 与描述向量同生命周期：`IMAGE_INDEX` 任务同步写视觉向量，删除文档时同步删除视觉向量。
- `/api/health` 新增 `milvusVisualImage` 组件；该组件缺失/不可用**不影响**整体 `status=UP`（视觉检索是增量能力）。
## 7. 回滚

```bash
# 1) 恢复环境变量备份
cp /opt/aifix/shared/aifix.env.bak-<ts>-pre-local-milvus /opt/aifix/shared/aifix.env
# 2) 切回旧 release
ln -sfn /opt/aifix/releases/20260719-2318-knowledge-search /opt/aifix/current
# 3) 重启
systemctl restart aifix
```