# my-agent 项目总结

> 本文保留早期建设过程。2026-09-28 的当前功能、可靠性优化与验收边界统一见 [项目功能与实现总览](项目功能与实现总览.md) 和 [后续优化](后续优化.md)。


> 本文总结 my-agent 从零开始到当前版本的建设过程、技术方案、关键实现和验证结果。
> 文档以当前代码为准，适合作为项目学习记录、后续开发依据和简历项目素材整理稿。

## 1. 项目目标

my-agent 是一个面向 Java 面试学习场景的桌面随宠 Agent。

最初的目标比较简单：

- 桌面上常驻一个宠物形象；
- 用户点击桌宠后可以进行对话；
- 可以回答 Java 高频面试题；
- 题库内容来自自己维护的 Markdown 文档；
- 后续逐步演进为具备 RAG、工具调用、运行追踪和质量评测能力的 AI Native / AI Harness 项目。

当前项目已经从“调用大模型聊天的 Demo”演进为一个包含以下能力的可运行基础版本：

1. Spring Boot 后端和 JavaFX 桌宠客户端；
2. 阿里云通义千问模型接入；
3. 基于 Markdown + Qdrant 的 Java 面试题 RAG 知识库；
4. MySQL 持久化完整聊天记录，Redis 缓存近期上下文；
5. Spring AI `@Tool` 工具调用和应用层确定性路由；
6. Agent 运行链路、工具步骤、质量信号和用户反馈记录；
7. Swagger 接口调试和 Web 聊天页面；
8. 离线 RAG / Agent 评测集、质量门禁和 JSON 报告。

## 2. 从零开始的建设过程

### 2.1 建立 Spring Boot 工程

首先创建了一个独立的 Spring Boot 项目，确定项目名称为 `my-agent`，使用 Maven 管理依赖。

项目基础技术版本如下：

| 技术 | 当前版本或用途 |
| --- | --- |
| Java | 源码按 Java 17 编译，运行测试环境为 JDK 21 |
| Spring Boot | 3.5.10 |
| Spring AI | 1.1.2 |
| Spring AI Alibaba | 1.1.2.2 |
| JavaFX | 21.0.7 |
| Maven | 项目构建和测试 |
| JUnit 5 | 单元测试和集成测试 |

这里经历过一次 Spring Boot 4、Spring AI 和 Spring AI Alibaba 版本兼容问题排查，最后统一回到当前兼容组合。版本统一的意义是避免依赖树中出现不同 Spring Framework 主版本，减少启动阶段的类缺失和 Bean 创建错误。

### 2.2 先做可测试的后端接口

项目没有一开始就直接制作桌面界面，而是先建立后端接口和测试：

- `QuestionController`：查询题库和题目详情；
- `ChatController`：执行一次 Java 面试题问答；
- `RagController`：查看 RAG 召回结果；
- `AgentController`：执行基础 Agent 对话；
- `ConversationController`：创建会话、发送消息、查询历史和删除会话。

每个 Controller 都配套了测试，重点验证：

- HTTP 状态码；
- 请求参数校验；
- JSON 返回结构；
- Service 是否被正确调用；
- 异常场景是否按预期处理。

这样做的工程原因是先稳定业务边界，再更换模型、数据库和前端实现。前端出现问题时，可以通过 Swagger 或 MockMvc 单独判断问题属于接口、应用服务还是页面层。

### 2.3 接入 Swagger 和通义千问

项目使用 Springdoc OpenAPI 提供可视化接口调试入口：

```text
http://localhost:8010/swagger-ui/index.html
```

大模型使用阿里云 DashScope 的通义千问，接入过程包括：

1. 在 Maven 中引入 Spring AI Alibaba DashScope Starter；
2. 配置 ChatModel 和 EmbeddingModel；
3. 编写 `QwenChatService` 封装普通对话；
4. 编写回答生成器，统一处理题库上下文和模型提示词；
5. 用测试 profile 替换真实模型，避免单元测试依赖外部 API。

配置采用 profile 隔离：

- `application.yaml`：只负责激活运行 profile；
- `application-qwen.yaml`：本地真实配置，包含 API Key、数据库密码和第三方 Key；
- `application-qwen.example.yaml`：不包含真实密钥的安全示例。

