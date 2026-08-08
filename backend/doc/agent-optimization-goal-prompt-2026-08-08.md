# Agent 系统优化 Goal 提示词（2026-08-08）

> 用途：在新对话中粘贴执行。配套审计结论见当时会话（Agent 画像与优化点）。
> 执行关系：**对话 3（本提示词）可与对话 1（文档处理优化 A）并行**，与对话 2（图片向量检索 B）文件不重叠也可并行；
> 唯一注意：大家都推 `frontend` 分支，push 前先 `git fetch && git pull --rebase origin frontend`。

## 提示词（直接粘贴到新对话）

```text
【任务】在仓库 D:\Java\Javaproject\ruanjianbei（backend/ Spring Boot 3 + Java 17 + MyBatis-Plus）中，按顺序完成下列 4 项 Agent 系统优化。只做这 4 项，不扩展范围；每完成一项：本地编译+相关测试通过后向我汇报，我确认后再继续下一项。

【项目上下文】
- 分支 frontend（云端 origin/frontend 已同步；改动 commit 到 frontend 并 push origin frontend，push 前先 pull --rebase）。
- 本地开发：Windows JDK24（JAVA_HOME=E:\Chromedownload\jdk-24.0.1）+ backend\mvnw.cmd compile/package；可用 docker compose --env-file .env.local --profile vector up -d 起本机 MySQL/Redis/Milvus；模型（embedding bge-m3 18081、rerank 18080、OCR 18082）在龙芯 ***REMOVED***，本地联调需 SSH 隧道：ssh -N -L 28080:127.0.0.1:18080 -L 18081:127.0.0.1:18081 -p ***REMOVED*** root@***REMOVED***（chat/vision 走 qwen 云端，无需隧道）。
- 生产：龙芯 /opt/aifix/current（systemd aifix.service）；部署流程：git archive frontend → 上传龙芯 /tmp → 解压 /home/vmuser/ruanjianbei-v2 → JAVA_HOME=/usr/lib/jvm/java-17-openjdk-17.0.18.8-8.p01.ky11.loongarch64 mvn -DskipTests package → 建 /opt/aifix/releases/<ts>-<name>（backend jar + frontend dist 从 /home/vmuser/ruanjianbei-latest/ruanjianbei/frontend/dist 拷贝）→ chown aifix:aifix → ln -sfn 新目录 /opt/aifix/current → 改环境变量先备份 /opt/aifix/shared/aifix.env → systemctl restart aifix → 验证 /api/health UP。禁止清空/覆盖龙芯本地 Milvus 数据。
- 关键类：service/AgentOrchestratorService（编排：createRun/startRunAsync/streamNewRun/streamExistingRun/initializeRun(同步 LLM 规划)/executeRun/executeStep/dynamicPlan/fixedPlan/streamPersistedRun(1s 轮询 60s 上限)/buildFinalOutput；默认 Executor 为 ForkJoinPool.commonPool；SSE 事件 run/step_started/step_finished/confirmation_required/done/error，SseEmitter 60s）、service/AgentToolConfirmationService（createPendingConfirmation/confirm/reject；confirm 同步执行写工具并更新 step/run；无原子更新锁）、agent/tool/AgentToolRegistry + 4 工具（knowledge_search/device_lookup/sop_lookup 只读，work_order_submit 写且 requiresConfirmation）、controller/AgentController、entity/AgentRun/AgentRunStep/AgentToolConfirmation。

【第 1 项：独立线程池】
- 新建专用 Executor（如 ThreadPoolTaskExecutor 或 java Executors.newFixedThreadPool(4-8)，命名线程 agent-run-*，有界队列 + CallerRuns/Abort 拒绝策略），注入 AgentOrchestratorService 与 QwenModelService 的流式执行，替换 ForkJoinPool.commonPool()。禁止把阻塞 LLM 调用放到公共池。
- 验收：编译+测试通过；并发发起 10 个 Agent run 不阻塞其他并行流/接口。

【第 2 项：确认原子化 + 确认后续跑收尾】
- confirm/reject 用原子更新（UPDATE agent_tool_confirmations SET status=? WHERE confirmation_id=? AND status='WAITING_CONFIRMATION'，按受影响行数判赢），防并发重复提交工单。
- 确认执行成功后，触发“收尾”：补全 run 的 outputJson/summary（如 WAITING_CONFIRMATION 前已执行步骤 + 本步结果 → 重新 buildFinalOutput 语义），run 状态转 SUCCEEDED/PARTIAL_SUCCESS；明确约束写工具必须是计划最后一步或确认后继续执行剩余计划（二选一，选更简单的：确认后若还有后续步骤则继续执行）。
- 验收：并发 confirm 只执行一次写操作；确认后 run 有完整 output 且状态正确。

【第 3 项：SSE 与订阅优化】
- SseEmitter 超时从 60s 提高到可配置（默认 300s），并加心跳（每 15s 发 comment/event 保持连接）；streamPersistedRun 轮询间隔可配置（默认 1000ms），对已终态 run 直接一次性回放后返回。
- 若改动量大可先只做“超时可配 + 心跳 + 终态快速回放”，不做推送改造。
- 验收：长任务（>60s）不自动断开；重订阅性能无明显 DB 压力。

【第 4 项：动态规划健壮性 + 步骤上下文显式化 + 监控】
- dynamicPlan 解析：优先结构化输出/二次重试，JSON 提取更鲁棒（找第一个合法 JSON 数组，失败重试一次再降级 fixedPlan）。
- 步骤间上下文：不再用 findStringDeep 深挖 deviceModel，改为显式字段传递（如 StepExecution 记录 discoveredDeviceModel，executeStep 直接读取）。
- 监控：AgentRun 增加耗时/成功统计日志（每 run：plan 耗时、每步耗时、总耗时、状态）；可选确认记录 TTL（如 24h 未确认自动 CANCELLED）与每用户进行中 run 数限制（默认 3）。
- 验收：畸形 LLM 输出不崩、可降级；日志可看出每步耗时；并发限制生效。

【通用要求】
- 每项：mvnw -DskipTests compile 通过 + 相关测试通过 → commit（refactor/fix/feat(backend) 规范）→ push origin frontend → 汇报改动文件与验证结果。
- 不修改 .env.local 密钥、不动龙芯生产数据；如需龙芯验证按部署流程并先备份 aifix.env。
```