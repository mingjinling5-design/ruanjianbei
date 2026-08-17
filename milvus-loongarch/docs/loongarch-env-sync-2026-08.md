# 本机环境同步到龙芯的规则

更新时间：2026-08-18

## 原则

本机 `backend/.env` 是应用行为配置的基准，但它同时包含 Docker 主机名、开发端口和开发占位凭据，不能整文件覆盖龙芯生产环境。龙芯发布时按下面的顺序合并：

1. 同步本机的 provider、模型名、向量集合、AI 功能开关、超时和非敏感业务参数；
2. 保留龙芯自己的 Java/数据库/Redis/上传目录/Nginx 端口等机器参数；
3. 保留龙芯生产密钥、数据库密码和 Milvus token，禁止用本机开发占位值替换；
4. 将龙芯本地推理服务的地址显式覆盖为回环地址；
5. 修改前备份 `/opt/aifix/shared/aifix.env`，修改后重启 `aifix` 并访问 `/api/health`。

## 龙芯本地服务覆盖

| 配置 | 龙芯值 | 用途 |
| --- | --- | --- |
| `MILVUS_URI` | `http://127.0.0.1:19530` | 龙芯本地原生编译 Milvus |
| `OPENAI_EMBEDDING_BASE_URL` | `http://127.0.0.1:18081/v1` | 本地 bge-m3 embedding |
| `AIFIX_AI_RERANK_PROVIDER` | `local-http` | 本地 rerank HTTP 服务 |
| `AIFIX_AI_RERANK_BASE_URL` | `http://127.0.0.1:18080` | 本地 rerank 端点 |
| `AIFIX_AI_OCR_PROVIDER` | `local-http` | 本地 Tesseract OCR 服务 |
| `AIFIX_AI_OCR_BASE_URL` | `http://127.0.0.1:18082` | 本地 OCR 端点 |
| `AIFIX_AI_VISUAL_EMBEDDING_PROVIDER` | `local-http` | 本地视觉向量服务 |
| `VISUAL_EMBEDDING_BASE_URL` | `http://127.0.0.1:18083/v1` | 本地视觉 embedding 端点 |

聊天、视觉理解、图片描述和图片编辑仍按本机同步后的 provider/model/base URL 执行；当前龙芯没有把这些能力误改成本地 embedding 服务。

## 当前龙芯文件

生产环境文件：

```text
/opt/aifix/shared/aifix.env
```

本次同步前的原始文件和同步后的发布备份均保留在同目录，文件权限为 `600`。仓库和文档不保存任何密钥值。

## 验收

不要打印整个环境文件，只检查非敏感地址和健康接口：

```bash
grep -E '^(MILVUS_URI|OPENAI_EMBEDDING_BASE_URL|AIFIX_AI_(RERANK|OCR|VISUAL_EMBEDDING)_(PROVIDER|BASE_URL)|VISUAL_EMBEDDING_BASE_URL)=' \
  /opt/aifix/shared/aifix.env

systemctl is-active aifix
curl -fsS http://127.0.0.1:8080/api/health
```

健康结果必须同时显示 Redis、文本 Milvus、图片 Milvus 和视觉 Milvus 可用。若启动安全检查失败，优先恢复最近备份，不要把本机 `.env` 中的默认 JWT 或空 Milvus token 带到生产。
