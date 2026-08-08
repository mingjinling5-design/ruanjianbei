# 龙芯本地图文向量（CLIP 双塔）部署 Goal 提示词（2026-08-08）

> 用途：在新对话中粘贴执行。配套审计结论见当时会话（龙芯 ***REMOVED*** 部署图片向量模型审计）。
> 目标：把"以图搜图 + 文字搜图"的视觉向量能力从云端 DashScope qwen3-vl-embedding 迁移到龙芯本地，模型为中文 CLIP 双塔（OFA-Sys/chinese-clip-vit-base-patch32，512 维）。
> 执行节奏：**每个阶段完成并验收后必须汇报，我确认后再进入下一阶段**；阶段 0/1 是纯验证，任何数值对齐失败都要停下来汇报，不许硬上。

## 提示词（直接粘贴到新对话）

```text
【任务】在仓库 D:\Java\Javaproject\ruanjianbei（backend/ Spring Boot 3 + Java 17 + MyBatis-Plus）中，分阶段完成"龙芯本地中文 CLIP 双塔（图片塔+文本塔）"部署，替换云端视觉向量（qwen3-vl-embedding），实现本地文字搜图 + 以图搜图。只做本提示词范围，不扩展；每阶段编译/验证通过后向我汇报，我确认后再继续下一阶段。先探索只读，不要在未经我确认时修改龙芯生产环境或后端代码。

【关键背景（审计结论，直接采用）】
- 龙芯机器：Loongson 3A5000 4 核 / 11.3GiB 内存（可用约 5.7GiB）/ 无 GPU / 磁盘剩 44G。实测 pip 无 loongarch64 的 torch/onnxruntime/paddle 轮子，龙芯唯一可用推理栈是 llama.cpp（GGML_LOONGARCH LSX/LASX SIMD，已验证）。
- 现有服务（勿动）：llama-embed 18081（bge-m3 文本向量）、llama-rerank 18080（bge-reranker）、OCR 18082（/home/vmuser/local-ocr/ocr_server.py，Python wrapper 模式可仿）、milvus standalone 19530（/home/vmuser/milvus-loongarch-poc，tmux 会话 milvus-connectivity 内运行）、minio 9000、etcd 2379、aifix 8080（systemd）。
- llama.cpp 源码 /home/vmuser/llama-cpp/src（当前 master 已无 mobileclip-cli/llava-cli --embd，mtmd-cli 仅 chat 模式），但 tools/mtmd/clip.cpp 保留图片编码能力（API：clip_init + clip_image_batch_encode，输出图片向量）；官方转换脚本 convert_image_encoder_to_gguf.py 支持 --vision-only --clip-model-is-vision（CLIPVisionModel）。llama.cpp 支持 BERT 架构（conversion/bert.py），bge-m3 即 BERT 系（XLM-R）成功先例。
- 中文 CLIP：OFA-Sys/chinese-clip-vit-base-patch32，图片塔=CLIPVisionModel（512 维投影），文本塔=BertModel + text_projection(768→512) + L2 norm；文本 max_length=52；图片预处理 mean=0.48145466/0.4578275/0.40821073 std=0.26862954/0.26130258/0.27577711（224x224）。
- 后端现有视觉链路：/api/knowledge/search/image 传图+可选文字 → VisualImageSearchService（图片必填，VisualImageSearchService.java:90）：图片 embedImage→搜视觉集合（权重1.0/0.55）；带文字且 supportsText() 时 embedText→搜视觉集合（0.30）+ bge-m3 搜描述集合（0.15）三路融合；视觉不可用/集合空→fallback 描述文本检索。visual embedding provider 目前只支持 dashscope/none（AiCapabilityConfig.visualEmbeddingModelService），本地化需加 local-http provider（仿 LocalHttpRerankService/LocalHttpOcrService 模式）。
- 集合维度策略：Milvus 集合维度固定，512 维必须用新集合名，禁止写入现有 1024 维集合。后端 MilvusVisualVectorStoreService.createCollection(vectorDimension) 按配置维度动态建集合，MILVUS_VISUAL_IMAGE_COLLECTION 可配集合名，无需改代码即可支持 512 维。
- **集合 schema 教训（重要）**：Milvus 集合**必须由应用代码 ensureCollection 自动创建**（VarChar 字符串主键 + 完整字段），**禁止用 REST v2/Attu/外部脚本预建简化集合**（Int64 主键 2 字段会导致 upsert 抛 NumberFormatException、向量库永远为空、检索只剩关键词路）。如发现集合 schema 不对（describe 出 id 为 Int64），需先汇报，修复方式是 drop 集合 → 重启后端（清 collectionReady 缓存）→ 重灌。
- **provider 命名现状**：OpenAI 兼容 provider 已从 `mimo` 迁移为 `openai-compatible`（兼容旧值）；chat=deepseek-v4-flash、vision=mimo-v2.5 走 opencode.ai/zen/go/v1；embedding=bge-m3、rerank=bge-reranker 走龙芯模型网关（见下）。新增能力（visual embedding）的 provider 值统一用 `openai-compatible`/`local-http` 风格，不要再用 mimo 命名。

【SSH 与路径】
- SSH：ssh ***REMOVED***（~/.ssh/config 已配：vmuser@***REMOVED***:***REMOVED*** 密钥免密，root 密码 ***REMOVED***）。
- 龙芯目录：/home/vmuser/llama-cpp（src=源码、build=构建、models=模型）、/home/vmuser/local-ocr/（wrapper 参考）、/home/vmuser/milvus-loongarch-poc（milvus 及 tools）、/opt/aifix/current（生产 jar）、/opt/aifix/shared/aifix.env（生产环境变量，改前必须备份）。
- Windows 本地转换环境：Python 3.12（C:\Users\lenovo\AppData\Local\Programs\Python\Python312，可 pip install torch CPU/transformers/safetensors 做 HF 转换与数值对比）。
- 龙芯无 torch：所有 HF→GGUF 转换一律在 Windows 本地完成，GGUF/权重文件 scp 到龙芯。
- **模型调用约定（已切换为 frp 模型网关，图文塔照此接入）**：龙芯 `127.0.0.1:18000` 运行 nginx 模型网关（配置 /etc/nginx/conf.d/model-gateway.conf），经**单个 frp TCP 隧道**（樱花自动 TLS）暴露为 `https://***REMOVED***:31780`。网关按路径路由：`/v1/embeddings`→18081(bge-m3)、`/rerank`→18080(bge-reranker)、`/v1/image-embeddings`→18083(图文塔预留)。Windows 本地后端配置：OPENAI_EMBEDDING_BASE_URL=https://***REMOVED***:31780/v1、AIFIX_AI_RERANK_BASE_URL=https://***REMOVED***:31780；生产（龙芯）后端同机直连 127.0.0.1:18080/18081/18083，不走 frp。**不再使用 SSH 隧道（28080/18081 已退役，start.ps1 只做端点连通性检测）**。
- **HTTPS 自签证书**：樱花 frp 隧道是自动 TLS 证书（会轮换），后端所有走网关的 HttpClient 必须 trust-all（OpenAiCompatibleModelService 与 LocalHttpRerankService 已实现，**新写的 LocalHttpVisualEmbeddingService 必须同样实现**：trust-all SSLContext + SSLParameters 禁用 endpoint 校验；注意 JDK 24 已移除 HttpClient.Builder.hostnameVerifier，不要用它）。
- 龙芯一键启停：/home/vmuser/start-all-loongarch.sh / stop-all-loongarch.sh（systemd 服务 + etcd/minio/milvus + 端口验证）；Windows 一键启动：仓库根目录 start.ps1（full/minimal 模式 + 自动 vector profile）。

