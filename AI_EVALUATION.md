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

评测集 v3-20260928 包含 49 条用例：29 条 RAG 正例、8 条知识库边界负例和 12 条 Agent 路由用例。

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

正常使用时，Agent 运行结束或用户提交反馈会标记指标待更新，后台每 60 秒尝试合并刷新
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

## 历史离线基线（2026-08-23，非当前版本）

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

当时质量门禁：RAG 正例命中率不低于 80%，边界误召回率不高于 20%，Agent 工具选择准确率不低于 95%；答案用例通过率不低于 80%，事实点覆盖率不低于 90%，引用一致性不低于 90%，格式通过率不低于 90%。

## 当前离线基线（2026-09-28）

- 题库：15 个 Markdown 文件、214 道题。
- 数据集：`v3-20260928`，49 条（29 正例、8 边界、12 路由）。
- 配置：`TestAiConfiguration.DeterministicEmbeddingModel` + `SimpleVectorStore`；JDK 21.0.6、源码目标 Java 17。
- 默认 Maven 170 项通过；49 条检索/路由 case 的 `passed` 均为 true。

| 指标 | 结果 |
| --- | ---: |
| 正例命中率 | 100% |
| Recall@3（按要求项计数） | 100% |
| 按已标注 ID / 实际返回数计算的 Precision@3 | 43.94% |
| 边界误召回率 | 0% |
| 禁止知识命中率 | 0% |
| Agent 路由准确率 | 100% |

机器报告保存在 `target/evaluation/agent-evaluation-report.json`，包含 embedding/向量实现、运行时与执行日期。`target/` 会被后续运行覆盖。

### v3 标注与门禁

- `expectedKnowledgeIds`：必须全部出现的 ID。
- `acceptableAlternativeIds`：至少命中一个即可；例如未指定技术的分布式锁实现可以接受不同方案。
- `expectedFirstId`：若设置，必须排在第一位。
- `forbiddenKnowledgeIds`：任何命中都违反契约。
- `critical`：关键样例必须逐条通过，不能被较高聚合指标掩盖。

聚合门禁保留正例命中率 ≥80%、边界误召回率 ≤20%、路由准确率 ≥95%，并新增**禁止命中率必须为 0、所有 critical 用例通过**。Spring 传播、MySQL 索引类型、消息队列用途和新增领域的首位排序进入关键门禁。

Recall 的分母是必须命中 ID 数 + 非空可替代组数量，每个可替代组最多计一个要求项；Precision 只将已标注相关 ID 计入分子，分母为实际返回结果数。因此 Precision 低不代表其余返回题都错误。新增样例及标注契约变化后，不应与旧版数字直接作同比能力结论。

### 验证层次

快速测试能证明规则和契约，不证明线上语义召回率、模型事实准确率或抗提示注入能力。答案质量测试使用离线格式化输出，也不是对真实模型的评分。

- `.github/workflows/ci.yml`：默认后端套件（已包含两项评测）+ 三项浏览器 smoke。
- `.github/workflows/integration.yml`：手动、隔离 MySQL/Redis/Qdrant，不调用真实模型。
- `test/integration/real-model-evaluation.cjs`：显式开启后对已运行应用执行真实链路评测，记录查询、引用、耗时和关键词事实缺口。

本轮真实依赖测试受 Docker/自动审批服务限制未执行；真实模型未调用；远程 CI 未触发。启动命令和证据边界见 [test/README.md](test/README.md)。

## 评测维护规则

- 新增题库文件时，至少增加 2 个正例、1 个边界负例和 1 个同义问法；
- 发现误召回时，先增加回归用例，再修改检索逻辑；
- 题库、评测集和指标报告必须一起提交；
- 答案评测用例必须包含人工维护的事实点和期望引用，不能把模型自己的输出当作标准答案；
- 线上反馈指标必须注明评价样本数，例如“在 30 条用户评价中，24 条为有帮助，有帮助率 80%”。