真实配置文件已经加入 `.gitignore`。这是工程上必须做的边界：密钥不能进入 Git，也不能进入测试日志、评测报告或 README。

### 2.4 解决模型回答与业务场景不匹配的问题

早期直接把“给出一道 Java 基础面试题”交给大模型时，模型倾向于生成代码分析题。但项目的实际场景是面试知识点问答，例如：

```text
Java 中 HashMap 的底层结构是什么？
Spring 为什么需要三级缓存？
volatile 能解决什么并发问题？
```

因此后续将流程改为：

1. 先识别用户是否处于 Java 面试场景；
2. 如果是，先检索本地知识库；
3. 有知识库依据时，基于题目和答案生成回答；
4. 没有命中时才回退到通义千问；
5. 回答中返回引用信息，让用户知道答案是否有本地题库依据。

这一步将“模型自由生成”改成“检索增强生成”，降低了模型偏离项目场景的概率，也为后续评测提供了可观测的依据。

## 3. RAG 知识库建设

### 3.1 Markdown 作为知识源

当前题库位于：

```text
src/main/resources/knowledge/
```

目前共有 10 个 Markdown 文件、107 道题：

| 文件 | 题目数量 | 主题 |
| --- | ---: | --- |
| `java-basic.md` | 11 | Java 基础 |
| `java-collection.md` | 9 | Java 集合 |
| `java-concurrency.md` | 17 | Java 并发 |
| `jvm.md` | 17 | JVM |
| `spring.md` | 14 | Spring |
| `spring-boot.md` | 6 | Spring Boot |
| `mysql.md` | 10 | MySQL |
| `redis.md` | 8 | Redis |
| `distributed-system.md` | 10 | 分布式系统 |
| `design-pattern.md` | 5 | 设计模式 |
| **合计** | **107** | **10 个主题** |

每道题使用统一结构：

```markdown
## 1. 题目标题

分类：Java 基础
难度：中等
标签：Java, 面向对象
关键词：封装, 继承, 多态

### 简短回答

适合面试时先给出结论。

### 详细回答

用于补充原理、流程、优缺点和面试延伸点。
```

`MarkdownQuestionParser` 负责解析题目标题、分类、难度、标签、关键词、简短回答和详细回答，并将其转换为领域对象 `InterviewQuestion`。

### 3.2 稳定知识库 ID

最初如果使用跨文件连续编号，新增题目会导致大量编号调整，引用关系也容易失效。后来将 ID 设计为：

```text
文件名-文件内序号
```

例如：

```text
java-basic.md 第 1 题  -> java-basic-1
java-collection.md 第 2 题 -> java-collection-2
```

这个设计的优点：

- 不要求所有文件使用全局连续编号；
- 新增文件不会影响已有题目的 ID；
- 题库引用可以直接定位到来源文件和题号；
- 便于评测数据、Qdrant metadata 和回答引用保持一致。

应用启动时会校验 ID 是否重复，重复则直接启动失败，避免脏数据进入向量库。

### 3.3 写入 Qdrant 的流程

`RagKnowledgeService` 在应用启动时执行知识库同步：

```text
Markdown 文件
    -> MarkdownQuestionParser
    -> InterviewQuestion
    -> Document Mapper
    -> Embedding Model
    -> Qdrant VectorStore
```

具体流程如下：

1. 扫描 `knowledge/*.md`；
2. 解析全部题目并检查知识库 ID；
3. 将题目转换为 Spring AI `Document`；
4. 把 `knowledgeId`、标题、分类、标签、关键词、来源文件写入 metadata；
5. 使用 DashScope Embedding 模型生成向量；
6. 每批最多写入 10 道题，降低单次请求压力；
7. 写入 Qdrant collection `my-agent-knowledge`；
8. 扫描 Qdrant 中的旧点；
9. 删除当前 Markdown 已不存在的旧点，处理题目删除和文件迁移。

Qdrant 的 UUID 使用稳定业务 ID 计算生成，但业务检索和回答使用 metadata 中的 `knowledgeId`，因此业务层不依赖随机向量 ID。

### 3.4 检索与重排

用户查询时，RAG 检索不是只依赖向量相似度，而是分成几层：

