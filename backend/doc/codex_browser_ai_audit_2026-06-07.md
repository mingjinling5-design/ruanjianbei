# Codex 续测问题记录（浏览器、启动链路、AI 输出）

记录时间：2026-06-07 续测，部分运行日志为 Asia/Shanghai 2026-06-08 00:xx。

## 验证范围

- 浏览器目标：`http://127.0.0.1:5173`
- 前端环境：`frontend/.env.development`、`frontend/.env.production` 均为 `VITE_USE_MOCK=false`、`VITE_API_BASE_URL=/api`
- 后端依赖：已通过 `docker compose up -d mysql redis` 启动 `aifix-mysql` 和 `aifix-redis`
- 安全说明：只检查了环境变量名和是否为空，未记录任何真实 token、key、password、secret 值

## 命令验证结果

- `frontend` 完整构建通过：`npm.cmd run build`
- 前端入口审计通过：`npm.cmd run audit:entry`
- 前端类型检查通过：`.\node_modules\.bin\vue-tsc.cmd --noEmit -p tsconfig.json`
- `backend` Windows Maven Wrapper 仍失败：`.\mvnw.cmd -v` 报 `Cannot index into a null array` 和 `Cannot start maven from wrapper`
- 本机默认 `java -version` 仍是 Java 8，`where mvn` 无输出
- 直接用 JDK 24 + 现成 jar + `.env.local` 启动时，日志显示 Spring Boot 可启动到 Tomcat 8080，但普通开发启动链路仍不可用

## P0/P1 问题

### 1. Windows 本地后端启动链路仍断

证据：

- `backend/mvnw.cmd:92` 使用 `(Get-Item $MAVEN_M2_PATH).Target[0]`，普通目录没有 `Target` 时会触发空数组索引。
- 当前命令输出：`.\mvnw.cmd -v` 失败，无法启动 Maven Wrapper。
- 本机默认 Java 是 1.8，而 `backend/pom.xml:30` 要求 Java 17。
- `backend/docker/backend.Dockerfile:8` 只复制 `target/Aifix-0.0.1-SNAPSHOT.jar`，不是多阶段构建；如果本机不能先构建 jar，Docker 也不能从源码完成后端镜像。

影响：

- 真实后端、真实 token、真实 AI 接口不能靠标准开发命令稳定复现。
- 后续“联调通过”的说法需要重新跑通后再更新。

### 2. 真实浏览器登录失败时仍出现重复 500 toast

复现：

- 打开 `/#/user/login`，输入默认 `worker / 123456`，点击登录。
- 打开 `/#/admin/login`，输入默认 `admin / 123456`，点击登录。

结果：

- 两个入口都会同时显示两条 `Request failed with status code 500`。
- 截图：`C:/Users/lenovo/AppData/Local/Temp/aifix-login-duplicate-500-20260607.png`

代码位置：

- 页面 catch 再弹一次：`frontend/src/views/AuthSiteView.vue:143`
- HTTP 拦截器已弹一次：`frontend/src/api/http.ts:42`

影响：

- 用户无法判断是密码错误、后端未启动、代理失败还是系统异常。
- 管理员入口与普通用户入口都受影响。

### 3. AI 提示词在 Qwen 路径下存在系统/用户指令冲突

证据：

- `backend/src/main/resources/prompts/conversation_system.txt:10` 要求维修问答必须输出“初步判断、可能原因、风险等级、建议检查项、依据、参考图片”等结构化段落。
- `backend/src/main/resources/prompts/rag_system.txt:14` 又要求步骤类问题不要输出“初步判断、可能原因、风险等级、建议检查项、是否生成作业指引”等模板。
- `backend/src/main/java/com/it/g/aifix/service/model/ConversationContextService.java:96` 把 RAG prompt 作为普通 user message 构造消息，而真正 system prompt 仍来自 `conversation_system.txt`。
- `backend/src/main/java/com/it/g/aifix/service/RagOrchestratorService.java:406` 渲染的 `rag_system` 实际传入 `ChatGenerationOptions.modelPrompt`，不是模型 system message。

影响：

- Qwen 路径下模型会同时收到高优先级 system 结构化要求和低优先级 user 简洁回答要求。
- AI 输出是否符合 `frontend/soul.md:64` 的结构要求，取决于 provider 和模型行为，不稳定。
- 简单问候同样存在冲突：`conversation_simple_chat.txt` 明确禁止分章节，但 system prompt 仍要求维修问答结构化。

### 4. MIMO/OpenAI-compatible RAG 有证据时绕过大模型

证据：

- `backend/src/main/java/com/it/g/aifix/service/model/OpenAiCompatibleModelService.java:211` 检测到 RAG evidence 后直接进入 `buildEvidenceModeAnswer`。
- `backend/src/main/java/com/it/g/aifix/service/model/OpenAiCompatibleModelService.java:259` 之后按关键词抽取证据行并拼接回答。
- `backend/src/test/java/com/it/g/aifix/service/model/OpenAiCompatibleModelServiceEvidenceModeTest.java:17` 的测试是在固定这种 evidence mode 输出。

影响：

- Docker/env 当前聊天 provider 是 `mimo` 时，有证据场景下用户看到的不是模型按提示词生成的诊断，而是规则拼接的证据片段。
- 这会绕过 `rag_system.txt` 和 `conversation_system.txt` 对安全、格式、作业指引的约束。

### 5. AI provider 默认值不一致，且安全检查漏掉 MIMO key

证据：

- `backend/src/main/resources/application.yml:82` 默认 provider 是 `qwen`。
- `backend/docker-compose.yml:82` / `:83` 默认 `AIFIX_AI_DEFAULT_PROVIDER` 和 `AIFIX_AI_CHAT_PROVIDER` 是 `mimo`。
- `backend/.env` 和 `backend/.env.local` 当前也配置为 `mimo` 聊天 provider。
- `backend/src/main/java/com/it/g/aifix/config/StartupSafetyCheck.java:127` 只检查 Qwen key。
- `backend/src/main/java/com/it/g/aifix/service/model/OpenAiCompatibleModelService.java:545` 到 `:549` 才在请求时检查 `MIMO_API_KEY`。

影响：

