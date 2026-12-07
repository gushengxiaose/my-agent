# my-agent

快速了解当前实现：[项目功能与实现总览](项目功能与实现总览.md) · [优化清单与验收记录](后续优化.md) · [测试命令](test/README.md)。

## 项目简介

`my-agent` 是一个面向 Java 面试学习场景的桌面智能助手。应用以桌宠形式常驻桌面，点击桌宠可以打开聊天窗口，进行普通对话和 Java 高频面试题问答。

## 当前功能

- JavaFX 桌宠窗口：透明、置顶、可拖动。
- 单击桌宠打开或隐藏聊天窗口。
- 右键桌宠可以打开对话、调整大小、恢复完整桌宠或退出应用。
- 桌宠拖到屏幕边缘后会吸附并缩成 `fig1.jpg` 小球，点击或拖动即可恢复。
- 左侧保存本地聊天历史，右侧为主对话区域。
- 普通对话由阿里云通义千问回答。
- Java 面试模式优先检索本地知识库，未命中时回退到千问。
- 回答展示本地题库引用来源。
- Spring Boot 同时保留 REST API 和 Swagger 调试入口。

## 技术栈

- Java 17
- Spring Boot 3.5.10
- Spring AI 1.1.2
- Spring AI Alibaba 1.1.2.2
- JavaFX 21
- Maven
- JUnit 5

## 运行要求

- JDK 21（项目源码按 Java 17 编译）
- MySQL 已启动，允许 Flyway 创建和迁移项目表（版本兼容需以实际环境验证）
- Redis 6+，并确保服务已启动
- Qdrant 已启动，并开放 gRPC `6334` 端口
- 已配置可用的 DashScope API Key
- `8010` 端口未被其他程序占用

首次运行前，在 MySQL 中创建数据库：

```sql
CREATE DATABASE my_agent DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

应用启动时由 Flyway 自动创建 `chat_conversations` 和 `chat_messages` 表。完整聊天记录保存在 MySQL，Redis 只缓存每个会话最近 20 条消息，作为千问连续对话的快速上下文；Redis 重启或不可用时，应用会从 MySQL 回源，不会丢失聊天记录。

真实运行配置位于 `src/main/resources/application-qwen.yaml`。该文件包含千问 API Key、MySQL 密码和高德 Key，已经加入 `.gitignore`，只保存在本机，不应提交到 Git。

首次配置时，可以复制示例文件：

```powershell
Copy-Item src/main/resources/application-qwen.example.yaml src/main/resources/application-qwen.yaml
```

然后编辑 `application-qwen.yaml`，将 `REPLACE_WITH_...` 替换成真实配置。基础 `application.yaml` 激活 `qwen` profile，并提供回环监听、有界超时和调度等默认值；模型与存储连接参数由私有配置提供。

如果希望把 JavaFX WebView 的缓存也放到指定位置，可以额外配置：

```powershell
$env:MY_AGENT_DATA_DIR = "E:\my-agent-data"
```

未配置时，WebView 数据默认位于项目运行目录的 `data/webview`，不会再使用用户目录下的 C 盘路径。`data/` 已加入 Git 忽略规则。

## RAG 知识库同步

题库文件位于 `src/main/resources/knowledge/`，每道题使用文件内的序号和文件名生成稳定的业务 ID，例如 `java-basic.md` 的第 1 题对应 `java-basic-1`。文件内的序号只需要在当前文件中保持唯一，不要求不同文件之间连续编号。

应用启动时会执行一次知识库同步：

1. 扫描所有 Markdown 题库文件并解析题目、分类、标签和关键词。
2. 把每道题映射为 Spring AI `Document`，使用稳定业务 ID 生成 Qdrant 所需的 UUID，并把 `knowledgeId`、题目标题和来源文件写入 metadata。
3. 调用 DashScope Embedding 模型把文档转换为向量，每批最多 10 道题，写入 Qdrant `my-agent-knowledge` collection。
4. 扫描 collection 中已有点，删除 metadata 中 `knowledgeId` 已不在当前 Markdown 集合里的旧点，处理题目删除和旧文件迁移。
5. 用户提问时先做知识库边界判断，再执行向量相似度召回和关键词二次排序，最后把召回题目交给千问生成答案。

修改或删除题库文件后，建议执行一次干净构建再启动，避免 `target/classes` 中残留旧资源：

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

启动先发布词法知识快照，再在有期限的任务中初始化和同步向量；日志 `Knowledge index synchronized` 表示同步完成。`GET /api/rag/status` 分别提供本地知识和向量就绪状态。Qdrant 不可用时进入词法降级并定时重试；MySQL/Flyway 仍是必要启动依赖。

## 启动桌面版

在项目根目录执行：

```powershell
.\mvnw.cmd javafx:run
```

启动后，桌宠会出现在主屏幕右下角：

- 单击：打开或隐藏聊天窗口。
- 拖动：移动桌宠；拖到屏幕边缘会吸附为小球。
- 右键：打开对话、调整桌宠大小、恢复完整桌宠或退出应用。
- 聊天窗口按 `Esc`：隐藏聊天窗口，桌宠继续运行。

桌面版会在同一进程中启动 Spring Boot，无需单独启动后端。

## 仅启动后端

需要使用浏览器或 Swagger 调试接口时执行：

```powershell
.\mvnw.cmd spring-boot:run
```

访问地址：

- Web 聊天页面：`http://localhost:8010/`
- Swagger：`http://localhost:8010/swagger-ui/index.html`