1. **领域边界判断**：识别问题是否属于 Java、JVM、Spring、MySQL、Redis 等支持领域；
2. **跨领域拦截**：操作系统、Python、Linux、Go、C++、JavaScript 等问题不进入 Java 题库检索；
3. **向量召回**：从 Qdrant 召回较大的候选集，当前候选上限为 20；
4. **词法补充**：对标题、标签、关键词和分类进行精确匹配；
5. **词法重排**：标题匹配权重最高，标签/关键词次之，分类和正文匹配权重较低；
6. **返回 Top 3**：将重排后的结果交给上层回答生成器。

这个方案解决了早期“死锁”一词导致操作系统死锁问题误召回 Java 死锁题的问题，也解决了 `JavaScript` 因为包含 `Java` 前缀而被误判为 Java 领域的问题。

当前还对部分自然语言进行了规范化，例如“分布式环境下如何实现一把锁”会补充“分布式锁”检索词。

### 3.5 AI 生成内容回写知识库

当 Java 面试问题没有命中本地题库时，系统会：

1. 调用通义千问生成回答；
2. 根据问题关键词进行主题分类；
3. 使用问题的 SHA-256 稳定摘要生成 ID，例如 `ai-generated-...`；
4. 保存到 MySQL 的 `ai_generated_knowledge` 表；
5. 标记 `aiGenerated=true`、标签为 `AI生成`；
6. 标记为 `PENDING_REVIEW`，暂不写入默认 Qdrant 索引。

审核接口确认后，知识状态变为 `APPROVED` 才会写入 Qdrant；拒绝则进入 `REJECTED`，不会进入默认检索。这样形成了“生成候选 -> 人工审核 -> 发布索引”的知识增长闭环，避免模型错误自动污染题库。

## 4. Agent 路由与工具体系

### 4.1 意图识别和路由

当前使用 `AgentIntentClassifier` 和 `AgentRouter` 完成第一层确定性路由：

| 用户意图 | 工具名 |
| --- | --- |
| Java 面试题 | `interview_question` |
| 时间查询 | `time_query` |
| 天气查询 | `weather_query` |
| 普通闲聊 | 不调用工具，交给千问 |

在 `interview` 模式下，即使用户没有明显的 Java 关键词，也默认以 Java 题库为边界；题库没有依据时再使用模型兜底。

### 4.2 Spring AI `@Tool`

工具类使用 Spring AI 提供的 `@Tool` 和 `@ToolParam`：

- `InterviewQuestionTool`：查询 Java 面试题；
- `TimeQueryTool`：查询当前时间；
- `WeatherQueryTool`：查询指定城市天气。

`@Tool` 主要面向大模型，作用是生成工具名称、描述和参数 schema，让模型能够理解什么时候调用工具、调用时传什么参数。

### 4.3 应用层 `AgentTool`

项目同时保留内部的 `AgentTool` 接口和 `AgentToolRegistry`：

- `@Tool` 面向模型自主调用；
- `AgentTool` 面向应用层确定性路由；
- `AgentToolRegistry` 统一查找和执行工具；
- 工具执行失败会转换为统一的 `AgentToolResult`。

两层接口不是重复设计，而是两个边界：模型需要工具 schema，应用需要可控、可测试、可观测的确定性执行入口。

`HarnessToolCallbackProvider` 对 Spring AI 的工具回调进行包装，使模型自主调用工具时也能进入统一的运行追踪链路。这里使用 `defaultToolCallbacks(toolCallbackProvider)`，避免因 Spring AI 版本差异导致 `@Tool` 方法无法被识别。

## 5. 会话和记忆持久化

### 5.1 MySQL 和 Redis 的职责

项目没有把聊天记录只保存在本地文件或 C 盘缓存，而是采用 MySQL + Redis：

| 存储 | 职责 | 特点 |
| --- | --- | --- |
| MySQL | 保存完整会话、消息、Agent 运行记录和 AI 生成知识 | 持久化、可查询、不会因 Redis 重启丢失 |
| Redis | 缓存每个会话最近 20 条消息 | 读取快，用于构造模型上下文 |

读取上下文时优先访问 Redis；Redis 没有数据时从 MySQL 查询最近消息并回填 Redis。写入时同时追加 MySQL 和 Redis。

这符合“数据库是事实来源、缓存是性能优化”的企业工程原则。

### 5.2 Flyway 数据库迁移

数据库结构通过 Flyway 管理，而不是依赖手工建表：