- 同一套代码用 jar、本机配置、Docker Compose 启动时 AI 行为不同。
- MIMO key/base-url 错误不会在生产安全检查阶段提前失败，可能等用户真实聊天时才报错。

### 6. Agent 后端接口存在，但正式前端完全未接入

证据：

- 后端接口：`backend/src/main/java/com/it/g/aifix/controller/AgentController.java:51` 到 `:100`
- 前端搜索未发现 `work-orders/draft`、`tool-confirmations`、`sse-events` 等 Agent 调用。
- 普通用户工作台仍只通过 `api.sendChatMessage` 做普通 AI 聊天：`frontend/src/views/user/UserWorkbenchView.vue:696`

影响：

- `frontend/soul.md:31` 要求“智能提交工单”闭环，但当前正式前端没有使用 Agent run、工具确认、待确认写操作。
- 后端 Agent 的人工确认机制即使存在，用户侧也不可操作。

### 7. 审核员/REVIEWER 角色仍散落在 Agent 和文档里

证据：

- `frontend/soul.md:13` 明确“系统中不再存在审核员角色”。
- `backend/src/main/java/com/it/g/aifix/service/AgentToolConfirmationService.java:321` / `:322` 仍允许 `REVIEWER`、`reviewer` 管理全部待确认工具。
- `backend/doc/ai_core_api_contract.md:46` 仍列出 `REVIEWER`。
- `backend/doc/agent_run_sse_api.md:18`、`backend/doc/agent_tool_confirmation_api.md:93` 仍描述管理员和审核员权限。

影响：

- 权限模型和项目基本说明冲突。
- 对有写操作的 Agent 工具确认尤其危险，因为 reviewer 被视为可管理全部确认记录。

### 8. 新增审计文档声明的联调通过与当前状态不一致

证据：

- `backend/doc/frontend_api_contract_audit.md:66` 到 `:72` 声称后端测试、本地容器联调、AI SSE、CORS 均验证通过。
- 当前实测 `.\mvnw.cmd -v` 仍失败，初始 `docker ps` 无运行容器，`http://127.0.0.1:5173/api/health` 返回空 500。

影响：

- 后续按该文档验收会误判项目已具备真实联调状态。
- 建议把“已通过”改为带时间、命令、环境和日志链接的可复核记录，或标记为历史结果。

## P2 问题

### 9. Windows 日志重定向下中文日志出现乱码

证据：

- 后端启动日志中 prompt 模板加载信息出现 `宸插姞杞?Prompt 妯℃澘` 等乱码。
- 源码和 prompt 文件本身用 `Get-Content -Encoding UTF8` 读取正常。

影响：

- Windows 本地排错时日志可读性差，尤其是 AI prompt、业务异常和中文错误信息。

### 10. JDK 24 启动存在未来兼容警告

证据：

- JDK 24 启动 jar 时出现 Tomcat native access 和 Netty `sun.misc.Unsafe` deprecation warning。

影响：

- 当前不是阻塞问题，但部署文档建议 Java 17；本地如果长期用 JDK 24，未来 JDK 更新可能引入额外运行风险。

## 已确认正常的点

- `frontend` 当前正式入口检查通过：只有 Vue entry 留在 `frontend/` 根路径，历史静态页已归档到 `frontend/del/`。
- `npm.cmd run build` 当前可通过。
- MySQL/Redis 容器可以启动，MySQL health 为 healthy。

## 2026-06-08 后端容器启动后新增发现

补测环境：

- 执行 `docker compose up -d backend` 后，`http://127.0.0.1:8080/api/health` 返回 HTTP 200。
- 普通用户 `worker / 123456` 可通过浏览器登录到 `/#/user`。
- 管理员 `admin / 123456` 可通过浏览器登录到 `/#/admin`。
- 用户工作台截图：`C:/Users/lenovo/AppData/Local/Temp/aifix-live-user-workbench-20260608.png`
- AI 回答截图：`C:/Users/lenovo/AppData/Local/Temp/aifix-live-ai-response-20260608.png`

### 11. 真实工作台数据里仍出现历史乱码/问号数据

复现：

- 登录 `/#/user` 后查看用户工作台首页。

证据：

- 页面中出现 `demo-smoke ????????????????`、`WO... / ? / ???? / ...` 等工单数据。
- 同一页面其他中文正常，说明不是浏览器整体编码问题，更像历史入库数据或接口响应字段已有乱码。

影响：

- 用户会看到不可读的工单标题、优先级或班组字段。
- 如果这些数据进入 AI prompt，会污染检修上下文和后续工单总结。

### 12. 真实 AI 回答等待时间长，前端没有展示 SSE 增量

复现：

- 在用户工作台向 AI 输入：`VF-800 变频器温升异常并伴随风扇异响，现场应该先检查什么？`

结果：

- 页面约 1 分钟内只显示 `AI 正在整理检修建议...`，没有逐字或分段增量输出。
- 最终一次性展示完整回答。

代码位置：

- `frontend/src/views/user/UserWorkbenchView.vue:696` 调用 `api.sendChatMessage(...)` 等最终 Promise。
- `frontend/src/api/modules.ts:550` 虽然暴露 `streamChatRequest(data, callbacks)`，但用户工作台没有传 `onDelta`。

影响：

- 后端已经是 SSE，前端体验却接近阻塞式请求。
- 长模型调用时用户无法判断是系统卡住、检索中、模型生成中还是网络失败。

### 13. 真实 AI 回答仍不满足 `soul.md` 要求的结构

复现：

- 同上 VF-800 温升/风扇异响问题。

结果摘要：

- 最终回答包含“结论、检查步骤、安全前置动作、下一步动作”等内容。
- 未展示 `frontend/soul.md:64` 要求的完整要素：初步判断、可能原因、风险等级、建议检查项、知识库引用、是否生成作业指引、下一步建议。
- 页面最终也没有出现明显的“生成作业指引/智能提交工单/保存为个人经验”闭环入口。

影响：

- 即使真实后端和真实模型可用，AI 输出仍没有达到项目基本说明要求。
- 后续不能只用接口通不通作为 AI 验收依据，需要用内容结构和业务闭环验收。

### 14. 简单问候的 SSE 输出也偏离“简短自然回复”

复现：

- 使用普通用户 dev token 直接请求 `POST /api/ai/chat`，prompt 为 `你好`。

