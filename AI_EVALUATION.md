# AI Evaluation

本文件是 my-agent 的统一评测契约，覆盖答案质量、RAG 检索和 Agent 路由三类离线评测，
并定义正常使用时自动累计的线上质量指标。机器可读的离线评测数据位于
`src/test/resources/evaluation/`，分别执行对应评测后生成
`target/evaluation/agent-evaluation-report.json` 或
`target/evaluation/answer-quality-report.json`。

## 执行方式

```powershell
.\mvnw.cmd -Dtest=AgentEvaluationTest test
```

答案质量评测：

```powershell
.\mvnw.cmd -Dtest=AnswerQualityEvaluationTest test
```

完整测试：

```powershell
.\mvnw.cmd test
```

## 离线基线用例

| 类型 | 用户问题 | 期望结果 |
|---|---|---|
| 正常召回 | HashMap 的底层结构是什么？ | 召回 HashMap |
| 正常召回 | 线程池的核心参数有哪些？ | 召回线程池 |
| 防误召回 | HashMap 的底层结构是什么？ | 不召回 MySQL |
| 知识库边界 | 操作系统中死锁是什么？ | 不召回 |
| 知识库边界 | Python 的 GIL 是什么？ | 不召回 |
| 知识库边界 | Linux 进程和线程区别？ | 不召回 |

评测集当前包含 44 条用例：24 条 RAG 正例、8 条知识库边界负例和 12 条 Agent 路由用例。

## 离线指标

- `ragPositiveHitRate`：RAG 正例中至少命中一个期望知识 ID 的比例。
- `ragPositiveRecallAt3`：期望知识 ID 在 Top 3 召回结果中的覆盖比例。
- `ragPositivePrecisionAt3`：Top 3 结果中属于该用例主知识 ID 的比例。
- `ragBoundaryFalseRecallRate`：明确不属于知识库的问题被召回任意结果的比例。
- `ragForbiddenHitRate`：召回结果命中禁止知识 ID 的用例比例。
- `routeAccuracy`：Agent 选择正确工具或正确选择不调用工具的比例。

答案质量评测数据位于 `src/test/resources/evaluation/answer-evaluation-cases.json`，每条用例由人工维护期望引用和关键事实点。评测输出以下独立指标：

- `casePassRate`：同时满足答案结构、事实点和引用一致性的用例比例；
- `factCoverage`：回答覆盖人工标注关键事实点的比例；
- `citationConsistencyRate`：引用满足期望引用且没有命中禁止引用的用例比例；
- `formatPassRate`：回答包含“核心结论、原理解释、面试回答版本、常见追问”四段结构的比例。

这些指标是离线契约信号，不等同于大规模人工事实准确率。只有扩大人工标注集，并进行专家复核后，才可以在简历中写答案准确率。

## 线上指标

正常使用时，每次 Agent 运行结束或用户提交反馈，系统会自动刷新
`target/evaluation/AI_EVALUATION_RUNTIME.md`。该文件是本评测契约的线上数据附录，
保存当前数据库中累计运行记录的最新快照。

- `successRate`：Agent 运行成功率；
- `groundedInterviewRate`：Java 面试回答中带有本地题库引用的比例，即“题库有依据率”，不是事实准确率；
- `toolSuccessRate`：`agent_run_steps` 中实际工具步骤的成功比例；
- `aiGeneratedRate`：由大模型兜底生成的比例；
- `averageDurationMs`：平均响应耗时；
- `feedbackHelpfulRate`：用户主动评价为“有帮助”的回答比例，只有被评价的回答进入分母；它是线上质量信号，不等于事实准确率。

线上指标接口：

```http
GET /api/agent/metrics
```

用户反馈接口：

```http
POST /api/agent/runs/{runId}/feedback
Content-Type: application/json

{
  "helpful": true
}
```

没有人工标签时，系统不能严谨地声称回答“准确”。简历中必须同时写明指标名称、样本量、数据来源和评测口径。

## 最近一次离线基线

评测集 v2，题库版本为 10 个文件、107 道题。v2 在 v1 的基础上增加了各主题的同义问法、跨领域边界负例以及 Agent 路由混淆用例：

```text
测试命令：.\\mvnw.cmd -Dtest=AgentEvaluationTest test
样本量：44 条（24 条 RAG 正例、8 条边界负例、12 条路由用例）
ragPositiveHitRate=1.000
ragPositiveRecallAt3=1.000
ragPositivePrecisionAt3=0.357
ragBoundaryFalseRecallRate=0.000
ragForbiddenHitRate=0.000
routeAccuracy=1.000
```

本次基线生成于 2026-08-23，报告文件为 `target/evaluation/agent-evaluation-report.json`。
其中“分布式环境下如何实现一把锁？”被标注为 `distributed-system-6` 和 `redis-5`
两个可接受知识 ID，因为问题没有指定实现技术；明确询问 Redis 时仍使用单独的 Redis 评测用例。

当前质量门禁：RAG 正例命中率不低于 80%，边界误召回率不高于 20%，Agent 工具选择准确率不低于 95%；答案用例通过率不低于 80%，事实点覆盖率不低于 90%，引用一致性不低于 90%，格式通过率不低于 90%。

## 评测维护规则

- 新增题库文件时，至少增加 2 个正例、1 个边界负例和 1 个同义问法；
- 发现误召回时，先增加回归用例，再修改检索逻辑；
- 题库、评测集和指标报告必须一起提交；
- 答案评测用例必须包含人工维护的事实点和期望引用，不能把模型自己的输出当作标准答案；
- 线上反馈指标必须注明评价样本数，例如“在 30 条用户评价中，24 条为有帮助，有帮助率 80%”。