- 聊天会话和聊天消息表；
- `agent_runs`：一次完整 Agent 运行；
- `agent_run_steps`：运行中的工具、模型、知识库步骤；
- `ai_generated_knowledge`：模型兜底生成的题目；
- 质量信号字段：题库依据、AI 生成、用户反馈；
- `chat_messages.run_id`：将助手消息关联到 Agent 运行。

每次结构变更都增加新的迁移版本，保证不同环境可以按顺序升级，避免直接修改历史迁移文件。

## 6. Agent Harness 运行追踪

### 6.1 为什么要记录运行链路

普通聊天只返回最终答案，出现问题时无法判断：

- 是路由错误；
- 是 RAG 没召回；
- 是工具执行失败；
- 是模型生成失败；
- 还是知识保存失败。

因此项目增加 `AgentRunService` 和运行上下文：

```text
一次用户请求
    -> start run
    -> tool step
    -> model step
    -> knowledge step
    -> record quality signals
    -> succeed / fail
```

每次运行都有唯一 `runId`，每一步包含：

- 序号；
- 类型：`tool`、`model`、`knowledge`；
- 名称；
- 开始和结束时间；
- 执行耗时；
- 成功或失败状态；
- 结果摘要或错误信息。

典型 Java 面试请求的运行步骤可能是：

```text
1. tool: interview_question
2. model: qwen_chat_fallback       # 题库未命中时才出现
3. knowledge: save_ai_generated_knowledge
```

运行记录写入失败不会阻断用户正常对话，但会记录日志。这样保证了可观测性功能不会反过来破坏核心业务。

### 6.2 线上质量指标

当前提供：

```http
GET /api/agent/metrics
```

指标包括：

- `successRate`：Agent 运行成功率；
- `groundedInterviewRate`：Java 面试回答中带本地题库引用的比例；
- `toolSuccessRate`：工具步骤成功率；
- `aiGeneratedRate`：AI 兜底生成比例；
- `averageDurationMs`：平均响应耗时；
- `feedbackHelpfulRate`：用户评价为有帮助的比例。

用户反馈接口：

```http
POST /api/agent/runs/{runId}/feedback
Content-Type: application/json

{
  "helpful": true
}
```

这些指标是工程质量信号，不等于事实准确率。没有人工标注时，不能把 `groundedInterviewRate` 直接写成“回答准确率”。

## 7. 已完成的 AI Native 能力

### 7.1 什么是本项目中的 AI Native

在本项目中，AI Native 不是简单地“在页面上接入一个聊天模型”，而是把模型能力放进业务流程的核心位置，让模型、知识、工具、记忆和评测共同参与一次请求的完成。

当前系统的一次 Java 面试问答大致如下：

```text
用户问题
    -> 会话模式和意图识别
    -> Agent 路由
    -> Java 题库工具
    -> RAG 检索与重排
    -> 千问基于上下文生成回答
    -> 引用 / AI 生成标记
    -> 运行链路、质量信号和反馈记录
```

因此，当前项目已经具备“模型不是附属功能，而是业务编排的一部分”的 AI Native 雏形。

### 7.2 已经落地的能力

#### 1. 模型能力进入业务主流程

通义千问不只是一个独立的聊天接口，而是参与以下业务流程：

- 普通对话回答；
- 基于题库上下文生成 Java 面试答案；
- 题库未命中时进行兜底生成；
- 根据上下文进行多轮对话；
- 在 Spring AI 工具调用场景中调用时间、天气和面试题工具。

对应实现主要位于：

- `QwenChatService`：封装通义千问对话调用；
- `SpringAiAnswerGenerator`：基于 RAG 上下文生成答案；
- `ConversationService`：编排模型、工具、知识库和持久化流程。

#### 2. 知识增强生成，而不是裸模型问答

Java 面试模式下，系统优先查询本地题库，再把召回结果交给模型生成答案。回答对象中还保留 `references`，用于说明回答使用了哪些知识。

这样做解决了两个问题：

- 降低模型自由发挥造成的事实偏差；
- 让回答具备可追踪的知识来源。

题库没有命中时才使用模型兜底，并将回答标记为 AI 生成。这形成了“有依据优先、无依据明确提示”的生成策略。

#### 3. 工具成为模型可使用的能力

项目使用 Spring AI `@Tool` 声明工具：