结果：

- HTTP 200，`Content-Type=text/event-stream`，约 8.5 秒返回 32 个 SSE 事件。
- 返回内容不是 1-2 句自然问候，而是较长的助手身份说明和可提问示例。

相关提示词：

- `backend/src/main/resources/prompts/conversation_simple_chat.txt:4` 到 `:8` 要求问候用 1-2 句简短自然回复，且禁止结构化格式。

影响：

- 说明简单问候分类/提示词约束仍不稳定。
- 这也侧面印证 `conversation_system` 与场景 prompt 的冲突会影响真实输出。

### 15. 普通用户真实 token 可访问全量/管理类数据接口

复现：

- 使用 `POST /api/dev/auth/token?role=user` 获取普通用户 token。
- 分别请求：
  - `GET /api/users`
  - `GET /api/work-orders`
  - `GET /api/dashboard`
  - `GET /api/dashboard/charts`
  - `GET /api/admin/overview`

结果：

- `/api/users` 返回 HTTP 200。
- `/api/work-orders` 返回 HTTP 200，包含全量工单数据。
- `/api/dashboard` 返回 HTTP 200，包含全局统计。
- `/api/dashboard/charts` 返回 HTTP 200，包含全局图表统计。
- `/api/admin/overview` 返回 HTTP 403，说明该接口本身是有保护的。

代码位置：

- `backend/src/main/java/com/it/g/aifix/controller/UserController.java:25`
- `backend/src/main/java/com/it/g/aifix/controller/WorkOrderController.java:30`
- `backend/src/main/java/com/it/g/aifix/controller/DashboardController.java:24`

影响：

- 这已经不是静态代码推断，而是真实接口复现的越权/数据泄露风险。
- 普通用户可以看到用户列表、全量工单池和全局 dashboard 数据。

### 16. JSON 与 SSE 响应未声明 UTF-8 charset，非浏览器客户端会解码乱码

复现：

- `Invoke-WebRequest http://127.0.0.1:8080/api/health`
- 直接请求 `POST /api/ai/chat`

结果：

- `/api/health` 的 `Content-Type=application/json`，响应中中文 `成功` 在 PowerShell 中显示为乱码。
- `/api/ai/chat` 的 `Content-Type=text/event-stream`，SSE data 中中文同样被 PowerShell 解码成乱码。
- 浏览器页面显示 AI 中文正常，说明主要是响应头缺少 charset 后，不同客户端按不同默认编码解码。

代码位置：

- `backend/src/main/java/com/it/g/aifix/controller/AiController.java:42` 使用 `MediaType.TEXT_EVENT_STREAM_VALUE`，不含 charset。
- `backend/src/main/java/com/it/g/aifix/common/GlobalExceptionHandler.java:42` 使用 `MediaType.APPLICATION_JSON`，不含 charset。

影响：

- Postman/Apifox/PowerShell/脚本验收可能看到乱码，影响比赛演示和自动化验收。
- 建议统一返回 `application/json;charset=UTF-8` 和 `text/event-stream;charset=UTF-8`，或配置全局编码。

## 2026-06-08 继续补测新增发现

补测环境：

- 后端 Docker 容器继续运行在 `http://127.0.0.1:8080`。
- 前端 Vite 继续运行在 `http://127.0.0.1:5173`。
- 管理员端使用 `admin / 123456` 登录，普通用户接口使用 `worker` 的真实 JWT。
- 新增截图：`C:/Users/lenovo/AppData/Local/Temp/aifix-admin-audit-empty-after-feedback-20260608.png`

### 17. P0：开发 token 接口在 Docker 默认配置下可匿名签发管理员 JWT

复现：

- 未登录直接请求 `POST http://127.0.0.1:8080/api/dev/auth/token?role=admin`。
- 未登录直接请求前端代理 `POST http://127.0.0.1:5173/api/dev/auth/token?role=admin`。

结果：

- 两个入口均返回 HTTP 200。
- 响应数据包含 `roles=ADMINISTRATOR`，并返回 JWT。测试中只记录 token 长度，未记录 token 原文。
- 未登录直接访问 `/api/users`、`/api/work-orders`、`/api/dashboard` 等接口会返回 401，说明真正的问题是匿名可拿管理员 token，而不是所有接口都裸奔。

代码位置：

- `backend/docker-compose.yml:74` 默认 `AIFIX_DEV_AUTH_ENABLED` 为 `true`。
- `backend/src/main/resources/application.yml:47` 到 `:52` 定义 dev auth 配置。
- `backend/src/main/java/com/it/g/aifix/config/WebConfig.java:60` 放行 `/api/dev/auth/**`。
- `backend/src/main/java/com/it/g/aifix/controller/DevAuthController.java:30` 到 `:43` 根据 `role=admin` 直接用管理员账号登录并返回 token。

影响：

- 只要当前 Docker Compose 配置被用于演示、联调或误用于生产，任何人都可以匿名获得管理员身份。
- 因为前端开发代理也透传该路径，攻击者不需要知道后端端口，也能通过 `5173` 访问。

### 18. 普通用户导航与 `soul.md` 要求不一致，且 active 状态不会随点击变化

复现：

- 登录普通用户页面 `/#/user`。
- 点击顶部 `任务中心`、`AI知识库`、`设备台账`、`工作台`、`首页`。

结果：

- URL 始终保持 `/#/user`。
- 页面没有切换到 `soul.md` 要求的“新建工单、智能对话、AI 知识库、我的工单、提交个人经验”一级导航模型。
- 菜单 active 一直停留在 `工作台`，点击其他导航后 active 状态不更新。

代码位置：

- `frontend/soul.md:26` 要求普通用户左侧一级导航必须包含新建工单、智能对话、AI 知识库、我的工单、提交个人经验。
- `frontend/src/views/user/UserWorkbenchView.vue:15` 顶部导航统一 `@click.prevent="scrollWorkbenchSection(item.target)"`。
- `frontend/src/views/user/UserWorkbenchView.vue:364` 到 `:369` 所有导航 `href` 都是 `/#/user`，并且只有 `工作台` 的 `active` 写死为 `true`。

影响：

