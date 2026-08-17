# 生产部署与启动手册

更新时间：2026-07-16

> 目标环境: LoongArch + 银河麒麟 V11/V10 + Java 17  
> 最终生产不依赖 Docker。后端运行 Spring Boot jar，前端以静态文件部署到麒麟环境的 Nginx 或其他 Web 服务器。

## 0.0 必需环境（部署前提，缺一不可）

> ⚠️ 本项目核心是知识库向量检索，**Milvus 是必需环境，不是可降级项**。
> 没有 Milvus 时服务没有实际意义，不要以“降级启动”替代；请先按本清单补齐环境再启动。

| 组件 | 版本/说明 | 获取方式 |
|---|---|---|
| Milvus（必需） | v2.6.14 standalone（含 etcd + MinIO/对象存储） | 龙芯：本机原生编译实例（`milvus-loongarch/scripts/start-all-loongarch.sh`）；或云端 Zilliz |
| MySQL/MariaDB | 8.x / 10.5+（含 Flyway 迁移） | 目标机安装 |
| Redis | 7.x | 目标机安装 |
| 模型服务（embedding/rerank/视觉/OCR） | bge-m3(1024)、bge-reranker、视觉(512)、Tesseract OCR | 龙芯本地（llama.cpp/OCR systemd）或 frp 网关 `https://***REMOVED***:31780` |
| Java | 17（生产 jar） | 麒麟 JDK17 |
| Nginx | 前端静态资源与反向代理 | 目标机 |

- 本地 Docker 开发版：`docker compose --env-file .env --profile vector up -d` 会拉起 Milvus/etcd/minio + MySQL/Redis/后端/前端，缺少任一组件都会导致功能不可用；`.env.local` 不会被自动读取。
- 模型网关/自签证书：本地经 `https://***REMOVED***:31780`（frp 网关）访问模型，该地址为**自签 HTTPS 证书**；**Java HttpClient 必须 trust-all**（`OpenAiCompatibleModelService`/`LocalHttpRerankService` 已支持），**任何新增的 HTTP 客户端（rerank/OCR/视觉/embedding 等）也要同样处理**，否则会报证书校验失败。生产龙芯本机直连（127.0.0.1:18080/18081/18082）不受影响。
- 生产环境启动前必须确认：`uname -m` 为 loongarch64、Milvus/MySQL/Redis 可达、模型端点可达、`MILVUS_URI`/`MILVUS_TOKEN` 已配置（prod 强校验）。
- 若 Milvus 未部署：**先补齐再启动**（龙芯 `start-all-loongarch.sh`；本地 vector profile），不要修改代码去“绕过”或“降级”。
## 0. 部署包与架构验收

在开发机生成不依赖 Docker 的部署包：

```bash
cd backend
chmod +x scripts/package-loongarch.sh scripts/verify-loongarch-kylin.sh
./scripts/package-loongarch.sh
```

部署包包含：

```text
backend/Aifix-0.0.1-SNAPSHOT.jar  后端程序
frontend/                         Vue 生产静态文件
scripts/start-prod.sh             后端启动脚本
scripts/verify-loongarch-kylin.sh 现场架构与服务验收脚本
docs/frontend.nginx.conf          前端 Nginx 配置参考
```

在目标虚机上执行验收：

```bash
chmod +x scripts/verify-loongarch-kylin.sh
./scripts/verify-loongarch-kylin.sh
```

### 可选：LoongArch 本地轻量推理

部署包包含不依赖大型语言模型的本地分类与异常判断服务。银河麒麟具备 Python 3 时可启动：

```bash
python3 scripts/local-inference-server.py
export AIFIX_LOCAL_INFERENCE_ENABLED=true
export AIFIX_LOCAL_INFERENCE_ENDPOINT=http://127.0.0.1:8091
```

后端优先调用本地服务；服务不可用时自动退回 Java 内置规则推理，不阻断检修流程。
如需运行 ONNX 数值异常检测模型，可安装 LoongArch 版本 `onnxruntime` 并设置 `AIFIX_ONNX_MODEL=/path/model.onnx`。

该脚本必须在 LoongArch + 银河麒麟目标环境执行并归档完整输出。开发机可设置
`ALLOW_NON_LOONGARCH=1` 做流程演练，但演练结果不能替代比赛验收证据。

---

## 1. 前置准备

### 1.1 Java 17 安装

```bash
# 银河麒麟 V11 一般自带 OpenJDK 17，确认版本
java -version

# 若未安装
sudo yum install -y java-17-openjdk java-17-openjdk-devel
```