- `interview_question`：查询 Java 面试题；
- `time_query`：查询当前时间；
- `weather_query`：查询指定城市天气。

工具包含名称、描述和参数说明，Spring AI 可以据此生成工具 schema。模型能够根据用户问题决定是否需要工具，而应用层也保留 `AgentToolRegistry` 进行确定性路由和统一执行。

当前采用双层工具设计：

```text
模型侧：@Tool / ToolCallback
应用侧：AgentTool / AgentToolRegistry
```

模型侧负责表达“我能调用什么能力”，应用侧负责保证“工具如何被安全、可控、可测试地执行”。这比把所有业务逻辑直接塞进 Prompt 更容易维护。

#### 4. 具备 Agent 编排，而不是单次模型调用

`ConversationService` 已经承担 Agent 编排职责，会根据会话模式选择不同流程：

```text
普通对话
    -> 尝试时间 / 天气 / 面试题工具
    -> 无工具匹配时调用千问

Java 面试对话
    -> 优先调用 interview_question
    -> 有题库引用时返回 RAG 回答
    -> 无引用时调用千问兜底
    -> 保存 AI 生成知识
```

这说明系统已经从“Controller 调用 ChatService”演进为“根据上下文选择能力并处理回退”的 Agent 工作流。

#### 5. 具备长期记忆和短期上下文

AI 应用需要区分事实存储和上下文缓存：

- MySQL 保存完整会话、消息、Agent 运行记录和 AI 生成知识；
- Redis 保存每个会话最近 20 条消息，用于快速构造模型上下文；
- Redis 缺失时从 MySQL 回源，不把缓存当作唯一事实来源。

这让模型能够在多轮对话中获得上下文，同时不会因为 Redis 重启而丢失历史数据。

#### 6. 具备运行时可观测性

每次请求都有 `runId`，并记录工具、模型和知识库步骤：

```text
runId
  ├── tool: interview_question
  ├── model: qwen_chat_fallback
  └── knowledge: save_ai_generated_knowledge
```

每一步记录执行顺序、名称、状态、耗时、结果摘要或错误信息。通过 `HarnessToolCallbackProvider` 包装 Spring AI 工具回调后，即使是模型自主发起的工具调用，也能进入同一套运行追踪链路。

这使系统可以回答：

- 这次请求是否成功；
- 调用了哪个工具；
- 是否使用了本地题库；
- 是否触发了模型兜底；
- 哪一步耗时过长或执行失败。

#### 7. 具备 AI 质量评测和质量门禁

项目已经建立机器可读的离线评测集，不再只通过人工点击判断模型“看起来能用”。评测覆盖：

- RAG 正例命中；
- Top-3 召回；
- 跨领域边界问题；
- 禁止知识误召回；
- Agent 工具路由；
- 时间、天气、普通对话和 Java 面试混合场景；
- 答案关键事实点、引用一致性和固定回答结构。

当前 v2 评测集包含 44 条用例，质量门禁为：

- RAG 正例命中率不低于 80%；
- 边界误召回率不高于 20%；
- Agent 路由准确率不低于 95%。

另外维护了 5 条答案质量黄金用例，输出 `casePassRate`、`factCoverage`、`citationConsistencyRate` 和 `formatPassRate`。这些用例用于约束答案契约和回归检查，不把小规模事实点覆盖率夸大为大模型事实准确率。

最近一次真实基线：

```text
ragPositiveHitRate=1.000
ragPositiveRecallAt3=1.000
ragPositivePrecisionAt3=0.357
ragBoundaryFalseRecallRate=0.000
ragForbiddenHitRate=0.000
routeAccuracy=1.000
```

#### 8. 具备线上质量信号闭环

系统会累计记录：

- Agent 成功率；
- Java 面试题库有依据率；
- 工具成功率；
- AI 兜底生成率；
- 平均响应耗时；
- 用户反馈有帮助率。

用户还可以通过 `runId` 对回答提交反馈。反馈会与 Agent 运行关联，后续可以用于发现低质量问题、构建人工标注集和优化评测样本。

需要注意：这些是工程质量信号，不等同于事实准确率。当前还没有专家标注，因此不能把“题库有依据率”直接表述为“回答准确率”。

#### 9. 具备 AI 生成知识回写能力