【阶段 0：图片塔转换 + 龙芯推理验证（纯验证）】
1. Windows 本地：pip 安装 torch(CPU)/transformers/safetensors；下载 OFA-Sys/chinese-clip-vit-base-patch32（如网络慢可用 hf-mirror.com）；跑通原版 get_image_features，存若干张测试图的 512 维向量作为基准。
2. Windows 本地：用龙芯同一版本的 convert_image_encoder_to_gguf.py（scp 从 /home/vmuser/llama-cpp/src/tools/mtmd/legacy-models/ 拷回）转图片塔：--vision-only --clip-model-is-vision；核对 config 的 image_mean/image_std/image_size 是否写入，缺则用 --image-mean/--image-std 显式传值（原版预处理参数见上）。输出 vision-model-f16.gguf。
3. 龙芯：重建 llama.cpp 启用 CLIP（cmake -B build -DCMAKE_BUILD_TYPE=Release -DGGML_NATIVE=OFF -DGGML_LOONGARCH=ON -DGGML_CLIP=ON，编 mtmd/clip 相关目标；如 GGML_CLIP 选项不存在则查 tools/mtmd/CMakeLists.txt 确认启用方式）；写一个最小 C++ 工具（约 100 行，链接 ggml-clip：clip_init 加载 GGUF → stb/mtmd 解码图片 → clip_image_batch_encode → 输出 512 维向量，stdout JSON），编译通过。
4. 验证：把测试图与转换好的 GGUF 传到龙芯，用 C++ 工具编码，与 Windows 基准向量算余弦相似度：**≥0.999 才算对齐通过**（浮点实现差异应在 4 位小数内）。
5. 汇报：转换命令、GGUF 大小、C++ 工具源码位置、对齐结果。通过后我确认再进阶段 1。

