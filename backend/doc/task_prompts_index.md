# 任务提示词索引

> **更新时间**：2026-05-24
> **用途**：为每个待办任务生成独立、可直接复制使用的专业提示词，供在新 Claude Code 对话窗口中使用。
> **基础文件**：每条提示词均引用以下三份权威文件建立项目上下文：
> - `AGENTS.md` — AI 动态备忘录与错题本
> - `mvp_status_and_next_plan.md` — 项目状态总览与优先级排序
> - `soul.md` — 项目定位与技术栈约束

---

## P0：答辩验收前必须完成（8 项）

| 编号 | 任务 | 目标角色 | 预估 | 文件位置 |
|------|------|----------|------|----------|
| P0-1 | 修复 MvpFacadeController 6 个桩端点，接入真实数据库 | 高级后端工程师 | 1 天 | [task_prompts_p0.md](task_prompts_p0.md) |
| P0-2 | 为 HybridRetrievalService/RagOrchestratorService 静默异常添加日志 | SRE 工程师 | 半天 | [task_prompts_p0.md](task_prompts_p0.md) |
| P0-3 | 前端关闭默认 Mock 模式 | 前端工程师 | 10 分钟 | [task_prompts_p0.md](task_prompts_p0.md) |
| P0-4 | 修复前端 API 路径不一致 | 全栈工程师 | 半天 | [task_prompts_p0.md](task_prompts_p0.md) |
| P0-5 | 补充 Flyway 迁移脚本（audit_records、sop_records、sop_templates） | 数据库工程师 | 半天 | [task_prompts_p0.md](task_prompts_p0.md) |
| P0-6 | 修复 DemoDataInitializer 安全风险 | 安全工程师 | 10 分钟 | [task_prompts_p0.md](task_prompts_p0.md) |
| P0-7 | 端到端全链路验收测试脚本 | 测试架构师 | 1 天 | [task_prompts_p0.md](task_prompts_p0.md) |
| P0-8 | 补充质量回归评测用例（25-30 条） | QA 工程师 | 半天 | [task_prompts_p0.md](task_prompts_p0.md) |

**建议执行顺序**：P0-1 ~ P0-6 可并行执行（互相无依赖）→ P0-7（依赖其他 P0 完成）→ P0-8

---

## P1：提升答辩展示效果（10 项）

| 编号 | 任务 | 目标角色 | 预估 | 文件位置 |
|------|------|----------|------|----------|
| P1-1 | 修复 MvpFacadeController 6 个 P1 桩端点 | 高级后端工程师 | 1 天 | [task_prompts_p1.md](task_prompts_p1.md) |
| P1-2 | 前端对接真实数据，移除硬编码 Mock | 前端工程师 | 1 天 | [task_prompts_p1.md](task_prompts_p1.md) |
| P1-3 | 补齐前端缺失端点（密码重置、管理员按钮、知识库操作） | 全栈工程师 | 1 天 | [task_prompts_p1.md](task_prompts_p1.md) |
| P1-4 | 聊天证据持久化到 metadata_json | 后端工程师 | 半天 | [task_prompts_p1.md](task_prompts_p1.md) |
| P1-5 | 聊天请求支持现场图片上传 | 多模态 AI 工程师 | 1 天 | [task_prompts_p1.md](task_prompts_p1.md) |
| P1-6 | Prompt 模板外置为可维护配置文件 | AI 应用工程师 | 半天 | [task_prompts_p1.md](task_prompts_p1.md) |
| P1-7 | Agent 动态规划升级 | AI Agent 架构师 | 1-2 天 | [task_prompts_p1.md](task_prompts_p1.md) |
| P1-8 | AgentController SSE 异常处理增强 | SRE 工程师 | 10 分钟 | [task_prompts_p1.md](task_prompts_p1.md) |
| P1-9 | 提取重复工具方法到公共工具类 | 重构工程师 | 半天 | [task_prompts_p1.md](task_prompts_p1.md) |
| P1-10 | 补充核心模块单元测试 | 测试工程师 | 1 天 | [task_prompts_p1.md](task_prompts_p1.md) |

**前置条件**：P0 全部完成后才开始 P1

---

## P2：答辩后持续建设（11 项）

| 编号 | 任务 | 目标角色 | 预估 | 文件位置 |
|------|------|----------|------|----------|
| P2-1 | HealthController 增加 MySQL 连接检查 | SRE 工程师 | 半天 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-2 | 前端管理员 CRUD 按钮接入后端 API | 前端工程师 | 1 天 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-3 | 知识库查看/编辑/删除按钮接入后端 API | 前端工程师 | 半天 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-4 | ChatResult 类型与后端 SSE 事件对齐 | 前端工程师 | 半天 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-5 | 移除 /api/chat 死代码端点 | 后端工程师 | 10 分钟 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-6 | Agent 工具扩展（维修记录、备件、历史工单） | AI Agent 架构师 | 2-3 天 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-7 | 离线评测流水线与 CI 自动回归 | DevOps 工程师 | 1 天 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-8 | 生产加固（密钥管理、日志、监控、健康检查） | SRE 工程师 | 1 天 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-9 | LoongArch 架构兼容性验证 | 系统工程师 | 1 天 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-10 | 移除 V1/V5 重复 users 建表语句 | 数据库工程师 | 10 分钟 | [task_prompts_p2.md](task_prompts_p2.md) |
| P2-11 | JSON 字段结构化（WorkOrder 12 个 JSON String 字段） | 后端工程师 | 半天 | [task_prompts_p2.md](task_prompts_p2.md) |

**前置条件**：P0 和 P1 全部完成后才开始 P2

---

## 使用方法

1. 打开对应优先级的文件（`task_prompts_p0.md` / `task_prompts_p1.md` / `task_prompts_p2.md`）
2. 找到目标任务，复制 ` ``` ` 代码块中的全部内容
3. 粘贴到新的 Claude Code 对话窗口中
4. AI 会自动阅读项目基础文件并按提示词执行任务
