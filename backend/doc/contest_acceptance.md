# 赛题级闭环验收

本套件把演示中必须可追溯的四条链路收敛为可重复运行的后端验收，而不是依赖页面上的模拟数据。

在 `backend/` 目录执行：

```powershell
.\mvnw.cmd -Pcontest-acceptance test
```

## 验收链路

| 链路 | 通过条件 | 自动化证据 |
| --- | --- | --- |
| 设备型号 + 故障图片检索 | 检索请求同时带设备型号与图片识别线索；结果保留文本、图片来源和匹配依据 | `RagOrchestratorServiceTest#deviceModelAndFaultImage_shouldReturnTraceableMultimodalEvidence` |
| SOP 安全许可前置 | 必填安全确认未完成时，完成记录被拒绝，危险步骤不能进入完成态 | `SopServiceTest#completedRecordRejectsMissingSafetyConfirmation` |
| 现场资料审核、入库、检索、质量回归 | 一线上传先待审；审核后才创建解析/索引任务；解析后可形成检索分块；质量回归的汇总必须由逐用例结果重新计算 | `KnowledgeDocumentServiceTest#contestChain_fieldMaterialMustBeReviewedBeforeItIsQueuedForIndexing`、`DocumentIndexingServiceTest`、`QualityRunServiceTest` |
| 模型或知识库不可用 | 无依据时不调用模型生成维修结论；模型异常且无证据时返回显式保守降级和人工复核要求 | `RagOrchestratorServiceTest#noEvidence_shouldReturnSafeDegradationWithoutInvokingModel`、`ChatControllerTest#chatReturnsExplicitNoEvidenceDegradationWhenModelAndKnowledgeAreUnavailable` |

## 联调演示

启动最小系统并准备演示资料后，可执行现有回归脚本生成可在“质量回归”页面查看的运行记录：

```powershell
.\scripts\seed-competition-knowledge.ps1 -BaseUrl "http://localhost:8080"
.\scripts\run-quality-regression.ps1 -BaseUrl "http://localhost:8080" -CasesFile ".\scripts\eval_cases.demo-rag.json" -FailOnRegression
```

演示时应展示检索结果中的来源、匹配依据和质量回归明细；任一链路失败都不得以“通过”状态展示。