如果 Redis 尚未作为 Windows 服务运行，请先启动本机的 `redis-server.exe`；MySQL 则需要确认 `MySQL57` 服务处于运行状态。

## 测试

```powershell
.\mvnw.cmd test
```

单独执行 Agent Harness 评测：

```powershell
.\mvnw.cmd -Dtest=AgentEvaluationTest test
```

单独执行答案质量评测：

```powershell
.\mvnw.cmd -Dtest=AnswerQualityEvaluationTest test
```

机器可读报告会写入 `target/evaluation/agent-evaluation-report.json`，指标定义和维护规则见 `AI_EVALUATION.md`。2026-09-28 的 15 个文件、214 道题、49 条检索/路由样例的离线基线为：

```text
positiveHitRate=1.000
positiveRecallAt3=1.000
positivePrecisionAt3=0.439
boundaryFalseRecallRate=0.000
forbiddenHitRate=0.000
routeAccuracy=1.000
```

正常使用时，Agent 运行完成或用户提交反馈会标记指标待更新，后台每 60 秒尝试合并刷新
`target/evaluation/AI_EVALUATION_RUNTIME.md`。该文件是 `AI_EVALUATION.md` 的运行数据附录，包含累计运行数、样本数、题库有依据率、工具成功率、AI 兜底率、平均耗时和用户反馈有帮助率；它位于 `target/`，不会污染源码评测用例，也不会提交到 Git。

题库未命中时由模型生成的知识会先保存为 `PENDING_REVIEW`，不会立即进入默认 RAG 检索。审核人员可以通过 Swagger 调用 `/api/knowledge/generated/pending` 查看候选知识，并调用对应的 `approve` 或 `reject` 接口；审核通过后先记录 `RETRY_PENDING`，后台提交后发布，成功标为 `INDEXED`，失败保留状态自动重试。`GET /api/knowledge/generated/{id}` 可以查看审核和发布进度。

## Agent Harness 运行追踪

持久化会话的每次聊天都会生成唯一的 `runId`。运行记录用于回答“这次请求经过了哪些步骤、每一步是否成功、耗时多久”，便于排查模型调用、工具调用和知识保存问题。

运行记录保存在 MySQL 的两张表中：

