# 龙芯本地化：llama.cpp + bge-reranker + bge-m3（2026-08-08）

目标：**rerank 与 embedding 在龙芯本地推理，chat/图片识别仍走云端**，离线时检索+重排闭环可用。

## 1. 部署架构

| 服务 | 模型 | 端口 | 用途 | 接入方式 |
|---|---|---|---|---|
| llama-rerank（systemd） | bge-reranker-v2-m3 Q8_0（582MB，sinjab 转换） | 127.0.0.1:18080 | RAG 重排序 | 后端 `local-http` provider → `POST /rerank` |
| llama-embed（systemd） | bge-m3 Q4_K_M（418MB，1024 维） | 127.0.0.1:18081 | 文本/图片描述向量化 | OpenAI 兼容 `POST /v1/embeddings`（provider=mimo） |

## 2. 构建（LoongArch64，实测）

```bash
# llama.cpp：codeload tarball（github.com 直连失败，codeload 可通）
curl -fL -o llama.cpp.tar.gz https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/heads/master
tar -xzf llama.cpp.tar.gz -C src --strip-components=1
cmake -B build -S src -DCMAKE_BUILD_TYPE=Release -DGGML_NATIVE=OFF -DGGML_LOONGARCH=ON
cmake --build build --target llama-server -j4
```

可用脚本：`scripts/build-llama-cpp-loong64.sh`、`scripts/download-models.sh`。

> 注意：`--pooling` 合法值是 `{none,mean,cls,last,rank}`（**不是 rerank**）；rerank 端点还需要 `--rerank` 开关，否则 `/rerank` 返回 501。

## 3. 服务（systemd，已部署在龙芯）

`/etc/systemd/system/llama-rerank.service`：

```ini
[Service]
User=vmuser
WorkingDirectory=/home/vmuser/llama-cpp
ExecStart=/home/vmuser/llama-cpp/build/bin/llama-server \
  -m /home/vmuser/llama-cpp/models/bge-reranker-v2-m3-Q8_0.gguf \
  --host 127.0.0.1 --port 18080 --pooling rank --ctx-size 2048 \
  --threads 4 --parallel 1 -b 2048 --rerank
Restart=on-failure
```

`/etc/systemd/system/llama-embed.service`：

```ini
[Service]
User=vmuser
WorkingDirectory=/home/vmuser/llama-cpp
ExecStart=/home/vmuser/llama-cpp/build/bin/llama-server \
  -m /home/vmuser/llama-cpp/models/bge-m3-Q4_K_M.gguf \
  --host 127.0.0.1 --port 18081 --embedding --pooling cls \
  --ctx-size 2048 --threads 4 --parallel 1
Restart=on-failure
```

## 4. 后端代码适配（本次新增）

1. `LocalHttpRerankService`（`service/ai/rerank/`）：调用 `POST {base}/rerank`，请求
   `{"query":..., "documents":[...], "top_n":N}`，解析 `results[].index` 与 `relevance_score`/`score`。
2. `AiProperties.Capability` 新增 `baseUrl` 字段（`aifix.ai.rerank.base-url`）。
3. `AiCapabilityConfig`：rerank provider 为 `local-http`/`local-rerank`/`llama` 时返回 `LocalHttpRerankService`。
4. `application.yml`：`rerank.base-url: ${AIFIX_AI_RERANK_BASE_URL:https://***REMOVED***:31780}`（生产龙芯环境由 `/opt/aifix/shared/aifix.env` 覆盖为本机直连地址）。
5. embedding 无需改代码：复用 OpenAI 兼容 provider（`openai-compatible`，旧值 `mimo`），`OpenAiCompatibleModelService.embedText`
   调 `{base}/v1/embeddings`，解析 `data[0].embedding`。

## 5. 龙芯生产环境变量（/opt/aifix/shared/aifix.env）

```ini
AIFIX_AI_RERANK_PROVIDER="local-http"
AIFIX_AI_RERANK_BASE_URL="http://127.0.0.1:18080"
AIFIX_AI_EMBEDDING_PROVIDER="openai-compatible"
OPENAI_EMBEDDING_BASE_URL="http://127.0.0.1:18081/v1"
# chat/vision 保持 qwen（云端）：
AIFIX_AI_CHAT_PROVIDER="qwen"
AIFIX_AI_VISION_PROVIDER="qwen"
AIFIX_AI_IMAGE_DESCRIPTION_PROVIDER="qwen"
```

## 6. 验证结果（2026-08-08 实测）

```text
POST https://***REMOVED***:31780/rerank → HTTP 200，0.39s
  query=凸轮轴正时标记怎么对齐
  results: 正时标记文档 relevance=4.90 > 换机油 2.83（排序正确）

POST https://***REMOVED***:31780/v1/embeddings → HTTP 200，0.11s，dim=1024

后端端到端：
  POST /api/auth/register → 200
  POST /api/ai/embedding {"text":"..."} → 200，dimension=1024（0.55s，向量来自本地 bge-m3）
  GET /api/health → UP（milvusText/milvusImage endpoint=127.0.0.1:19530 exists=true）
```

## 7. 离线能力说明

- 检索链路（Milvus + embedding + rerank）全部本地 → 断网可用。
- chat / 图片识别 / OCR 仍依赖云端（DashScope/Baidu）→ 断网时这些能力不可用（按你的取舍）。
- 换 embedding 模型 = 向量空间变化；当前集合为空，直接复用 1024 维集合即可；**有数据后换模型必须重灌**。

## 8. Windows 本地联调（frp 网关直连）

Windows 本地后端不需要 SSH 隧道。模型环境变量直接使用 https://***REMOVED***:31780；自签 HTTPS 证书由后端 frp 客户端适配处理。生产龙芯仍按 /opt/aifix/shared/aifix.env 使用本机 127.0.0.1:18080/18081/18083，两套配置不要混用。