### 1.2 MySQL 8.x

```bash
# 确认 MySQL 已运行在 127.0.0.1:3306
mysql -u root -p -e "SELECT 1"
```

### 1.3 云端 Milvus 兼容向量数据库

生产环境不运行本地 Milvus，使用 Zilliz Cloud 或其他 Milvus 兼容的 Serverless 实例。需要准备 URI 和 Token。

### 1.4 Redis（可选）

若 `AIFIX_RATE_LIMIT_ENABLED=true`，需要 Redis 实例。

---

## 2. 构建 jar

在开发机（或 CI 环境）执行：

```bash
cd backend
mvn clean package -DskipTests
```

产物: `backend/target/Aifix-0.0.1-SNAPSHOT.jar`

---

## 3. 部署文件传输

将以下文件传至目标服务器：

```
/opt/aifix/
├── Aifix-0.0.1-SNAPSHOT.jar
├── frontend/                    # npm run build 生成的静态文件
├── scripts/start-prod.sh
├── scripts/verify-loongarch-kylin.sh
└── logs/                      # 自动创建
```

前端 Nginx 示例：

```nginx
server {
    listen 80;
    root /opt/aifix/frontend;
    index index.html;

    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }

    location / {
        try_files $uri $uri/ /index.html;
    }
}
```

---

## 4. 环境变量配置

**生产环境必须通过环境变量注入配置，脚本不读取任何 .env 文件。**

当 `SPRING_PROFILES_ACTIVE=prod` 或 `AIFIX_ENV=prod` 时，后端启动会执行强校验：弱 JWT、默认数据库密码、DevAuth 开启、DemoData 开启、Qwen 能力缺少 `DASHSCOPE_API_KEY`、向量检索缺少 `MILVUS_URI`/`MILVUS_TOKEN` 都会拒绝启动。

### 4.1 必要环境变量

| 变量名 | 说明 | 示例 |
|---|---|---|
| `MYSQL_URL` | MySQL JDBC 连接串 | `jdbc:mysql://127.0.0.1:3306/aifix?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai` |
| `MYSQL_USERNAME` | 数据库用户名 | `root` |
| `MYSQL_PASSWORD` | 数据库密码 | （由部署人员设置） |
| `AIFIX_JWT_SECRET` | JWT 签名密钥，**必须更换默认值** | （至少 32 位随机字符串） |
| `DASHSCOPE_API_KEY` | 阿里云 DashScope API Key | `sk-xxx` |
| `MILVUS_URI` | 云端 Milvus 连接地址 | `https://xxx.zillizcloud.com` |
| `MILVUS_TOKEN` | 云端 Milvus Token | （由部署人员设置） |

### 4.2 可选环境变量