当题库未覆盖用户问题时，系统会调用千问生成回答，并将问题、答案、分类、AI 标记和审核状态保存到 MySQL。候选内容先进入 `PENDING_REVIEW`，审核通过后才索引到 Qdrant。

该流程形成了一个初步的知识增长闭环：

```text
用户新问题
    -> 千问生成
    -> 自动分类
    -> 标记 AI 生成
    -> MySQL 持久化（PENDING_REVIEW）
    -> 人工审核
    -> APPROVED
    -> Qdrant 向量索引
    -> 后续可被检索
```

审核接口：`GET /api/knowledge/generated/pending`、`POST /api/knowledge/generated/{id}/approve`、`POST /api/knowledge/generated/{id}/reject`。当前已具备审核状态和发布闸门，知识版本、撤回和审核页面仍属于后续工作。

#### 10. 已加入自动化 CI 验证

`.github/workflows/ci.yml` 已配置 GitHub Actions：

- 推送到 `main` 或创建 Pull Request 时执行；
- 执行完整测试；
- 单独执行 Agent Harness 评测；
- 上传评测 JSON 报告；
- 使用测试 profile、H2、确定性 Embedding 和 Mock 千问，不读取真实 API Key、MySQL、Redis 或 Qdrant。

因此，AI 能力的修改可以进入持续集成流程验证，而不是依赖开发者本机的手工操作。

### 7.3 当前 AI Native 的边界

当前项目已经具备 AI Native 的核心工程骨架，但还不是完整的自主 Agent 平台：

- 意图识别主要依赖关键词分类，不是模型自主规划；
- 工具数量较少，暂时没有复杂的多步骤任务规划；
- 目前只有审核 API，还没有人工审核工作台；
- 已加入小规模答案事实点评测，但还没有专家标注驱动的大规模答案准确率评测；
- 还没有流式输出、停止生成和重试策略；
- 模型 Provider 和 API Key 还不能由用户在前端自主配置；
- 还没有多 Agent 协作和长期用户偏好记忆。

因此当前更准确的定位是：**具备 RAG、Tool Calling、记忆、运行追踪和评测门禁的 AI Native 应用基础版本**。

## 8. Web 和桌面端

### 7.1 Web 聊天页面

Web 页面位于：

```text
src/main/resources/static/
```

当前页面包括：

- 左侧普通对话和 Java 面试对话分类；
- 历史会话折叠和切换；
- 右侧主聊天区域；
- 用户气泡根据问题长度自适应；
- 助手回答支持 Markdown 渲染；
- 表格、代码块、列表和引用可读；
- RAG 引用显示在回答附近；
- AI 兜底回答显示提示；
- 左右区域可以拖动调整宽度；
- 长回答可以滚动查看。

### 7.2 JavaFX 桌宠

桌面入口是 `MyAgentDesktopApplication`，通过 JavaFX WebView 加载同一套 Web 页面，使 Web 和桌面端尽量共享聊天展示逻辑。

当前桌宠交互状态：

1. 桌宠透明、置顶、可拖动；
2. 拖动到屏幕边缘后自动吸附；
3. 先显示小球并短暂停顿；
4. 随后小球收缩到屏幕边缘；
5. 鼠标移入收缩位置时，小球弹出；
6. 第一次点击小球恢复完整桌宠；
7. 再点击完整桌宠打开或关闭聊天窗口；
8. 当前固定约 `170px` 正常大小，之前尝试的鼠标自由缩放功能已经取消。

桌宠使用项目资源中的 `fig1.jpg`，桌面版和 WebView 使用同一套聊天接口，因此回答逻辑、Markdown 内容和会话数据保持一致。

## 9. 离线评测和质量门禁

### 8.1 评测集

评测数据位于：

```text
src/test/resources/evaluation/agent-evaluation-cases.json
```

当前评测集 v2 共 44 条：

- 24 条 RAG 正例；
- 8 条知识库边界负例；
- 12 条 Agent 路由用例。

覆盖了：

- Java 基础；
- 集合；
- 并发；
- JVM；
- Spring；
- Spring Boot；
- Redis；
- MySQL；
- 分布式系统；
- 设计模式；
- 同义问法；
- Python、Linux、C++、Go、JavaScript 和操作系统等边界问题；
- 时间、天气、普通对话和 Java 面试路由。

### 8.2 指标定义

