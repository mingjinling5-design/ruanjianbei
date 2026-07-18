# Aifix 智能设备检修系统

[![CI](https://github.com/mingjinling5-design/ruanjianbei/actions/workflows/ci.yml/badge.svg?branch=frontend)](https://github.com/mingjinling5-design/ruanjianbei/actions/workflows/ci.yml)

Aifix 是面向工业设备检修场景的智能运维系统。系统将设备台账、检修工单、安全许可、标准作业指引（SOP）、知识库、多模态检索和 AI 辅助诊断连接为一条可追溯的业务链路，帮助维修人员从发现故障走到安全处置，也帮助管理员完成资源调度、风险复核和工单闭环。

系统只保留两种正式角色：`ADMINISTRATOR`（管理员）和 `USER`（维修人员）。AI 输出始终作为辅助建议，关键操作仍由真实用户确认，知识来源、工单状态、安全记录和操作日志用于解释每一步为什么有效。

## 当前交付状态

当前交付分支为 [`frontend`](https://github.com/mingjinling5-design/ruanjianbei/tree/frontend)，交付版本为 **AIFix V1.0.0**，最后一次完整审查日期为 **2026-07-18**。本次审查不是只检查页面能否打开，而是同时验证代码、数据库迁移、配置、运行依赖、真实接口、AI/RAG、浏览器流程、交付包和文档一致性。

| 维度 | 当前结论 | 可核验证据 |
| --- | --- | --- |
| 仓库完整性 | 本次提交后 736 个受控文件全部存在，未发现疑似密钥 | Git 文件审计、敏感模式扫描 |
| 后端质量 | 183/183 测试通过 | Maven Surefire 汇总 |
| 前端质量 | TypeScript 与生产构建通过，入口审计通过 | `npm run build`、`npm run audit:entry` |
| 浏览器流程 | 46/46 通过，覆盖桌面、笔记本、平板和手机 | Playwright Chromium 单 worker 回归 |
| 真实业务接口 | 健康、登录、CRUD、Chat/RAG、SSE 均通过 | 最小验证、CRUD、Chat/RAG 冒烟 |
| 检索质量 | 27/27 通过，关键词与引用覆盖率均为 100% | Qwen embedding/rerank 质量回归 |
| 完整 MVP | 10/10 通过 | 上传、审核、索引、检索、AI、工单、看板、质量回归 |
| 数据迁移 | 36 个 Flyway 迁移，无重复版本 | 迁移清单审计，当前最高 V37 |
| 文档 | 53 份 Markdown 本地链接无失效项 | 文档链接审计 |
| 交付 | 安装包、源码包、SHA-256 和六类正式文档齐全 | `release/`、`交付材料/` |

完整审查证据、发现的问题、修复项和残余风险见 [项目完整性与成功性审查报告](交付材料/07_项目完整性审查报告.md)。

## 目录

- [项目特点](#项目特点)
- [当前交付状态](#当前交付状态)
- [核心业务能力](#核心业务能力)
- [业务闭环](#业务闭环)
- [角色与权限](#角色与权限)
- [新手教学](#新手教学)
- [系统架构](#系统架构)
- [技术栈](#技术栈)
- [目录结构](#目录结构)
- [快速开始](#快速开始)
- [本地开发](#本地开发)
- [配置说明](#配置说明)
- [测试与质量验证](#测试与质量验证)
- [交付包与版本校验](#交付包与版本校验)
- [生产部署](#生产部署)
- [安全设计](#安全设计)
- [已知边界](#已知边界)
- [常见问题](#常见问题)
- [文档索引](#文档索引)

## 项目特点

- **真实业务闭环**：设备、工单、班组、许可证、SOP、备件、维修记录和审核结果均使用真实接口与数据库数据。
- **有依据的 AI 诊断**：文本、图片、设备型号和现场描述共同参与检索，回答可回到原始文档、页码或知识条目核对。
- **多模态 RAG**：支持文档解析、文本分块、图片资产提取、文本/图片向量召回、关键词补强、重排和低置信度拒答。
- **受控 Agent 操作**：Agent 可以查询设备、检索知识、生成工单草稿；涉及写入的工具必须经过人工确认。
- **安全作业约束**：高风险检修通过安全许可证、停机断电、挂牌上锁、零能量验证、现场证据和签名复核进行约束。
- **双角色权限模型**：维修人员负责执行已分派任务，管理员负责治理、分派、审批和最终关闭，历史审核记录不会因角色收口而丢失。
- **可重复质量验证**：提供单元测试、浏览器 E2E、核心 CRUD 冒烟、Chat/RAG 冒烟和检索质量回归脚本。
- **国产化交付**：支持构建 LoongArch / 银河麒麟部署包，生产运行不依赖 Docker。

“通过完整审查”表示当前仓库在本节所列环境和数据上达到可构建、可启动、可回归、可交付的 V1.0.0 基线，不等同于对任意硬件规模、任意第三方模型服务或所有生产网络条件作无限保证。容量、灾备、目标 LoongArch 硬件和组织级安全合规仍需在实际部署环境验收。

## 核心业务能力

| 业务域 | 主要能力 | 形成的结果 |
| --- | --- | --- |
| 设备管理 | 设备台账、型号、区域、状态、检测值、趋势、健康度、可靠性、设备 BOM | 可定位、可量化的设备档案 |
| 工单管理 | 创建、分派、接单、暂停、恢复、维修记录、待确认、关闭、SLA 跟踪 | 完整的检修责任链和状态历史 |
| 知识管理 | 知识库、文本条目、文件上传、审核、解析、分块、索引、原文查看 | 可检索、可审核、可追溯的知识资产 |
| AI 检修 | 智能问答、故障诊断、图片识别、知识引用、风险提示、AI 可信度评估 | 有证据边界的辅助建议 |
| 多模态检索 | 文本检索、图片辅助检索、设备型号过滤、关键词召回、向量召回、重排 | 更精确的手册、案例和标准定位 |
| 安全与 SOP | 安全许可证、PPE、现场证据、双人复核、步骤化 SOP、检测数据记录 | 可审核的安全执行记录 |
| 运维增强 | 维修班组、备件库存、库存流水、预防性维护、MTBF、MTTR、停机分析 | 可调度的资源和可靠性指标 |
| 平台治理 | 用户、角色、公告、通知、系统设置、操作日志、质量回归 | 可维护、可审计的平台运行状态 |
| 离线与国产化 | PWA 离线检修、联网同步、LoongArch 本地规则推理、麒麟部署包 | 弱网和目标架构下的交付能力 |

更完整的新增、查询、修改和删除策略见 [CRUD 能力矩阵](backend/doc/crud_capability.md)。

## 业务闭环

```mermaid
flowchart LR
    A[发现设备异常] --> B[选择真实设备并记录现场参数]
    B --> C[检索手册、案例和标准]
    C --> D[AI 辅助诊断并展示知识来源]
    D --> E{是否需要现场检修}
    E -- 否 --> F[记录结论与反馈]
    E -- 是 --> G[管理员创建并分派工单]
    G --> H[维修人员接单]
    H --> I[安全许可与 SOP 执行]
    I --> J[备件领用、检测和维修记录]
    J --> K[提交待确认]
    K --> L[管理员复核并关闭工单]
    L --> M[沉淀维修经验与可靠性指标]
    M --> C
```

这条链路遵循三个原则：

1. 先确认真实设备和现场数据，再使用 AI。
2. 先核对知识来源和安全条件，再执行高风险操作。
3. 维修人员提交结果，管理员完成最终治理闭环。

## 角色与权限

| 能力 | 维修人员 `USER` | 管理员 `ADMINISTRATOR` |
| --- | --- | --- |
| 查看设备、知识和本人通知 | 支持 | 支持 |
| 使用知识检索和 AI 诊断 | 支持 | 支持 |
| 查看、接收和处理本人工单 | 支持 | 可查看和治理全部工单 |
| 录入设备检测值和维修记录 | 支持 | 支持 |
| 执行安全许可和 SOP | 支持 | 复核和监督 |
| 创建/修改设备、班组和备件 | 不支持 | 支持 |
| 创建用户、调整状态和重置密码 | 不支持 | 支持 |
| 审核知识、经验和安全许可证 | 不支持 | 支持 |
| 分派任务、确认结果和关闭工单 | 不支持 | 支持 |
| 查看质量回归和平台日志 | 不支持 | 支持 |

公开注册的新账号只会获得维修人员角色。后端接口使用 JWT、Redis 会话和方法级角色注解共同校验权限，不能只依赖前端菜单隐藏。

## 新手教学

登录后，页面右侧的问号按钮可打开“新手教学中心”。教学按当前登录角色自动切换，支持首次登录提示、推荐课程、全部课程、进度保存、继续学习、重新学习和移动端布局。

### 维修人员推荐路线

**从发现问题到获得可信建议**：

1. 首页与全局导航：识别任务、工作台、知识库、设备和个人入口。
2. 智能知识库：使用“设备型号 + 故障现象 + 参数/部件”检索并打开原文。
3. 智能检修工作台：选择真实设备、补充现场条件、提交诊断并核对依据。

全部课程继续覆盖任务中心、工单现场闭环、设备检测、维护协同和账号设置。涉及工单或设备详情的章节会检查真实数据；没有可演示对象时，教学会明确提示先由管理员创建并分派数据，不会伪造操作结果。

### 管理员推荐路线

**从识别风险到完成工单治理**：

1. 管理总览：从待办、超时、异常设备和班组负载判断优先事项。
2. 工单调度：选择真实人员和班组完成分派。
3. 工单治理：监督安全、进度和维修结论，满足条件后关闭工单。

全部管理员课程还覆盖知识审核、设备、用户、班组、安全许可证、备件、维护计划、公告、日志、质量回归、系统设置和运维驾驶舱。

## 系统架构

```mermaid
flowchart TB
    subgraph Client[客户端]
        Browser[Vue 3 Web / PWA]
    end

    subgraph Gateway[访问层]
        Nginx[Nginx 或 Vite Proxy]
    end

    subgraph Backend[Spring Boot 3 后端]
        API[REST / SSE Controller]
        Security[JWT、RBAC、限流、会话校验]
        Domain[设备、工单、知识、SOP、运维服务]
        RAG[RAG Orchestrator / Agent]
        Indexer[文档解析与索引任务]
    end

    subgraph Data[数据层]
        MySQL[(MySQL 8)]
        Redis[(Redis)]
        Milvus[(Milvus / Zilliz)]
        Storage[(受保护的文件存储)]
    end

    subgraph AI[模型与识别服务]
        Qwen[DashScope / Qwen]
        Mimo[OpenAI-compatible Mimo]
        OCR[OCR Provider]
        Local[本地规则 / 可选 ONNX]
    end

    Browser --> Nginx --> API
    API --> Security --> Domain
    Domain --> MySQL
    Security --> Redis
    Domain --> RAG
    RAG --> Milvus
    RAG --> Qwen
    RAG --> Mimo
    Indexer --> Storage
    Indexer --> MySQL
    Indexer --> Milvus
    Indexer --> OCR
    Domain --> Local
```

### 知识入库与检索链路

1. 管理员创建知识条目或上传 PDF、Word、TXT、图片等资料。
2. 审核通过后创建向量索引任务。
3. 后端解析正文、页码、段落和图片资产，并写入知识分块表。
4. 文本分块和图片描述分别写入 Milvus 集合。
5. 查询时融合文本向量、图片描述向量、关键词和精确匹配结果。
6. 候选证据经过关联、去重和重排后交给模型生成回答。
7. 当置信度不足且没有确定性证据时，系统返回空证据或保守提示，避免无依据回答。

## 技术栈

| 层级 | 技术 |
| --- | --- |
| 前端 | Vue 3.5、TypeScript 5.7、Vite 6、Vue Router、Pinia |
| UI 与可视化 | Element Plus、ECharts、Font Awesome |
| 后端 | Java 17、Spring Boot 3.3、MyBatis-Plus |
| 数据与迁移 | MySQL 8、Redis、Flyway 10 |
| 向量检索 | Milvus 2.x / Zilliz Cloud |
| AI 与文档 | DashScope/Qwen、OpenAI-compatible Mimo、PDFBox、Apache POI、OCR Provider |
| 接口 | REST、SSE、Knife4j / OpenAPI（默认关闭） |
| 测试 | JUnit 5、Spring Boot Test、H2、Playwright |
| 交付 | Docker Compose、Nginx、PowerShell、Bash、GitHub Actions |

## 目录结构

```text
ruanjianbei/
├── .github/workflows/ci.yml       GitHub Actions 持续集成
├── backend/
│   ├── src/main/java/             Controller、Service、Mapper、Entity、安全和 Agent
│   ├── src/main/resources/
│   │   ├── db/migration/          Flyway 增量迁移
│   │   ├── prompts/               模型 Prompt 模板
│   │   └── application.yml        后端默认配置与环境变量映射
│   ├── scripts/                   冒烟、质量回归、生产验证和部署脚本
│   ├── docker/                    后端镜像、Nginx 和数据库初始化文件
│   ├── doc/                       架构、接口、质量和运维文档
│   ├── docker-compose.yml         本地完整编排
│   └── docker-compose.prod.yml    生产安全覆盖配置
├── frontend/
│   ├── src/api/                   类型化接口层
│   ├── src/components/            公共组件和角色化新手教学
│   ├── src/router/                Vue 路由和前端角色守卫
│   ├── src/services/              业务服务与教学课程定义
│   ├── src/views/                 用户端和管理端页面
│   └── public/                    静态资源
├── e2e-browser-test/              Playwright 浏览器与响应式测试
├── document/                      项目概要、接口、数据库和验收文档
├── 交付材料/                       六类正式交付文档和完整性审查报告
├── 打包模板/                       二进制安装包的 Compose、Nginx 和运维脚本
├── release/                        V1.0.0 安装包、源码包与 SHA-256
├── tools/                         前端入口审计等仓库工具
├── start-all.ps1                  完整环境一键启动
├── start-minimal.ps1              最小 Docker 联调启动
├── verify-minimal.ps1             最小环境健康验证
└── stop.ps1                       停止项目并保留数据卷
```

## 快速开始

### 1. 环境要求

推荐使用 Windows 开发环境：

- Git
- PowerShell 5.1 或 PowerShell 7
- Docker Desktop，支持 Docker Compose V2
- Java 17（本地打包或 Docker 不可用时需要）
- Node.js 20 与 npm（本地前端或 Docker 不可用时需要）
- 可用的 DashScope API Key

首次拉取代码后进入当前交付分支：

```powershell
git clone https://github.com/mingjinling5-design/ruanjianbei.git
cd .\ruanjianbei
git switch frontend
```

### 2. 创建本地配置

真实凭据只写入被 Git 忽略的 `backend/.env.local`：

```powershell
Copy-Item .\backend\.env.example .\backend\.env.local
```

至少替换以下值：

```env
MYSQL_ROOT_PASSWORD=your-strong-root-password
MYSQL_PASSWORD=your-strong-application-password
AIFIX_JWT_SECRET=your-random-secret-at-least-32-characters
DASHSCOPE_API_KEY=sk-your-dashscope-key
```

不要提交 `backend/.env.local`。如果本地 JWT 仍为空或为默认弱值，`start-all.ps1` 会为本次运行生成临时随机密钥，但下次重启会使现有登录会话失效，因此稳定环境仍应配置持久强密钥。

### 3. 启动完整项目

```powershell
.\start-all.ps1
```

脚本会完成以下工作：

- 检查并按需启动 Docker Desktop。
- 打包后端 Jar。
- 启动 MySQL、Redis、后端和前端。
- 当 `MILVUS_URI` 为空时自动启用本地 Milvus、etcd 和 MinIO。
- Docker 镜像不可用时尝试复用本地数据容器，并以本地 Java/Vite 方式启动应用。
- 等待应用、Redis、文本 Milvus 和图片 Milvus 全部进入 `UP` 后才报告成功。

已有可用 Jar 且只需快速重启时可以执行：

```powershell
.\start-all.ps1 -SkipPackage
```

代码发生后端变化时不要使用 `-SkipPackage`，否则可能运行旧 Jar。

### 4. 访问地址

| 入口 | 默认地址 |
| --- | --- |
| 前端首页 | <http://localhost:5173> |
| 维修人员登录 | <http://localhost:5173/user/login> |
| 维修人员首页 | <http://localhost:5173/user/home> |
| 智能检修工作台 | <http://localhost:5173/user/workbench> |
| 管理员登录 | <http://localhost:5173/admin/login> |
| 管理总览 | <http://localhost:5173/admin/overview> |
| 质量回归 | <http://localhost:5173/admin/quality> |
| 后端存活检查 | <http://localhost:8080/api/health/live> |
| 完整依赖健康检查 | <http://localhost:8080/api/health> |

Knife4j 默认关闭。只在受信任的本地环境将 `AIFIX_API_DOCS_ENABLED=true` 后，才能访问 <http://localhost:8080/doc.html>；生产环境必须保持关闭。

### 5. 演示账号

只有明确设置 `AIFIX_DEMO_DATA_ENABLED=true` 时，系统才会幂等创建本地演示账号：

| 角色 | 用户名 | 初始密码 |
| --- | --- | --- |
| 管理员 | `admin` | `123456` |
| 维修人员 | `worker` | `123456` |

演示账号仅用于本地演示。生产环境必须保持演示数据关闭；如在共享环境启用，必须立即更换密码。

### 6. 验证与停止

```powershell
.\verify-minimal.ps1
.\stop.ps1
```

`stop.ps1` 默认要求输入 `YES`，自动化环境可使用 `./stop.ps1 -Force`。停止操作会保留 Docker 数据卷，不会删除 MySQL、Milvus 和上传文件数据。

## 本地开发

### 前端

先确保后端可访问，然后执行：

```powershell
cd .\frontend
npm ci
npm run dev
```

生产构建和入口审计：

```powershell
npm run build
npm run audit:entry
```

开发服务器默认通过 Vite 将 `/api` 转发到后端。可使用 `VITE_BACKEND_PROXY_TARGET` 修改代理地址，生产构建使用 `/api` 相对路径交给 Nginx 反向代理。

### 后端

先准备 MySQL、Redis、Milvus 和所需环境变量，然后执行：

```powershell
cd .\backend
.\mvnw.cmd spring-boot:run
```

打包：

```powershell
.\mvnw.cmd clean package
```

数据库结构由 Flyway 管理。修改实体字段时必须新增迁移，不要修改已经在共享环境执行过的历史迁移，也不要依赖删除数据库卷重建结构。

## 配置说明

本地启动优先读取 `backend/.env.local`，不存在时回退到 `backend/.env`。生产启动只接受环境变量，不应依赖仓库中的 `.env` 文件。

| 变量 | 默认/示例 | 说明 |
| --- | --- | --- |
| `MYSQL_ROOT_PASSWORD` | 无 | 本地 MySQL root 密码，必须设置 |
| `MYSQL_DATABASE` | `aifix` | 业务数据库名 |
| `MYSQL_USER` | `aifix` | 业务数据库用户 |
| `MYSQL_PASSWORD` | 无 | 业务数据库密码，必须设置 |
| `AIFIX_JWT_SECRET` | 无 | JWT 签名密钥，至少 32 个随机字符 |
| `DASHSCOPE_API_KEY` | 无 | Qwen、向量化或多模态能力使用的 Key |
| `AIFIX_DEMO_DATA_ENABLED` | `false` | 是否创建本地演示数据 |
| `AIFIX_DEV_AUTH_ENABLED` | `false` | 开发免登接口，生产禁止开启 |
| `AIFIX_API_DOCS_ENABLED` | `false` | Knife4j/OpenAPI 开关，生产禁止开启 |
| `AIFIX_CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | 允许的前端来源，生产应写明确域名 |
| `AIFIX_RATE_LIMIT_TRUST_PROXY` | `false` | 是否信任代理转发 IP，需配合可信代理使用 |
| `MILVUS_URI` | 空 | 为空时完整启动脚本使用本地 Milvus；生产填写外部 URI |
| `MILVUS_TOKEN` | 空 | 外部 Milvus/Zilliz 访问令牌 |
| `BACKEND_PORT` | `8080` | 后端发布端口 |
| `FRONTEND_PORT` | `5173` | 前端发布端口 |
| `MYSQL_PORT` | `3307` | 本地 MySQL 发布端口 |
| `REDIS_PORT` | `6379` | 本地 Redis 发布端口 |

AI 能力可按 chat、embedding、vision、OCR、image-description、image-edit 和 rerank 分别选择 Provider。当前聊天和向量检索主要支持 Qwen 或 OpenAI-compatible Mimo；生产配置前请阅读 [技术架构](backend/doc/technical_architecture.md) 和 [生产部署手册](backend/doc/production_deployment_runbook.md)，不要将不支持 no-op 的能力配置为 `none`。

## 测试与质量验证

### 自动化测试

```powershell
# 后端测试
cd .\backend
.\mvnw.cmd test

# 前端类型检查、生产构建和入口审计
cd ..\frontend
npm ci
npm run build
npm run audit:entry

# 浏览器 E2E 与响应式布局
cd ..\e2e-browser-test
npm ci
npx playwright install chromium
npm test
```

Playwright 默认连接已运行的 `http://localhost:5173`。测试其他地址时设置 `PLAYWRIGHT_BASE_URL`。

### 真实接口回归

项目启动且演示管理员账号可用后执行：

```powershell
cd .\backend

# 知识库/知识条目、设备/工单、维修班组、附件 CRUD
.\scripts\run-crud-smoke.ps1

# Chat 与 RAG 链路
.\scripts\smoke-chat-rag.ps1

# 检索质量、关键词覆盖和来源覆盖（本地 provider）
.\scripts\run-quality-regression.ps1 -BaseUrl "http://localhost:8080" -FailOnRegression

# 当前服务使用外部 embedding/rerank 时必须显式授权
.\scripts\run-quality-regression.ps1 -BaseUrl "http://localhost:8080" `
  -FailOnRegression -AllowExternalProviders

# 完整 MVP 后端链路
.\scripts\e2e-smoke-test.ps1 -RequireModelSuccess
```

2026-07-18 完整审查基线：

| 检查 | 结果 |
| --- | --- |
| 后端测试 | 183/183 通过 |
| 浏览器 E2E 与多端布局 | 46/46 通过 |
| 检索质量回归 | 27/27 通过 |
| 核心 CRUD 冒烟 | 全部通过 |
| Chat/RAG 冒烟 | 通过 |
| 完整 MVP 后端链路 | 10/10 通过 |
| 开发/生产 Compose 解析 | 通过 |
| PowerShell 语法与 Windows UTF-8 编码 | 通过 |
| 前端构建、TypeScript、入口审计 | 通过 |
| npm 生产依赖审计 | 0 个漏洞 |

这些数字是指定日期、当前分支和当前测试数据下的验证快照，后续修改仍应重新执行对应测试。GitHub Actions 会在 `main`、`frontend`、`codex/**` 分支推送和 Pull Request 时自动运行后端、前端、PowerShell 语法/编码及仓库清洁检查。

## 交付包与版本校验

| 交付物 | 用途 |
| --- | --- |
| [AIFix-V1.0.0-install.zip](release/AIFix-V1.0.0-install.zip) | 已构建后端 JAR、前端静态文件、Nginx、Compose 和启停/健康脚本 |
| [AIFix-V1.0.0-source.zip](release/AIFix-V1.0.0-source.zip) | 可重新构建的前后端源码、测试、迁移、脚本和文档 |
| [CHECKSUMS.sha256](release/CHECKSUMS.sha256) | 两个 ZIP 的 SHA-256 完整性校验 |
| [正式交付目录](交付材料/README.md) | 需求、设计、产品、测试、部署、源码和完整性审查入口 |

下载后先执行：

```powershell
Get-FileHash .\AIFix-V1.0.0-install.zip -Algorithm SHA256
Get-FileHash .\AIFix-V1.0.0-source.zip -Algorithm SHA256
```

结果必须与 `CHECKSUMS.sha256` 一致。安装包中的 `.env.example` 只包含占位值，启动脚本会拒绝未替换的 `CHANGE_ME`、短 JWT 密钥和缺失的模型 Key。

从源码重新生成全部交付产物：

```powershell
.\tools\build-release.ps1
```

该脚本默认重跑后端测试、前端构建和入口审计，再按排除规则组装两个 ZIP、检查敏感/生成条目并写入 SHA-256。只在本轮测试和构建已经完成且产物未变化时，才可使用 `-SkipTests -SkipBuild`。

## 生产部署

### 通用 Docker 安装包

需要快速部署 V1.0.0 时，解压 `release/AIFix-V1.0.0-install.zip`，复制 `.env.example` 为 `.env`，替换全部占位凭据后执行 `start.ps1`。完整步骤、备份、升级、回滚和卸载要求见 [软件安装及部署文档](交付材料/05_软件安装部署文档.md)。

### LoongArch / 银河麒麟

比赛目标环境为 LoongArch + 银河麒麟 V10/V11 + Java 17。生产版本不依赖 Docker：后端以 Spring Boot Jar 运行，前端静态文件由 Nginx 托管，MySQL、Redis 和 Milvus/Zilliz 使用目标环境提供的服务。

在开发机生成交付包：

```bash
cd backend
chmod +x scripts/package-loongarch.sh scripts/verify-loongarch-kylin.sh
./scripts/package-loongarch.sh
```

部署包包含：

- 后端 Jar。
- Vue 生产静态文件。
- Nginx 参考配置。
- `start-prod.sh` 启停脚本。
- LoongArch / 银河麒麟现场验收脚本。
- 可选本地轻量推理脚本。

目标机器验收：

```bash
chmod +x scripts/verify-loongarch-kylin.sh
./scripts/verify-loongarch-kylin.sh
```

开发机设置 `ALLOW_NON_LOONGARCH=1` 只能演练打包流程，不能替代目标架构验收记录。完整的环境变量、systemd、Nginx、备份、迁移和回滚步骤见 [生产部署与启动手册](backend/doc/production_deployment_runbook.md)。

如使用 Docker Compose 部署生产环境，必须同时加载安全覆盖文件：

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

## 安全设计

- JWT 签名密钥必须为强随机值；生产启动会拒绝默认或弱密钥。
- JWT 会话写入 Redis，注销、修改密码和管理员停用账号后，旧令牌可立即失效。
- 后端只认可 `ADMINISTRATOR` 和 `USER` 两种正式角色，历史 `REVIEWER` 令牌不能获得管理权限。
- DevAuth、演示数据和 API 文档默认关闭，生产环境开启会触发启动安全检查失败。
- CORS 使用明确来源白名单；反向代理信任默认关闭。
- 管理、上传、检索、聊天和普通请求按不同策略限流。
- 文档、知识图片、头像和附件通过鉴权接口访问，不依赖公开静态目录暴露。
- Agent 写操作必须进入人工确认队列，拒绝后不会执行工具。
- 日志会脱敏 Authorization、Token 和 API Key，不应记录完整凭据。
- 生产环境必须通过环境变量或受控密钥服务注入凭据，禁止提交 `.env.local`、Token、数据库密码和云端密钥。

## 已知边界

- 当前 Vite 构建成功，但 ECharts vendor chunk 约 1.13 MB，仍有按图表页面继续拆包的性能优化空间。
- Qwen、OCR 和 Zilliz/Milvus 的可用性、延迟和费用受第三方服务、网络、账号额度和区域策略影响。
- 27 条质量用例覆盖当前设备检修知识样本，不代表所有行业、设备型号和自然语言表达都已穷尽。
- 本次完成了功能回归和真实链路验证，未执行目标生产数据规模下的专项并发压测、长稳测试和灾难恢复演练。
- LoongArch / 银河麒麟脚本和部署材料已提供，但最终硬件兼容结论必须来自目标机器验收记录，不能由 x86 开发机演练替代。
- 完整 MVP 冒烟会创建可审计的测试知识文档和测试工单；共享环境运行前应确认测试数据管理策略。

## 常见问题

### 启动脚本提示缺少配置

确认 `backend/.env.local` 存在，并至少设置数据库密码、JWT 密钥和 `DASHSCOPE_API_KEY`。启动摘要只显示凭据状态，不会输出密钥原文。

### 前端能打开但接口失败

依次检查：

```text
http://localhost:8080/api/health/live
http://localhost:8080/api/health
http://localhost:5173/api/health
```

第一个失败说明后端未存活；第二个失败说明 MySQL、Redis 或向量服务未就绪；只有第三个失败通常表示前端代理或 Nginx 配置有误。

### 启动后仍是旧功能

不要使用 `-SkipPackage`，重新执行：

```powershell
.\stop.ps1 -Force
.\start-all.ps1
```

### 登录后很快失效

检查是否仍由启动脚本生成临时 JWT 密钥。将稳定的强随机值写入 `backend/.env.local`，重启后重新登录。

### 外部 Zilliz 连接错误

本地开发不使用外部向量库时，将 `MILVUS_URI` 和 `MILVUS_TOKEN` 留空，`start-all.ps1` 会启用本地 Milvus。生产环境则必须同时配置正确的 URI、Token、数据库名和集合名。

### 端口被占用

在 `backend/.env.local` 修改：

```env
BACKEND_PORT=8080
FRONTEND_PORT=5173
MYSQL_PORT=3307
REDIS_PORT=6379
```

### 如何查看启动失败原因

- 完整启动日志：`start-all.last.log`
- 最小启动日志：`start-minimal.last.log`
- 本地后端标准输出：`backend.local.out.log`
- 本地后端错误输出：`backend.local.err.log`
- 容器状态：`cd backend; docker compose ps`
- 后端日志：`docker logs aifix-backend --tail 200`

## 文档索引

| 文档 | 用途 |
| --- | --- |
| [产品原则](PRODUCT.md) | 用户、目标、设计原则和文案边界 |
| [正式交付目录](交付材料/README.md) | 六类软件交付文档和验收入口 |
| [完整性审查报告](交付材料/07_项目完整性审查报告.md) | 审查范围、证据、修复和残余风险 |
| [软件功能需求分析](交付材料/01_软件功能需求分析文档.md) | 角色、功能、非功能需求和验收编号 |
| [软件功能设计](交付材料/02_软件功能设计文档.md) | 架构、模块、状态机、数据和接口设计 |
| [软件产品说明书](交付材料/03_软件产品说明书.md) | 用户端与管理员端操作说明 |
| [软件功能测试报告](交付材料/04_软件功能测试报告.md) | 构建、自动化、浏览器和真实接口结果 |
| [软件安装部署](交付材料/05_软件安装部署文档.md) | 安装、配置、备份、升级和故障处理 |
| [软件源文件说明](交付材料/06_软件源文件说明.md) | 源码结构、构建方式和排除项 |
| [前端开发说明](frontend/README.md) | 前端目录、开发与构建 |
| [前端接口预留](frontend/API_INTERFACE.md) | 前端接口层说明 |
| [后端开发说明](backend/README.md) | 后端启动、配置与接口入口 |
| [后端文档索引](backend/doc/README.md) | 所有长期技术文档入口 |
| [技术架构](backend/doc/technical_architecture.md) | 模块、数据链路和运行约束 |
| [核心 API 契约](backend/doc/ai_core_api_contract.md) | 核心接口与联调顺序 |
| [多模态 RAG](backend/doc/multimodal_rag_api.md) | 图片资产与混合检索协议 |
| [Agent SSE](backend/doc/agent_run_sse_api.md) | Agent Run 事件协议 |
| [Agent 工具确认](backend/doc/agent_tool_confirmation_api.md) | 写操作人工确认协议 |
| [CRUD 能力矩阵](backend/doc/crud_capability.md) | 业务对象的增删改查策略 |
| [质量回归](backend/doc/quality_regression.md) | 指标、用例和回归脚本 |
| [数据库迁移](backend/doc/database_migration_runbook.md) | Flyway、备份和回滚流程 |
| [生产部署](backend/doc/production_deployment_runbook.md) | 麒麟部署、安全配置和运维 |

接口行为以当前 Controller、DTO 和启用后的 Knife4j 为准；Markdown 文档用于解释稳定的架构、流程和运维约束。
