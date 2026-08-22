# Agent 评测基线

本项目使用版本化评测集验证 Agent 路由和 RAG 检索质量。评测数据位于：

```text
src/test/resources/evaluation/agent-evaluation-cases.json
```

执行完整评测：

```powershell
.\mvnw.cmd -s .mvn\codex-local-settings.xml -o -Dtest=AgentEvaluationTest test
```

项目当前的 Maven settings 仅用于本机离线测试，不能提交到 Git。没有该文件时使用项目正常 Maven 配置即可：

```powershell
.\mvnw.cmd -Dtest=AgentEvaluationTest test
```

评测执行后生成：

```text
target/evaluation/agent-evaluation-report.json
```

## 指标定义

- `ragPositiveHitRate`：RAG 正例中至少命中一个期望知识 ID 的比例。
- `ragPositiveRecallAt3`：正例期望知识 ID 在 Top 3 召回结果中的覆盖比例。
- `ragPositivePrecisionAt3`：正例召回结果中属于期望知识 ID 的比例。
- `ragBoundaryFalseRecallRate`：明确不属于知识库的问题被召回任意结果的比例。
- `ragForbiddenHitRate`：召回结果命中标记为禁止召回知识 ID 的用例比例，用于监控跨主题污染。
- `routeAccuracy`：意图路由到正确工具或正确选择“不调用工具”的比例。

评测中的 RAG 检索采用两阶段 Hybrid Retrieval：先用向量检索取得候选，再把标题、标签、关键词命中的题目加入候选集合，最后按词法分数和向量分数排序并返回 Top 3。当前实现的向量候选池为 20，最终返回 3 条。

`ragPositivePrecisionAt3` 当前按“是否命中该用例标注的主知识 ID”计算，是严格指标；一个问题可能合理召回同主题的多道题，但这些题不会被计入主知识 ID 精确率。后续扩展评测集时，应为每个用例增加可接受的相关知识 ID 集合，避免把合理的相关召回误判为噪声。

当前质量门禁：

- RAG 正例命中率不低于 `80%`。
- RAG 知识库边界误召回率不高于 `20%`。
- Agent 工具选择准确率不低于 `95%`。

最近一次基线结果（2026-08-22，评测集 v1）：

```text
documents=107
files=10
ragPositiveHitRate=1.000
ragPositiveRecallAt3=1.000
ragPositivePrecisionAt3=0.333
ragBoundaryFalseRecallRate=0.000
ragForbiddenHitRate=0.000
routeAccuracy=1.000
```

测试 profile 使用可重复的多主题确定性 Embedding，目的是验证检索流程、边界策略和质量门禁，不等同于线上 DashScope Embedding 的效果。线上指标必须在固定的真实 Embedding 模型、固定题库版本和固定评测集上重新运行后再记录。

测试失败时，优先查看报告中的 `cases`，定位具体问题是：

1. 题库缺少该知识；
2. Markdown 的分类、标签或关键词不完整；
3. 向量召回正确但词法二次排序错误；
4. 知识库边界判断过宽；
5. AgentIntentClassifier 选择了错误工具。

## 简历可量化内容

不要直接填写没有实际运行记录的数字。完成评测后，可以基于报告写成：

> 构建基于 Spring AI、Qdrant 的 Java 面试知识库 RAG 评测 Harness，维护版本化正例、边界例和跨主题污染用例，持续统计 Recall@3、Precision@3、误召回率和 Agent 工具选择准确率，并通过质量门禁阻止检索回归。

如果报告中的指标达到目标，可以进一步补充实际数据，例如“在 N 条评测用例上达到 Recall@3=x%、工具选择准确率=y%”。`N` 和百分比必须以 `target/evaluation/agent-evaluation-report.json` 的实际结果为准。

## 评测集维护规则

- 新增题库文件时，至少增加 2 个正例和 1 个跨主题负例。
- 修改检索边界时，必须保留操作系统、Python、Linux 等非 Java 问题。
- 发现误召回后，先添加回归用例，再修改检索逻辑。
- 评测集和题库一起提交，避免只提交代码而丢失质量基线。
