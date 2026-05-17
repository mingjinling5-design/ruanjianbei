# AI Agent 动态备忘录与错题本 (AGENTS.md)

> **AI 须知**：这是你在这个项目中的动态记忆库。每次你犯了错被人类开发者纠正，或者人类开发者确立了新的微观契约（如某个特殊的字段命名规则），你**必须自动**更新这个文档。在编写新代码前，请务必先查阅此文档。

## 🔴 核心避坑指南 (Lessons Learned)
- [2026-xx-xx] 暂无。等待记录第一条被纠正的错误。
*(示例：时间处理必须统一使用 java.time.LocalDateTime，绝对禁止使用 java.util.Date。)*
*(示例：工单实体类中，AI生成步骤的字段名已统一命名为 `ai_steps_json`，不可擅自改成其他名字。)*

## 🟡 当前上下文与微观契约 (Current Context)
- **前后端联调状态**：目前处于 API 文档定义阶段，等待输出接口文档。
- **特殊业务设定**：系统采用“现场自主建单”模式，不存在上级派单状态流转。

## 🟢 待办与进度记忆 (Task State)
- [ ] 任务 1：输出 Markdown 格式的后端 4 大核心 API 接口文档。
- [ ] 任务 2：根据 API 文档，使用 MyBatis-Plus 生成 `work_order` 表的 Entity 和 Mapper。
- [x] 任务 3：已接入 Knife4j 在线接口文档，并配置全局 `Authorization` JWT 调试请求头。
- [x] 任务 4：已将 `/api/devices` 与 `/api/knowledge` 列表接口切换为 MyBatis-Plus 真实数据库查询。
- [x] 任务 5：已将 `/api/audit/list` 列表接口切换为真实数据库查询，返回待审核知识文档队列。