【阶段 1：文本塔转换手术 + 数值对齐验证（最大风险，纯验证）】
1. Windows 本地：解剖 chinese-clip-vit-base-patch32 检查点：文本塔权重前缀（预期 text_model.bert.*）、text_projection（768x512+bias）、pooler.dense（768x768+bias）；确认文本向量 = pooler(CLS) → text_projection → L2 norm 的完整链路。
2. 转换手术（Windows 本地完成）：把文本塔权重剥离前缀改造成标准 BERT 检查点（config.architectures 改 BertModel、删/剥离 vision 与 text_projection、pooler 保留一份供导出），用 convert_hf_to_gguf.py（龙芯同版本拷回）转 bert 架构 GGUF（f16，--outfile text-model-f16.gguf）；确认 tokenizer（chinese-clip 为 BertTokenizer，检查转换脚本能否处理 vocab.txt，不行就找可替代路径如 JinaBert/Roberta 分支）。
3. 导出 text_projection 与 pooler.dense 权重为龙芯可读格式（.npy/.bin + 元信息 json；龙芯尝试 pip install numpy，若 loongarch64 无轮子则纯 Python 手工解析）。
4. 龙芯：用现有 llama-server（或再起一个实例）加载文本塔 GGUF 跑 --embedding（cls pooling），对测试文字取 CLS 输出（768 维），再用导出的 pooler.dense+tanh+text_projection+L2 手工后处理，与 Windows 原版 get_text_features 基准对比：**≥0.999 才算对齐**。
5. 汇报：手术步骤、对齐结果、失败原因分析。这阶段验证失败必须先汇报，不许自行调整目标阈值或换模型。

【阶段 2：龙芯本地视觉向量服务（systemd 常驻）】
1. 部署：图片塔 C++ 工具（阶段 0 产物）+ Python HTTP wrapper（仿 /home/vmuser/local-ocr/ocr_server.py），**单服务监听 127.0.0.1:18083，提供两个端点**：`POST /v1/image-embeddings`（入参 {"image": "base64..."}，出参 {"embedding": [512个float]}）与 `POST /v1/text-embeddings`（入参 {"text": "..."}，出参同格式；文本塔取 CLS + 手动 pooler/projection/norm，用阶段 1 导出的权重）。**端点路径必须与网关路由一致**（/v1/image-embeddings 已在 nginx 网关配置中路由到 18083）。
2. **nginx 网关同步更新**：在龙芯 /etc/nginx/conf.d/model-gateway.conf 增加 `location /v1/text-embeddings → 127.0.0.1:18083` 路由（sudo nginx -t && sudo nginx -s reload），使本地可经同一 frp 端口访问文本塔。
3. systemd：仿 /etc/systemd/system/llama-embed.service 新建 visual-embed.service；自启 + 崩溃重启；--threads 2 避免抢 4 核 CPU。
4. 验证：龙芯本机 curl 调通 18083 两个端点；Windows 经 https://***REMOVED***:31780/v1/image-embeddings 调通；内存新增 ≤800MB（free -h 观察）；图片编码耗时记录（预期 0.3-1s/张）。
5. 汇报后再进阶段 3。