| 指标 | 含义 |
| --- | --- |
| `ragPositiveHitRate` | RAG 正例至少命中一个期望知识 ID 的比例 |
| `ragPositiveRecallAt3` | 期望知识 ID 在 Top 3 结果中的覆盖比例 |
| `ragPositivePrecisionAt3` | Top 3 结果中属于期望知识的比例 |
| `ragBoundaryFalseRecallRate` | 明确不属于题库的问题被错误召回的比例 |
| `ragForbiddenHitRate` | 命中禁止知识 ID 的用例比例 |
| `routeAccuracy` | Agent 选择正确工具或正确选择不调用工具的比例 |

### 8.3 当前真实基线

执行命令：

```powershell
.\mvnw.cmd -Dtest=AgentEvaluationTest test
```

当前真实结果：

```text
题库规模：10 个文件、107 道题
评测样本：44 条
ragPositiveHitRate=1.000
ragPositiveRecallAt3=1.000
ragPositivePrecisionAt3=0.357
ragBoundaryFalseRecallRate=0.000
ragForbiddenHitRate=0.000
routeAccuracy=1.000
```

质量门禁为：

- RAG 正例命中率不低于 80%；
- RAG 边界误召回率不高于 20%；
- Agent 路由准确率不低于 95%。

报告生成位置：

```text
target/evaluation/agent-evaluation-report.json
```

完整测试执行结果：

```text
Tests run: 69
Failures: 0
Errors: 0
Skipped: 0
BUILD SUCCESS
```

评测的核心工程思想是：先把错误样本加入回归集，再修改检索或路由逻辑；不能只凭一次人工询问就声称系统准确率很高。

## 10. 当前项目结构

```text
my-agent/
├── src/main/java/com/cyong/myagent/
│   ├── controller/       REST API、Swagger 接口和 DTO
│   ├── application/      用例编排、RAG、路由、运行追踪和指标
│   ├── domain/           会话、消息、面试题等核心领域对象
│   ├── infrastructure/   AI、工具、Markdown、Qdrant、MySQL、Redis 实现
│   ├── config/            Spring AI、RAG、天气和 OpenAPI 配置
│   └── desktop/           JavaFX 桌宠应用
├── src/main/resources/
│   ├── knowledge/         Markdown Java 面试题库
│   ├── db/migration/      Flyway 数据库迁移
│   ├── static/            Web 页面、样式、脚本和桌宠资源
│   ├── application.yaml   基础 profile 配置
│   └── application-qwen.example.yaml
├── src/test/java/         单元测试、集成测试和评测测试
├── src/test/resources/
│   └── evaluation/        机器可读评测用例
├── AI_EVALUATION.md       评测契约和线上指标定义
├── API_TESTING.md         Swagger 和接口测试说明
├── KNOWLEDGE_BASE.md      知识库维护说明
└── pom.xml                Maven 依赖和构建配置
```

### 关键类职责

| 类 | 主要职责 |
| --- | --- |
| `ConversationService` | 会话编排、路由、模型回退、消息持久化 |
| `RagKnowledgeService` | Qdrant 同步、边界判断、向量召回和词法重排 |
| `MarkdownQuestionParser` | 解析 Markdown 题库 |
| `InterviewQuestionDocumentMapper` | 题目到 Spring AI `Document` 的转换 |
| `AgentIntentClassifier` | 识别时间、天气、Java 面试和未知意图 |
| `AgentRouter` | 将意图映射为工具名称 |
| `AgentToolRegistry` | 注册、查找和执行应用层工具 |
| `HarnessToolCallbackProvider` | 包装 Spring AI 工具回调并记录运行步骤 |
| `AgentRunService` | 运行、步骤、质量信号、反馈和指标 |
| `GeneratedKnowledgeService` | 保存 AI 生成候选知识，并在审核通过后索引到 Qdrant |
| `QwenChatService` | 通义千问普通对话和上下文调用 |
| `MyAgentDesktopApplication` | JavaFX 桌宠窗口生命周期和收缩交互 |

## 11. 当前使用方式

### 后端和 Web 版

准备 MySQL、Redis、Qdrant 和通义千问配置后：

```powershell
.\mvnw.cmd spring-boot:run
```

访问：

```text
Web：    http://localhost:8010/
Swagger：http://localhost:8010/swagger-ui/index.html
```