- 当前普通用户端更像单页锚点工作台，不符合项目基本介绍中的业务导航。
- 关键闭环入口“新建工单 / 我的工单 / 提交个人经验”没有作为一级入口呈现，答辩时容易被认为功能缺失。

### 19. 普通用户“查看工单详情”没有详情页或详情弹窗，只显示提示

复现：

- 普通用户工作台点击当前工单的“查看工单详情”。

结果：

- 页面只出现提示：`当前工单：...，不再跳转静态详情页。`
- 浏览器中没有出现工单详情 modal、drawer 或独立详情视图。

代码位置：

- `frontend/src/views/user/UserWorkbenchView.vue:652` 到 `:657` 的 `viewCurrentWorkOrder()` 只滚动到当前工单区域并弹出 `ElMessage.info`。

影响：

- 普通维修人员无法从工单列表进入完整工单详情、流转记录、处理记录或附件详情。
- 如果静态详情页已归档到 `frontend/del/`，Vue 工作台需要补上等价详情能力，否则用户侧工单闭环断在“查看”动作。

### 20. 后台“分派”按钮没有分派流程，工单详情还会放大历史脏数据

复现：

- 管理员进入 `工单监管`。
- 点击 `WO20260606194513ED26402C` 行的 `查看`。
- 点击同一行 `分派`。

结果：

- `查看` 会打开 `工单详情`，但详情内优先级显示 `?`，联系人显示 `????`，故障描述和 AI 判断包含 `????????????????`。
- `分派` 没有进入分派表单，也没有选择维修人员、班组或提交动作。

代码位置：

- `frontend/src/views/AdminSiteView.vue:80` 的 `查看` 绑定 `viewOrderDetail(scope.row)`。
- `frontend/src/views/AdminSiteView.vue:81` 的 `分派` 只是 `<el-button link>分派</el-button>`，没有 `@click`。

影响：

- 管理员看得到工单池，但无法完成平台治理中最关键的分派动作。
- 历史脏数据不仅停留在列表，还进入详情页和 AI 判断文案，容易污染审核和演示观感。

### 21. 后台用户/设备管理多个按钮是空操作

复现：

- 管理员进入 `用户管理`，点击 `新增用户`。
- 管理员进入 `设备管理`，点击 `新增设备`。

结果：

- 两个按钮点击后都没有弹窗、表单、抽屉或跳转，只是按钮获得焦点。
- 页面中的 `编辑`、`停用`、`维护` 也没有绑定处理函数。

代码位置：

- `frontend/src/views/AdminSiteView.vue:126` 的 `新增用户` 没有 `@click`。
- `frontend/src/views/AdminSiteView.vue:131` 的 `编辑` / `停用` 没有 `@click`。
- `frontend/src/views/AdminSiteView.vue:138` 的 `新增设备` 没有 `@click`。
- `frontend/src/views/AdminSiteView.vue:143` 的 `维护` 没有 `@click`。

影响：

- 后台管理页看起来有 CRUD 入口，但真实浏览器操作无法新增用户、停用用户、新增设备或维护设备。
- 这类空按钮在验收时风险很高，因为页面第一眼像完成，实际动作不可用。

### 22. AI 反馈提交队列与管理员“经验审核”页面未打通

复现：

- 使用普通用户 token 提交一条标记为 `codex-audit` 的 `POST /api/ai/feedback` 测试反馈。
- 使用管理员 token 查询：
  - `GET /api/audit/feedbacks`
  - `GET /api/experiences`
  - `GET /api/experiences?status=待审核`
- 在浏览器进入管理员端 `经验审核` 页面。

结果：

- `POST /api/ai/feedback` 成功落库，返回反馈 id `8`。
- `GET /api/audit/feedbacks` 返回 1 条。
- `GET /api/experiences` 和 `GET /api/experiences?status=待审核` 均返回 0 条。
- 管理员端 `经验审核` 页面仍显示 `No Data`。

代码位置：

- `frontend/src/views/user/UserWorkbenchView.vue:800` 到 `:812` 提交 `/api/ai/feedback` 后提示“AI反馈已提交审核队列，可到管理员端‘审核中心’处理”。
- `frontend/src/api/modules.ts:609` 到 `:610` 用户 AI 反馈走 `/ai/feedback`。
- `backend/src/main/java/com/it/g/aifix/controller/AiFeedbackController.java:23` 到 `:48` 后端反馈接口落到 AI 反馈服务。
- `frontend/src/views/AdminSiteView.vue:289` 管理员 `经验审核` 页面加载的是 `api.getExperienceSubmissions(...)`。
- `frontend/src/api/modules.ts:600` 到 `:601` `getExperienceSubmissions` 走 `/experiences`。
- `backend/src/main/java/com/it/g/aifix/controller/AuditFeedbackController.java:29` 到 `:77` 实际 AI 反馈审核接口是 `/api/audit/feedbacks`。

影响：

- 用户端已经允许“提交 AI 反馈”，但管理员页面看不到这条待审核反馈。
- “AI 生成内容必须允许人工确认、修改和沉淀”的闭环断在审核入口，反馈不能自然沉淀到知识库。

### 23. 真实后台用户列表仍出现审核员/REVIEWER 种子数据

复现：

- 管理员进入 `用户管理`。

结果：

- 用户表显示 `管理员`、`审核员`、`维修人员` 三条启用记录。

代码位置：

- `frontend/soul.md:13` 明确系统中不再存在审核员角色。
- `backend/src/main/resources/db/schema.sql:374` 到 `:377` 仍插入 `REVIEWER / 审核员` 角色。
- `backend/src/main/java/com/it/g/aifix/config/DemoDataInitializer.java:48` 到 `:54` 仍创建 `reviewerRole` 和 `auditor / 审核员` 用户。

影响：

- 这不是只存在于文档或代码里的残留，真实后台页面已经能看到审核员用户。
- 和管理员治理域“管理员负责经验审核”的角色边界冲突。

## 2026-06-08 第二轮继续补测新增发现

补测环境：

- 后端 Docker 容器继续运行在 `http://127.0.0.1:8080`。
- 前端 Vite 继续运行在 `http://127.0.0.1:5173`。
- 普通用户使用 `worker / 123456` 通过浏览器真实登录。
- 新增写入测试数据均使用 `codex-audit` 前缀，便于后续清理。

