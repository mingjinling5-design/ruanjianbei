# 核心业务需求 - SOP与人工修正闭环 (PRD_SOP_Feedback)

## 1. SOP标准化作业指引模块
- **业务场景**：前端传入设备型号和检修等级，后端返回标准化的作业流程步骤。
- **核心逻辑**：
  - 暂时不通过大模型实时生成，而是从数据库的 `SOP_Template` 表中读取固定模板。
  - 需要提供接口：`GET /api/sop/template` (根据设备和等级查询 SOP)。
  - 需要提供接口：`POST /api/sop/record` (用户提交已完成的检修记录，保存至 `SOP_Record` 表)。

## 2. AI 问答人工修正与闭环模块
- **业务场景**：用户对大模型回答不满意，点击“修正”按钮提交正确答案，审核员审核通过后，该修正作为新知识入库。
- **核心逻辑**：
  - 接口 1：`POST /api/ai/feedback` (用户提交对某条大模型回答的反馈/修正，存入 `AI_Feedback` 表，初始状态为 `0: pending`)。
  - 接口 2：`GET /api/audit/feedbacks` (审核员拉取待审核的反馈列表)。
  - 接口 3：`POST /api/audit/feedback/{id}` (审核员通过/驳回反馈。**关键流转**：若通过，需复用 `DocumentIndexingService` 的逻辑，将修正内容作为文本片段标记为可索引状态，实现自学习)。