# 后端文档索引

更新时间：2026-06-06

文档按用途保留。在线 Knife4j 和当前 Controller 实现始终优先于 Markdown。

## 入门

| 文档 | 用途 |
| --- | --- |
| [../README.md](../README.md) | 后端目录、启动方式和必要配置 |
| [technical_architecture.md](technical_architecture.md) | 当前项目技术栈、模块边界、核心链路和运行约束 |
| [ai_core_api_contract.md](ai_core_api_contract.md) | 核心接口摘要和最小联调顺序 |
| [chat_rag_e2e_smoke.md](chat_rag_e2e_smoke.md) | Chat 与 RAG 手工联调 |

## 专题

| 文档 | 用途 |
| --- | --- |
| [multimodal_rag_api.md](multimodal_rag_api.md) | 多模态 RAG、图片资产和混合检索 |
| [sop_feedback_loop.md](sop_feedback_loop.md) | SOP 与 AI 反馈审核闭环 |
| [agent_run_sse_api.md](agent_run_sse_api.md) | Agent Run SSE 协议 |
| [agent_tool_confirmation_api.md](agent_tool_confirmation_api.md) | Agent 工具人工确认 |
| [quality_regression.md](quality_regression.md) | 质量回归指标和脚本 |

## 运维

| 文档 | 用途 |
| --- | --- |
| [database_migration_runbook.md](database_migration_runbook.md) | Flyway 迁移、备份和回滚 |
| [production_deployment_runbook.md](production_deployment_runbook.md) | 生产部署 |

## 维护规则

- 新增接口时同步更新 Knife4j 注解；只有核心调用路径变化时才更新接口摘要。
- 不新增阶段性状态快照、任务提示词集或重复 API 文档。
- 待办进入 Issue 或项目看板，不写入长期文档。
- 历史方案从 Git 记录查找，不在当前文档目录保留副本。
- 比赛或阶段性验证记录过期后应归档或删除，删除前必须由项目负责人确认。