### 24. 普通用户端缺少 `soul.md` 要求的作业指引、智能提交工单和提交个人经验闭环

复现：

- 普通用户登录 `/#/user`。
- 在可访问页面快照和多次滚动后搜索以下关键词：
  - `生成作业指引`
  - `作业指引`
  - `智能提交工单`
  - `生成处理总结`
  - `保存为个人经验`
  - `提交个人经验`
  - `我的工单`
  - `新建工单`
  - `多模态检索`

结果：

- 上述关键词在当前用户工作台真实页面中均未出现。
- 只有 `提交AI反馈`、`查看设备详情`、`清空对话` 等普通聊天辅助动作。
- 登录态下直接访问旧式知识库路径 `http://127.0.0.1:5173/#/knowledge` 会跳到 `/#/user/login`，没有知识库路由兼容入口。

代码位置：

- `frontend/soul.md:26` 到 `:32` 要求普通用户导航、作业指引、多模态检索、智能提交工单和经验沉淀闭环。
- `frontend/soul.md:73` 到 `:75` 要求作业指引步骤、完成提示和最终按钮。
- `frontend/src/router/index.ts:40` 到 `:52` 只有 `/user` 和 `/admin` 两个正式业务路由，没有知识库、多模态检索、作业指引、我的工单或提交个人经验路由。
- `frontend/src/views/user/UserWorkbenchView.vue` 没有调用 `api.submitSmartWorkOrder`、`api.generateGuideFromSearch`、`api.submitExperience`。
- `frontend/src/api/modules.ts:597` 到 `:660` 已暴露提交经验、作业指引、智能提交工单接口，但用户工作台未接入。

补充接口验证：

- 普通用户直接 `POST /api/experiences` 提交 `codex-audit-experience-20260608012411`，后端成功返回 id `12`、状态 `待审核`。
- 管理员直接 `GET /api/experiences?keyword=codex-audit-experience-20260608012411` 能查到 1 条。
- 说明后端“提交个人经验 -> 管理员经验审核”队列可用，主要断点在普通用户前端没有入口。

影响：

- 项目核心闭环没有在普通用户网页中形成可操作流程。
- 即使后端已有部分能力，答辩或真实验收会以页面为准，用户无法完成从 AI 对话到作业指引、工单提交、个人经验沉淀的链路。

### 25. 工单创建默认归属错误，普通用户还能更新/关闭“我的工单”看不到的工单

复现：

- 使用普通用户 token 调用 `POST /api/work-orders` 创建测试工单 `codex-audit-default-contact-20260608012154`，请求体不传 `contact`。
- 用同一 token 查询：
  - `GET /api/work-orders?keyword=codex-audit-default-contact-20260608012154`
  - `GET /api/work-orders/my?keyword=codex-audit-default-contact-20260608012154`
- 再用同一普通用户 token 调用：
  - `PUT /api/work-orders/WO20260608012154E1D64548`
  - `POST /api/work-orders/WO20260608012154E1D64548/close`

结果：

- 创建成功，返回 id `10`、工单号 `WO20260608012154E1D64548`。
- 创建后的 `contact` 是 `当前用户`。
- 全局工单查询返回 1 条。
- `/api/work-orders/my` 返回 0 条。
- 该普通用户仍可 `PUT` 更新这条“我的工单”看不到的工单，返回业务 code `200`。
- 该普通用户仍可关闭这条工单，返回业务 code `200`。

代码位置：

- `backend/src/main/java/com/it/g/aifix/controller/WorkOrderController.java:30` 到 `:85` 工单列表、详情、创建、更新、关闭、智能提交均无方法级角色或归属校验。
- `backend/src/main/java/com/it/g/aifix/service/WorkOrderService.java:54` 到 `:58` `/work-orders/my` 按当前用户名查 `contact`。
- `backend/src/main/java/com/it/g/aifix/service/WorkOrderService.java:246` 创建时默认 `contact` 为 `handler` 或 `当前用户`，不是当前登录用户名。
- `backend/src/main/java/com/it/g/aifix/service/WorkOrderService.java:191` 到 `:219` 更新和关闭只按 id/工单号查记录，不校验当前用户是否可操作。

影响：

- 普通用户创建的工单可能“创建成功但我的工单不可见”。
- 普通用户可以修改或关闭不属于自己视图范围的工单，和工单监管/普通用户边界冲突。
- 这会直接破坏 `soul.md:31` 的“提交后必须能在我的工单中看到”。

### 26. 普通用户可直接新增、更新、删除知识库条目

复现：

- 使用普通用户 token 创建测试知识条目：
  - `POST /api/knowledge/items`
  - title: `codex-audit-knowledge-item-20260608012516`
- 使用同一个普通用户 token 更新该条目：
  - `PUT /api/knowledge/items/13`
- 使用同一个普通用户 token 删除该条目：
  - `DELETE /api/knowledge/items/13`

结果：

- 新增返回业务 code `200`，生成知识条目 id `13`，状态 `PENDING`。
- 更新返回业务 code `200`，标题被改为 `codex-audit-knowledge-item-20260608012516-updated`。
- 删除返回业务 code `200`，`deleted=true`。

代码位置：

- `backend/src/main/java/com/it/g/aifix/controller/FrontendIntegrationController.java:79` 到 `:94` 的知识条目新增、更新、删除接口没有 `@RequireRoles`。
- `backend/src/main/java/com/it/g/aifix/service/FrontendIntegrationService.java:152` 到 `:188` 对知识条目执行新增、更新、软删除，并写管理员日志。

影响：

- 普通用户绕过管理员端页面即可直接修改知识库条目。
- 即使新增是 `PENDING`，更新和删除也不应对普通用户开放到任意条目级别。
- 这和 `soul.md:33` 中“管理员负责知识库管理”的边界冲突。

### 27. 作业指引基础模板为空，生成接口未接入前端

复现：

- 使用普通用户 token 调用 `GET /api/workflow/repair-steps`。
- 使用普通用户 token 调用 `POST /api/workflow/generate-guide`。

结果：

- `/api/workflow/repair-steps` 返回 0 条。
- `/api/workflow/generate-guide` 返回 4 个 fallback 步骤，字段包含 `id,index,title,risk,content,tip,status`，其中后续步骤带 `locked` 状态。
- 但是用户工作台没有调用该接口，也没有渲染步骤完成、确认完成、生成总结、智能提交工单的 UI。