| 变量名 | 默认值 | 说明 |
|---|---|---|
| `SERVER_PORT` | `8080` | 服务端口 |
| `SPRING_PROFILES_ACTIVE` | `prod` | Spring Profile |
| `AIFIX_ENV` | 空 | 设为 `prod` 时也会触发生产安全校验 |
| `AIFIX_LOG_DIR` | `./logs` | 日志目录 |
| `AIFIX_JAR_PATH` | `./target/Aifix-0.0.1-SNAPSHOT.jar` | jar 路径 |
| `AIFIX_PID_FILE` | `./aifix.pid` | PID 文件路径 |
| `MILVUS_DATABASE` | `default` | Milvus 数据库名 |
| `MILVUS_COLLECTION` | `aifix_knowledge_chunks_text_embedding_v4_1024` | 文本 chunk 集合名 |
| `MILVUS_IMAGE_COLLECTION` | `aifix_knowledge_images_text_embedding_v4_1024` | 图片描述集合名 |
| `MILVUS_AUTO_CREATE_COLLECTION` | `true` | 启动时自动确保集合存在 |
| `AIFIX_DEMO_DATA_ENABLED` | `false` | 生产必须为 `false` |
| `AIFIX_DEV_AUTH_ENABLED` | `false` | 生产必须为 `false` |
| `AIFIX_AI_DEFAULT_PROVIDER` | 必须显式设置 | 默认 AI provider；禁止依赖隐式 Qwen 回退 |
| `AIFIX_AI_CHAT_PROVIDER` | 必须显式设置 | 聊天模型 provider，当前有效值为 `qwen` 或 `openai-compatible`（兼容旧值 `mimo`） |
| `AIFIX_AI_EMBEDDING_PROVIDER` | 必须显式设置 | 向量模型 provider，当前有效值为 `qwen`、`openai-compatible`、`local` 或 `local-hash` |
| `AIFIX_AI_RERANK_PROVIDER` | 必须显式设置 | rerank provider，支持 `qwen`、`local`、`local-http` 或 `none` |
| `QWEN_EMBEDDING_MODEL` | `text-embedding-v4` | 文本向量模型 |
| `QWEN_EMBEDDING_DIMENSIONS` | `1024` | 向量维度 |
| `QWEN_RERANK_MODEL` | `qwen3-rerank` | rerank 模型 |
| `OPENAI_BASE_URL` | 由部署环境配置 | OpenAI-compatible 服务地址（如 DeepSeek `https://api.deepseek.com/v1`） |
| `OPENAI_MODEL` | `deepseek-v4-flash` | OpenAI-compatible 聊天模型名 |
| `OPENAI_API_KEY` | 空 | OpenAI-compatible 服务 API Key |
| `OPENAI_TIMEOUT_SECONDS` | `120` | OpenAI-compatible 服务超时（秒） |
| `AIFIX_AI_VISION_PROVIDER` | 必须显式设置 | 视觉模型 provider |
| `AIFIX_AI_IMAGE_DESCRIPTION_PROVIDER` | 必须显式设置 | 图片描述 provider |
| `AIFIX_AI_IMAGE_EDIT_PROVIDER` | 必须显式设置 | 图片编辑 provider |
| `AIFIX_AI_VISUAL_EMBEDDING_PROVIDER` | 必须显式设置 | 视觉向量 provider；不启用时显式设置为 `none` |
| `AIFIX_AI_OCR_PROVIDER` | 必须显式设置 | OCR 服务商 |
| `BAIDU_OCR_API_KEY` | 空 | 百度 OCR API Key |
| `BAIDU_OCR_SECRET_KEY` | 空 | 百度 OCR Secret Key |
| `OCR_SPACE_API_KEY` | 空 | OCR.space 备用 Key |
| `REDIS_HOST` | `localhost` | Redis 地址 |
| `REDIS_PORT` | `6379` | Redis 端口 |

生产配置必须为每项 AI 能力显式设置 provider；Compose 和启动校验会在 provider 缺失时直接失败，不再依赖 Qwen 回退。`none` 仅在对应能力明确允许禁用时使用。

### 4.3 配置方式示例

方式一: systemd EnvironmentFile（推荐）

创建 `/opt/aifix/aifix.env`（注意权限 `chmod 600`）：

```env
MYSQL_URL=jdbc:mysql://127.0.0.1:3306/aifix?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
MYSQL_USERNAME=root
MYSQL_PASSWORD=your-password
AIFIX_JWT_SECRET=your-strong-random-secret-at-least-32-chars
DASHSCOPE_API_KEY=your-dashscope-api-key
MILVUS_URI=your-cloud-vector-uri
MILVUS_TOKEN=your-cloud-vector-token
AIFIX_DEMO_DATA_ENABLED=false
AIFIX_DEV_AUTH_ENABLED=false
AIFIX_API_DOCS_ENABLED=false
AIFIX_CORS_ALLOWED_ORIGINS=https://your-frontend.example.com
AIFIX_AI_DEFAULT_PROVIDER=qwen
AIFIX_AI_CHAT_PROVIDER=qwen
AIFIX_AI_EMBEDDING_PROVIDER=qwen
AIFIX_AI_VISION_PROVIDER=qwen
AIFIX_AI_OCR_PROVIDER=baidu
AIFIX_AI_OCR_FALLBACK_PROVIDER=ocrspace
AIFIX_AI_IMAGE_DESCRIPTION_PROVIDER=qwen
AIFIX_AI_IMAGE_EDIT_PROVIDER=qwen
AIFIX_AI_RERANK_PROVIDER=none
AIFIX_AI_VISUAL_EMBEDDING_PROVIDER=none
```

Docker Compose production deployments must include the hardened override so
the production startup checks cannot be skipped:

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

---

## 5. 启动命令

### 5.1 直接启动

```bash
cd /opt/aifix
chmod +x scripts/start-prod.sh

# 先 export 所有必要环境变量，然后
./scripts/start-prod.sh start
```

### 5.2 带完整环境变量启动

```bash
export MYSQL_URL="jdbc:mysql://127.0.0.1:3306/aifix?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
export MYSQL_USERNAME="root"
export MYSQL_PASSWORD="your-password"
export AIFIX_JWT_SECRET="your-strong-random-secret-at-least-32-chars"
export DASHSCOPE_API_KEY="your-dashscope-api-key"
export MILVUS_URI="your-cloud-vector-uri"
export MILVUS_TOKEN="your-cloud-vector-token"

./scripts/start-prod.sh start
```