- `agent_runs`：记录一次完整 Agent 运行的输入、模式、状态、耗时和错误信息。
- `agent_run_steps`：记录本次运行中的每个工具、模型或知识库步骤，按 `sequence_no` 保持执行顺序。
- `chat_messages.run_id`：把助手消息和对应的 Agent 运行关联起来，历史回答也可以继续提交反馈。

Java 面试场景的一次典型运行可能包含以下步骤：

1. `interview_question`：检索本地 Java 题库。
2. `qwen_chat_fallback`：题库未命中时调用千问生成回答。
3. `save_ai_generated_knowledge`：保存 AI 生成的题目和答案，供后续知识库同步。

可以通过 Swagger 调试 Harness 接口：

- `GET /api/agent/tools`：查看当前注册的工具及其用途。
- `GET /api/agent/runs/{runId}`：查看一次聊天的完整运行详情。
- `GET /api/agent/metrics`：查看累计运行指标。
- `POST /api/agent/runs/{runId}/feedback`：记录用户对回答是否有帮助。

聊天接口返回的 `runId` 就是运行详情接口需要的参数。运行追踪写入失败不会阻断正常对话，但生产环境应通过日志和监控及时发现数据库写入问题。

### 线上质量指标

`/api/agent/metrics` 返回的指标用于工程观测和简历数据积累：

- `successRate`：Agent 运行成功率；
- `groundedInterviewRate`：Java 面试成功回答中带本地题库依据的比例，不等于事实准确率；
- `toolSuccessRate`：`agent_run_steps` 中实际工具步骤的成功比例；
- `aiGeneratedRate`：已记录质量信号的成功回答中由大模型兜底生成的比例；
- `averageDurationMs`：完成运行的平均耗时；
- `feedbackHelpfulRate`：用户主动评价为“有帮助”的比例，分母仅包含已评价回答；它不是事实准确率。

简历中应同时写指标口径和样本量，例如：
“基于 200 条离线评测用例，RAG Recall@3 为 92%；基于 80 条线上用户反馈，回答有帮助率为 85%。”
不能把 `groundedInterviewRate` 直接写成回答准确率。

## Agent 路由

请求进入 Agent 后，先由 `AgentIntentClassifier` 判断意图，再由 `AgentRouter` 选择工具名称，最后统一交给 `AgentToolRegistry` 执行。当前路由如下：

- Java 面试问题 -> `interview_question`
- 时间问题 -> `time_query`
- 天气问题 -> `weather_query`
- 普通闲聊 -> 不调用工具，直接交给千问

持久化会话会把工具调用、模型调用和 AI 知识保存分别记录为运行步骤。面试模式下，即使用户没有使用明显的 Java 关键词，也会以 Java 题库作为默认边界；题库未命中时再调用千问生成回答。

工具类同时使用两层接口：

- Spring AI `@Tool`：声明给大模型使用的标准工具名称、描述和参数 schema，挂载到千问 `ChatClient` 后，模型可以自主发起 Tool Calling。
- `AgentTool`：应用内部的确定性路由接口，负责在明确的会话模式下执行工具，并统一返回结果。

两层不是重复实现：`@Tool` 面向模型，`AgentTool` 面向应用编排。模型发起的 Spring AI 工具调用会经过 Harness 包装器，自动记录到当前 `runId` 的 `agent_run_steps`；因此手工路由和模型自主调用都能使用同一套追踪、失败记录和耗时统计。

## 项目结构

```text
controller        REST API 和请求 DTO
application       问答、RAG、意图识别等应用服务
domain            面试题等核心领域对象
infrastructure    知识库、AI、天气等外部实现
config            Spring 配置
desktop           JavaFX 桌面应用入口和窗口生命周期
resources/static  Web 聊天界面和桌宠资源
```

## 后续计划

- 使用 `jpackage` 生成 Windows 安装包。
- 增加系统托盘和开机自启动配置。
- 持续完善 MySQL 中的收藏、错题和复习记录表。
- 增加流式回答、停止生成和重新生成。
- 已实现模拟面试与 SM-2 复习计划；继续完成真实依赖、模型和物理多屏验收。