代码位置：

- `backend/src/main/java/com/it/g/aifix/service/WorkflowService.java:36` 到 `:68` `/repair-steps` 依赖已启用 SOP 模板，当前真实库返回空。
- `backend/src/main/java/com/it/g/aifix/service/WorkflowService.java:71` 到 `:152` `/generate-guide` 可以生成 fallback 步骤。
- `frontend/src/views/user/UserWorkbenchView.vue` 未接入 `api.getRepairSteps()` 或 `api.generateGuideFromSearch()`。

影响：

- 后端存在“生成作业指引”的雏形，但基础模板为空，前端也没有消费。
- 用户无法按 `soul.md` 要求逐步确认和解锁作业指引，后续智能提交工单自然无法发生。

### 28. 部分接口错误仍返回 HTTP 200，业务 code 才是 400

复现：

- 使用普通用户 token 调用 `POST /api/knowledge/search/hybrid`，传入不符合 `HybridSearchRequest` 的请求体：
  - `{"query":"VF-800 风扇 温升","topK":3}`

结果：

- HTTP 状态码为 `200`。
- 响应体为 `{"code":400,"message":"请求体格式错误，请检查 JSON 字段类型和结构","data":null}`。

代码位置：

- `backend/src/main/java/com/it/g/aifix/common/GlobalExceptionHandler.java:42` 到 `:83` 多个参数/请求体异常处理器都标注 `@ResponseStatus(HttpStatus.OK)`。

影响：

- 网关、监控、脚本和浏览器 fetch 只能看到 HTTP 200，容易把失败请求当成功。
- 需要前端额外完全依赖业务 code，否则错误会被误处理。

### 29. 知识库精确检索相关性异常

复现：

- 使用普通用户 token 调用：
  - `POST /api/knowledge/search`
  - body: `{"query":"摩托车发动机维修手册","mode":"exact","topK":5}`

结果：

- 业务 code 返回 `200`。
- 返回结果首条不是 `摩托车发动机维修手册`，而是 `AI修正知识：高压水泵振动温升检修经验`。
- 同一知识库列表中能看到 `摩托车发动机维修手册` 文档，因此这不是查询词不存在。

影响：

- “精确检索”对已有同名文档没有优先命中，用户很难信任 AI 知识库检索结果。
- 这会削弱多模态/知识库检索对智能对话和作业指引的支撑。

## 2026-06-08 第三轮认证与日志补测新增发现

补测环境：

- 后端 Docker 容器继续运行在 `http://127.0.0.1:8080`。
- 使用真实 `worker / 123456` 登录 token 测试认证接口。
- 通过 `docker compose logs --tail=200 backend` 检查后端真实日志。

### 30. 前端退出只清本地状态，没有调用后端 `/auth/logout` 撤销 token

复现：

- 直接使用后端认证接口验证：
  - `POST /api/auth/login`
  - `GET /api/user/overview`
  - `POST /api/auth/logout`
  - 再次 `GET /api/user/overview`
- 结果表明后端 logout 本身可用：直接 logout 返回 HTTP 200，之后旧 token 访问 `/api/user/overview` 返回 401。
- 再检查前端退出实现。

代码位置：

- `frontend/src/stores/auth.ts:45` 到 `:50` 的 `logout()` 只清空 Pinia 状态和 `localStorage`。
- `frontend/src/views/AdminSiteView.vue:332` 到 `:335` 管理员退出调用的是 `auth.logout()`，没有 `await api.logout()`。
- `frontend/src/api/modules.ts:501` 到 `:502` 已经存在 `api.logout()`，但页面/store 未使用。

影响：

- 浏览器页面退出只是“本地退出”，服务端 token session 不会被撤销。
- 如果 token 已被复制或泄露，用户点击退出并不能让旧 token 失效。
- 后端已经具备正确撤销能力，前端需要在清本地状态前调用 `/api/auth/logout`，并处理失败兜底。

### 31. 作业指引和工单总结的异步大模型调用丢失登录上下文，只能走 fallback

复现：

- 使用普通用户 token 调用 `POST /api/workflow/generate-guide`。
- 使用普通用户 token 调用 `POST /api/work-orders/summary`。
- 查看后端日志。

结果：

- `/api/workflow/generate-guide` 表面返回 4 个 fallback 步骤。
- 后端日志出现：
  - `generateGuide LLM调用失败: com.it.g.aifix.common.BusinessException: 用户未登录`
- `/api/work-orders/summary` 返回业务 code `200`，但 `generationMode=FAST_FALLBACK`。
- 后端日志出现：
  - `workOrderSummary LLM调用失败: com.it.g.aifix.common.BusinessException: 用户未登录`

代码位置：

- `backend/src/main/java/com/it/g/aifix/service/WorkflowService.java:87` 使用 `CompletableFuture.supplyAsync(() -> languageModelService.chat(null, guidePrompt))`。
- `backend/src/main/java/com/it/g/aifix/service/WorkOrderService.java:84` 使用 `CompletableFuture.supplyAsync(() -> languageModelService.chat(null, summaryPrompt))`。
- 这类异步线程没有携带 `UserContextHolder` 中的认证上下文，而模型服务会依赖当前登录用户。

影响：

- 用户明明带了有效 JWT，请求进入 service 后却在异步模型线程中变成“用户未登录”。
- 作业指引和工单总结看似成功，实际走的是规则 fallback，不是真实大模型生成。
- 这会掩盖模型调用失败，导致演示时误以为 AI 闭环可用。

## 2026-06-08 第四轮 Agent 与前后端契约补测新增发现

补测环境：

- 后端 Docker 容器继续运行在 `http://127.0.0.1:8080`。
- 使用普通用户真实 token 调用 Agent 接口。
- 本轮没有确认任何 Agent 工具，因此没有执行真实工单提交。

### 32. Agent 草稿接口传入不存在的 `conversationId` 会外键失败并返回业务 500

复现：

- 使用普通用户 token 调用 `POST /api/agent/work-orders/draft`。
- 请求体包含不存在的 `conversationId=codex-agent-audit-20260608`。

结果：