【阶段 3：后端 local-http provider（代码改动，本地编译+测试通过后汇报）】
1. 在 backend 新增 LocalHttpVisualEmbeddingService（仿 LocalHttpOcrService/LocalHttpRerankService：baseUrl 可配、Jackson 解析、超时、失败抛异常）：POST /v1/image-embeddings、POST /v1/text-embeddings，返回 512 维 List<Double>；实现 VisualEmbeddingModelService 接口，supportsText()=true，dimensions()=512（从配置 VISUAL_EMBEDDING_DIMENSIONS 解析）。**HttpClient 必须 trust-all**（见【SSH 与路径】节的证书说明）。
2. VisualEmbeddingProperties 增加 PROVIDER_LOCAL_HTTP="local-http"；AiCapabilityConfig.visualEmbeddingModelService 增加 local-http 分支（baseUrl 取 VISUAL_EMBEDDING_BASE_URL，默认 https://***REMOVED***:31780/v1）。
3. 配置属性映射确认：aifix.ai.visual-embedding.* 与现有 env 前缀 AIFIX_AI_VISUAL_EMBEDDING_* / VISUAL_EMBEDDING_* 的映射方式照抄 dashscope 现有配置。
4. 本地联调：后端本地配置 VISUAL_EMBEDDING_BASE_URL=https://***REMOVED***:31780/v1 走 frp 模型网关调用龙芯图文塔；Windows 本机不运行任何模型。
5. 验收：mvnw -DskipTests compile + 相关单测通过；新增 LocalHttpVisualEmbeddingService 的单元测试（mock HTTP，验证请求体/响应解析/超时/异常）；curl https://***REMOVED***:31780/v1/image-embeddings 可用。
6. commit（feat(backend) 规范）→ push 前 git fetch && git pull --rebase origin frontend → push origin frontend。

【阶段 4：生产切换 + 重灌索引 + 端到端 + 回滚（改生产前必须汇报方案）】
1. **先构建部署最新后端**：生产 /opt/aifix/current 当前是旧 jar（不含 trust-all/provider 重构等），切换前必须重新 mvn package 并部署（流程见 milvus-loongarch/docs/ 部署文档：jar 拷贝到 /opt/aifix/releases/<ts>-visual，chown aifix:aifix，ln -sfn /opt/aifix/current，注意 jar 文件名必须为 Aifix-0.0.1-SNAPSHOT.jar 且同时拷贝 frontend dist，否则 nginx 404）。
2. 备份：cp /opt/aifix/shared/aifix.env aifix.env.bak-<ts>-pre-local-visual（先做）。
3. 环境变量（增量改，不动其他键）：AIFIX_AI_VISUAL_EMBEDDING_PROVIDER=local-http、VISUAL_EMBEDDING_BASE_URL=http://127.0.0.1:18083/v1、VISUAL_EMBEDDING_DIMENSIONS=512、MILVUS_VISUAL_IMAGE_COLLECTION=aifix_knowledge_images_visual_512；保留 AIFIX_AI_VISUAL_EMBEDDING_FALLBACK_TO_DESCRIPTION=true。（生产直连 127.0.0.1，不经 frp。）
4. 重灌：触发 IMAGE_INDEX 任务重建视觉向量到新 512 集合（确认 ImageVectorIndexService 流程对 image 重新 embedImage 写 visualStore；若任务一次性处理全部图片，先确认限速/分批手段，避免与在线检索抢 CPU）；**集合必须由应用代码创建**（VarChar 主键），禁止 REST 预建；观察 milvus 日志（/home/vmuser/milvus-loongarch-poc/connectivity-independent/logs/milvus-sync-log.log）与内存水位。
5. 端到端验收：/api/health 新增 milvusVisualImage 组件 UP；以图搜图（传图+文字）返回 visual 模式结果（非 fallback）；单图检索响应 <5s；旧 1024 视觉集合数据不动。
6. 回滚预案（写进汇报）：恢复 aifix.env.bak-* 并重启 aifix.service 即回云端；新 512 集合可留可删。

【通用要求】
- 全程只读探索优先；每阶段完成：验证证据（命令输出/向量对比结果/测试报告）→ 汇报改动文件与结果 → 我确认后再继续。
- 龙芯 4 核共享：所有新增 llama 实例 --threads 2；批量任务限速；禁止在在线时段跑全量重灌（需我同意时间窗）。
- 不修改 .env.local 密钥；不删除/覆盖任何现有 Milvus 集合与数据；不碰 llama-embed/llama-rerank/milvus 现有服务配置。
- 任何与上述假设不符的发现（如 GGML_CLIP 启用方式不同、转换脚本不兼容、数值无法对齐），先停下汇报，不自行绕道。
- 仓库可能有其他 agent 并行提交：commit 前先 git fetch && git pull --rebase origin frontend，push 前 git status 确认只提交自己的文件，不覆盖他人未提交改动。
```

## 使用说明

- 粘贴到新对话直接执行；建议同时给它打开仓库根目录 `D:\Java\Javaproject\ruanjianbei` 作为工作区。
- 阶段 0/1 是纯验证阶段，是全部方案的地基（图片塔/文本塔数值对齐），不要跳过或放松阈值（≥0.999）。
- 阶段 4 涉及生产切换，务必先让它把"改哪些 env、如何重灌、如何回滚"写成方案给你确认。