### 桌面版

```powershell
.\mvnw.cmd javafx:run
```

桌面版会在同一进程内启动 Spring Boot，不需要再单独启动后端。

### 测试

```powershell
.\mvnw.cmd test
.\mvnw.cmd -Dtest=AgentEvaluationTest test
```

## 12. 当前边界和待改进项

当前版本已经是一个可用的基础版本，但还不是生产级 AI 产品，主要限制如下：

1. 意图识别目前主要基于关键词，复杂表达可能需要继续扩展评测集；
2. RAG 的 `Precision@3` 仍低于理想值，Top 3 中会包含同主题的相邻题目，后续可增加 reranker 或更精细的意图拆分；
3. AI 生成知识已经具备待审核、通过、拒绝状态和发布闸门，但还没有版本、撤回和审核页面；
4. 离线评测已经加入小规模事实点、引用一致性和格式评测，但还不是专家标注的大规模答案准确率；
5. 线上反馈目前只有“是否有帮助”，还可以增加错误类型、引用正确性和答案完整性；
6. `target/` 下的运行报告只适合本地查看，后续应接入 CI 或指标系统；
7. 桌面端仍需要完善 Windows 安装包、系统托盘和开机自启动；
8. 目前模型 API Key 仍由本地配置文件提供，前端自定义模型和 API Key 管理暂未实现。

## 13. 后续演进路线

建议按以下顺序继续推进：

### 第一阶段：把 Harness 接入 CI

- 已添加 `.github/workflows/ci.yml`；
- 每次推送到 `main` 或创建针对 `main` 的 Pull Request 时执行完整测试；
- 单独执行 `AgentEvaluationTest`，由测试自身检查质量门禁；
- 上传 `target/evaluation/agent-evaluation-report.json` 作为构建产物；
- CI 使用 `test` profile、H2、确定性 Embedding 和 Mock 千问，不读取真实 API Key、MySQL、Redis 或 Qdrant；
- 后续可以在保护分支中将该工作流设为合并必需检查，指标不达标时阻止合并。

### 第二阶段：完善评测和数据闭环

- 扩大专家标注答案集；
- 将答案事实点、引用正确性和答案结构评测扩展到更多题型；
- 增加多轮对话测试；
- 增加模型失败、Qdrant 不可用、Redis 不可用等故障注入测试；
- 记录评测版本、题库版本和模型版本。

### 第三阶段：提升 RAG

- 引入查询改写；
- 将问题意图和知识主题分开建模；
- 增加 metadata filter；
- 对 Top 20 结果使用 reranker；
- 对相邻题目做去重和多样性控制；
- 增加题库知识版本、发布和撤回能力；

### 第四阶段：产品化桌面应用

- 使用 `jpackage` 生成 Windows 安装包；
- 增加系统托盘；
- 增加开机启动选项；
- 支持流式输出、停止生成和重新生成；
- 增加收藏、错题、复习计划和模拟面试。

### 第五阶段：支持自定义模型

- 抽象统一的模型 Provider 配置；
- 前端输入并加密保存 API Key；
- 支持通义千问、OpenAI-compatible、DeepSeek 等模型；
- 为不同模型配置独立的 ChatModel、EmbeddingModel 和向量维度；
- 对 API Key 做权限隔离、脱敏展示和删除能力。

## 14. 简历项目描述素材

下面的内容可以在进一步确认线上样本量后整理到简历中：

> 基于 Spring Boot、Spring AI Alibaba、Qdrant、MySQL、Redis 和 JavaFX 构建桌面随宠 Java 面试 Agent；实现 Markdown 题库解析、稳定知识 ID、向量召回、词法重排、跨领域边界过滤和 AI 兜底知识回写；引入 Spring AI `@Tool` 与应用层 AgentTool 双层工具体系，记录 Agent 运行、工具步骤、耗时、题库依据、AI 生成和用户反馈等质量信号；基于 107 道题和 44 条离线评测用例，RAG 正例命中率 100%、Recall@3 100%、边界误召回率 0%、Agent 路由准确率 100%，并通过 69 个自动化测试。

写简历时要保留评测口径：

- 指标名称；
- 样本数量；
- 题库和评测集版本；
- 数据来自离线评测还是线上用户反馈；
- 不把“有题库引用”表述成“事实准确”。