- HTTP 状态码为 `200`。
- 响应体为 `{"code":500,"message":"系统繁忙，请稍后重试","data":null}`。
- 后端日志显示：
  - `Cannot add or update a child row: a foreign key constraint fails (aifix.agent_runs, CONSTRAINT fk_agent_runs_session FOREIGN KEY (conversation_id) REFERENCES chat_sessions (conversation_id))`

代码位置：

- `backend/src/main/java/com/it/g/aifix/service/AgentOrchestratorService.java:127` 到 `:139` 启动异步 run 前先 `initializeRun(...)`。
- `backend/src/main/java/com/it/g/aifix/service/AgentOrchestratorService.java:187` 附近插入 `agent_runs`。
- 数据库 `agent_runs.conversation_id` 依赖 `chat_sessions.conversation_id` 外键。

影响：

- Agent 接口没有在 API 层校验 conversationId 是否存在，也没有自动创建会话或给出可理解的 400 错误。
- 前端如果传了一个已经丢失、未创建或本地生成的 conversationId，会直接得到“系统繁忙”，无法知道真实原因。

### 33. Agent 不传 `conversationId` 虽能运行，但没有生成待确认工单草稿

复现：

- 使用普通用户 token 调用 `POST /api/agent/work-orders/draft`，不传 `conversationId`。
- 请求内容为 `VF-800 变频器温升异常并伴随风扇异响，请生成一个待确认工单草稿`。
- 等待 8 秒后查询：
  - `GET /api/agent/runs/run-20260608014407-80ca02de`
  - `GET /api/agent/tool-confirmations/pending?runId=run-20260608014407-80ca02de`

结果：

- 启动返回 runId `run-20260608014407-80ca02de`。
- 最终 run 状态为 `PARTIAL_SUCCESS`。
- 步骤状态为：
  - `1:device_lookup:SUCCESS`
  - `2:knowledge_search:SUCCESS`
  - `3:sop_lookup:FAILED`
  - `4:<summary>:SUCCESS`
- 待确认工具数量为 0。
- 输出中 `pendingConfirmations` 数量为 0。
- 没有 `work_order_submit` 待确认工具，因此并没有形成“待确认工单草稿”。

代码位置：

- `backend/src/main/java/com/it/g/aifix/controller/AgentController.java:51` 到 `:55` 接口描述为“智能开单 Agent”。
- `backend/src/main/java/com/it/g/aifix/service/AgentOrchestratorService.java:219` 到 `:224` 如果存在 confirmation 才进入 `WAITING_CONFIRMATION`。
- 本次真实 run 未产生 `WorkOrderSubmitAgentTool.TOOL_NAME` 对应的待确认步骤。

影响：

- 用户调用“智能开单 Agent”后看到 run 完成/部分成功，但没有可确认的工单提交动作。
- 这和接口名称、文档描述、项目“智能提交工单”闭环目标不一致。
- SOP 缺失会让 Agent 降级为分析摘要，而不是进入工单草稿确认。

### 34. 前端声明 `/auth/me` 和 `/auth/reset-password`，后端没有对应接口

复现：

- 使用普通用户 token 调用：
  - `GET /api/auth/me`
  - `POST /api/auth/reset-password`

结果：

- 两个请求均返回 HTTP 200。
- 响应体均为业务 code `500`，message 为 `系统繁忙，请稍后重试`。
- 后端日志对 `/api/auth/reset-password` 记录：
  - `NoResourceFoundException: No static resource api/auth/reset-password`

代码位置：

- `frontend/src/api/modules.ts:40` 声明 `resetPassword: { method: 'POST', path: '/auth/reset-password' }`。
- `frontend/src/api/modules.ts:42` 声明 `currentUser: { method: 'GET', path: '/auth/me' }`。
- `frontend/src/api/modules.ts:498` 到 `:505` 暴露 `resetPassword()` 和 `getCurrentUser()`。
- `backend/src/main/java/com/it/g/aifix/controller/AuthController.java:27` 到 `:49` 只有 `register`、`login`、`refresh`、`logout`，没有 `/me` 和 `/reset-password`。

影响：

- 前端 API 契约与后端不一致。
- 一旦页面或后续逻辑调用 `getCurrentUser()` / `resetPassword()`，用户会看到“系统繁忙”，而不是正确的当前用户或找回密码流程。
- 这也再次暴露缺失路由/静态资源异常被全局包装成 HTTP 200 + 业务 500 的问题。

## 2026-06-08 第五轮知识库审核隔离补测新增发现

补测环境：

- 后端 Docker 容器继续运行在 `http://127.0.0.1:8080`。
- 使用普通用户真实 token 查询知识库列表、详情、viewer、文件和上传接口。
- 本轮临时上传的 `codex-audit-upload-20260608015035` 文档已通过普通用户 token 调用删除接口软删除，避免继续污染前台列表。

### 35. 普通用户可查看和下载待审核知识文档

复现：

- 使用普通用户 token 查询：
  - `GET /api/knowledge/documents`
  - `GET /api/knowledge/documents?reviewStatus=PENDING`
  - `GET /api/knowledge`
- 使用普通用户 token 访问待审核文档 id `12`：
  - `GET /api/knowledge/documents/12`
  - `GET /api/knowledge/documents/12/viewer`
  - `GET /api/knowledge/documents/12/file`

结果：

- `/api/knowledge/documents` 返回 9 条，首条就是 `codex-audit-experience-20260608012411`，状态 `PENDING`。
- `/api/knowledge/documents?reviewStatus=PENDING` 返回 1 条，普通用户能直接枚举待审核文档。
- `/api/knowledge` 返回 9 条，也包含该 `PENDING` 文档。
- 普通用户访问 `/api/knowledge/documents/12` 返回 HTTP 200。
- 普通用户访问 `/api/knowledge/documents/12/viewer` 返回 HTTP 200。
- 普通用户访问 `/api/knowledge/documents/12/file` 返回 HTTP 200，并能读取原始文本文件。

代码位置：