### 5.3 systemd 服务（推荐）

创建 `/etc/systemd/system/aifix.service`：

```ini
[Unit]
Description=Aifix Backend Service
After=network.target mysql.service

[Service]
Type=simple
User=aifix
Group=aifix
WorkingDirectory=/opt/aifix
EnvironmentFile=/opt/aifix/aifix.env
ExecStart=/usr/bin/java -server -Xms512m -Xmx1024m \
    -XX:+UseG1GC -XX:MaxGCPauseMillis=200 \
    -XX:+HeapDumpOnOutOfMemoryError \
    -XX:HeapDumpPath=/opt/aifix/logs/heapdump.hprof \
    -Xlog:gc*:file=/opt/aifix/logs/gc.log:time,uptime,level,tags:filecount=5,filesize=10M \
    -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai \
    -jar /opt/aifix/Aifix-0.0.1-SNAPSHOT.jar \
    --server.port=8080 --spring.profiles.active=prod
ExecStop=/bin/kill -SIGTERM $MAINPID
Restart=on-failure
RestartSec=10
StandardOutput=journal
StandardError=journal

[Install]
WantedBy=multi-user.target
```

启用并启动：

```bash
sudo systemctl daemon-reload
sudo systemctl enable aifix
sudo systemctl start aifix
sudo systemctl status aifix
sudo journalctl -u aifix -f
```

---

## 6. 运维命令

```bash
# 启动
./scripts/start-prod.sh start

# 停止
./scripts/start-prod.sh stop

# 查看状态
./scripts/start-prod.sh status

# 查看日志
tail -f /opt/aifix/logs/aifix.log

# 查看 GC 日志
tail -f /opt/aifix/logs/gc.log
```

---

## 7. 生产注意事项

### 安全

- `AIFIX_JWT_SECRET` **必须**至少 32 位随机字符串，**禁止**使用默认值 `please-change-this-secret-before-production`，脚本会拒绝启动。
- `AIFIX_DEMO_DATA_ENABLED` 生产环境必须设为 `false`，避免初始化演示数据。
- `AIFIX_DEV_AUTH_ENABLED` 生产环境必须设为 `false`，禁止暴露开发免登 Token。
- 所有密钥通过环境变量注入，**禁止**写入代码仓库或提交到 Git。
- 环境变量文件权限设为 `chmod 600`，仅应用用户可读。

### 性能

- 默认 JVM 堆: `-Xms512m -Xmx1024m`，根据目标机器内存调整。
- G1GC 适合 4-16GB 堆，大内存场景可考虑 ZGC (`-XX:+UseZGC`)。
- 文件上传限制: `max-file-size=50MB`, `max-request-size=100MB`。

### 网络

- 目标机需能访问 `dashscope.aliyuncs.com`（DashScope API）。
- 目标机需能访问云端 Milvus 实例地址。
- 本地 MySQL 监听 `127.0.0.1:3306`。

### 数据库

- Flyway 在 Spring Boot 启动时自动执行增量迁移，首次启动会创建所有表。
- 如遇迁移失败，检查日志中的 Flyway 错误信息，必要时执行 `flyway repair`。

### 故障排查

- 启动失败时日志输出变量名（不输出密钥值），根据缺失变量补充配置。
- OOM 时自动生成 HeapDump 至 `logs/heapdump.hprof`。
- PID 文件残留时，`start-prod.sh start` 会先尝试优雅停止旧进程（30 秒超时后 SIGKILL）。

---

## 8. 最小启动检查清单

- [ ] Java 17 已安装，`java -version` 确认
- [ ] MySQL 已运行，`aifix` 数据库已创建
- [ ] 必要环境变量已设置，且生产安全校验项均满足
- [ ] `AIFIX_JWT_SECRET` 已更换为强密钥
- [ ] jar 文件已构建并传输至服务器
- [ ] `start-prod.sh` 已赋予执行权限 (`chmod +x`)
- [ ] 日志目录可写
- [ ] 网络可访问 DashScope 和云端 Milvus
- [ ] `uname -m` 输出为 `loongarch64` 或 `loong64`
- [ ] 操作系统版本已确认是银河麒麟 V10/V11
- [ ] 前端静态页面可通过 Nginx 访问
- [ ] 已执行 `scripts/verify-loongarch-kylin.sh` 且验收日志已归档