- `backend/src/main/java/com/it/g/aifix/controller/KnowledgeDocumentController.java:47` 到 `:57` 文档列表和详情接口没有角色/审核状态限制。
- `backend/src/main/java/com/it/g/aifix/controller/KnowledgeViewerController.java` 的 viewer/file 读取接口没有按审核状态过滤。
- `backend/src/main/java/com/it/g/aifix/controller/KnowledgeController.java:35` 到 `:41` `/api/knowledge` 调用 `listForMvp(...)`。
- `backend/src/main/java/com/it/g/aifix/service/KnowledgeDocumentService.java:134` 到 `:147` `listForMvp(...)` 只过滤 `deleted=0`，没有限制 `ReviewStatus.APPROVED`。
- `frontend/src/api/modules.ts:553` 和 `:556` 暴露 `/knowledge` 与 `/knowledge/documents`。
- `frontend/src/views/user/UserWorkbenchView.vue:452`、`:501`、`:570` 用户工作台推荐知识直接消费该列表并读取 `reviewStatus/status`。

影响：

- 待审核内容在管理员审核前已经对普通用户可见，甚至可下载原文件。
- “管理员审核通过后进入 AI 知识库”的边界被破坏。
- 如果待审核内容包含错误经验、敏感现场描述或未确认 AI 修正，会提前污染用户知识推荐。

### 36. 普通用户可通过 `sourceType=FRONTEND_UPLOAD` 上传并自动审核通过知识文档

复现：

- 使用普通用户 token 调用 `POST /api/knowledge/documents` multipart 上传小 TXT 文件。
- 表单字段：
  - `title=codex-audit-upload-20260608015035`
  - `sourceType=FRONTEND_UPLOAD`
  - `file=@codex-audit-upload-20260608015035.txt`

结果：

- 上传返回业务 code `200`。
- 新文档 id 为 `14`。
- `reviewStatus=APPROVED`。
- `sourceType=FRONTEND_UPLOAD`。
- `parseStatus=UPLOADED`，`vectorStatus=NOT_INDEXED`。
- 随后使用同一普通用户 token 调用 `DELETE /api/knowledge/items/14`，返回 `deleted=true`，说明普通用户还可软删除该文档。

代码位置：

- `backend/src/main/java/com/it/g/aifix/controller/KnowledgeDocumentController.java:35` 到 `:45` 上传接口允许 `RoleCodes.USER`。
- `backend/src/main/java/com/it/g/aifix/service/KnowledgeDocumentService.java:82` 到 `:101` 当 `sourceType=FRONTEND_UPLOAD` 时设置 `autoApprove=true`，并直接写入 `ReviewStatus.APPROVED`。
- `backend/src/main/java/com/it/g/aifix/controller/FrontendIntegrationController.java:91` 到 `:94` 知识条目删除接口无角色限制。

影响：

- 普通用户可以通过手工请求伪造 `FRONTEND_UPLOAD`，绕过管理员审核直接发布知识文档。
- 这和“用户提交个人经验 -> 管理员审核 -> 进入知识库”的业务链路冲突。
- 自动通过后的文档可能进入前台知识列表和后续索引任务，污染 AI 检索基础。

## 建议修复优先级

1. 立刻关闭或隔离 dev auth：Docker 默认 `AIFIX_DEV_AUTH_ENABLED` 不能为 `true`，`/api/dev/auth/**` 不能在可共享环境匿名签发管理员 JWT。
2. 先修 Windows Maven Wrapper 和 Java 17 开发环境，保证 `.\mvnw.cmd test` / `.\mvnw.cmd spring-boot:run` 可复现。
3. 给普通用户接口补权限边界，至少限制 `/api/users`、`/api/work-orders`、`/api/dashboard`、`/api/dashboard/charts` 的普通用户访问范围。
4. 修工单写权限和归属：创建时绑定当前用户，`/work-orders/my` 必须能看到自己的提交；更新/关闭必须做角色和归属校验。
5. 修知识库审核隔离：普通用户只能查看 `APPROVED` 文档；待审核/驳回文档的详情、viewer、file 都必须受角色和状态保护。
6. 修知识库写权限：普通用户不能任意新增、更新、删除知识条目，也不能通过 `sourceType=FRONTEND_UPLOAD` 自动审核通过；用户贡献内容应走“个人经验/待审核”队列。
7. 修异步模型调用上下文：`generate-guide`、`work-orders/summary` 等异步任务要携带当前认证上下文，避免真实请求走 fallback。
8. 前端退出必须调用后端 `/api/auth/logout` 撤销 token session，再清本地状态。
9. 修 Agent 草稿链路：conversationId 要校验/自动创建，Agent 需要稳定生成 `work_order_submit` 待确认工具，而不是只返回分析摘要。
10. 重构普通用户导航与工作台：对齐 `soul.md` 的一级入口，并补齐工单详情、我的工单、提交个人经验闭环。
11. 打通作业指引和智能提交工单：前端接入 `/workflow/generate-guide`、步骤确认、生成总结、`/work-orders/smart-submit`。
12. 打通 AI 反馈审核：管理员端要接 `/api/audit/feedbacks`，或把用户反馈统一转成 `/api/experiences` 队列，避免双队列断链。
13. 补后台管理真实操作：工单分派、用户新增/编辑/停用、设备新增/维护必须有表单、权限校验和可复核结果。
14. 修前后端 API 契约：补齐或移除 `/auth/me`、`/auth/reset-password` 等前端已声明但后端不存在的接口。
15. 统一 AI provider 默认值，明确本地、Docker、生产到底用 Qwen 还是 MIMO，并让启动安全检查覆盖实际 chat provider。
16. 重构 AI prompt 注入方式：RAG prompt 应作为 system/developer 级约束或替换系统 prompt，不应和 `conversation_system` 同时打架。
17. 决定是否保留 MIMO evidence mode；如果保留，需要在 UI 和文档里说明“证据模式非模型生成”，并补安全格式校验。
18. 修接口错误 HTTP 状态：参数错误、请求体错误、上传错误、未处理异常不应统一返回 HTTP 200。
19. 修知识库检索排序和精确命中，保证同名文档在 exact 模式下可优先返回。
20. 前端接入 Agent run、工具确认和智能提交工单闭环。
21. 移除 reviewer/REVIEWER 角色残留，或更新 `soul.md` 重新确认角色模型。
22. 合并登录错误提示，只保留一条用户可理解的错误文案。
23. 用户工作台消费 SSE delta，避免真实 AI 调用时长时间无反馈。
