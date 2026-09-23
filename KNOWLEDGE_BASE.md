# 知识库现状

## 当前规模

当前题库包含 `15` 个 Markdown 文件、`214` 道题，已经可以作为 RAG 的工程评测基线。题目通过文件名和文件内序号生成稳定 ID，例如 `java-basic-1`；新增题目时不需要跨文件重新编号。

当前分类数量：

| 分类 | 题目数 |
| --- | ---: |
| Java 基础 | 11 |
| Java 集合 | 9 |
| Java 并发 | 18 |
| JVM | 18 |
| Spring | 14 |
| Spring Boot | 6 |
| MySQL | 32 |
| Redis | 31 |
| 分布式系统 | 16 |
| 设计模式 | 10 |
| 消息队列 | 14 |
| 计算机网络 | 18 |
| Netty | 8 |
| MyBatis | 5 |
| 系统设计 | 4 |

## 是否足够

对于当前阶段，`214` 道题足够完成以下目标：

- 验证 Markdown 解析、稳定知识 ID 和 Qdrant 写入流程；
- 验证向量检索、关键词补召回、边界拦截和跨主题污染控制；
- 建立可重复执行的 RAG Recall@3 和 Agent 路由准确率基线。

对于“覆盖常见 Java 面试题”的长期目标，目前还不够。主要不足不是数量本身，而是同一道知识点的问法、难度和场景还没有系统覆盖。后续扩容应该优先保证数据质量和评测覆盖，再单纯增加题目数量。

## 扩充优先级

### P0：补齐核心 Java 面试主干

- Java 基础：Object、equals/hashCode、String、泛型、异常、反射、序列化；
- 集合：HashMap、ConcurrentHashMap、ArrayList、LinkedList、TreeMap 的源码和场景对比；
- 并发：线程池、AQS、CAS、volatile、synchronized、ThreadLocal、CompletableFuture；
- JVM：内存区域、类加载与双亲委派、JMM、GC、OOM 和常见调优；
- Spring：IOC、AOP、Bean 生命周期、循环依赖、事务失效和传播行为；
- MySQL/Redis：索引、MVCC、锁、慢查询、缓存问题、持久化、分布式锁和一致性。

### P1：扩展后端工程场景

- Kafka 或 RocketMQ、Netty、ZooKeeper、Elasticsearch；
- Docker、Kubernetes、微服务治理、限流、熔断、配置中心；
- CAP、BASE、Raft、分布式一致性和高并发系统设计。

## 题库质量要求

每道题至少维护以下字段：

- 稳定 ID、来源文件、分类、难度；
- 标题、标签、关键词；
- 面试中可直接复述的简短回答；
- 包含原理、边界和实践取舍的详细回答；
- 适用的 Java/JDK/Spring/MySQL/Redis 版本信息。

每新增一个知识库文件，评测集至少同步增加：

- 2 个属于该文件的正例；
- 1 个相近但不属于该文件的边界例；
- 1 个同义问法或场景问法。

当前评测结果表明，题库已经能支撑第一版工程指标；下一轮重点是扩充同义问法、易混淆问题、跨主题干扰问题和版本差异问题，并持续观察 Recall、Precision 和误召回率的变化。

## AI 生成候选知识

题库未命中时生成的内容会写入 MySQL 的 `ai_generated_knowledge` 表，并标记为 `PENDING_REVIEW`。待审核内容不参与默认 `QuestionRepository` 查询，也不会写入 Qdrant。审核通过后才变为 `APPROVED` 并建立向量索引；拒绝后为 `REJECTED`，不会进入默认检索。

这条发布闸门是为了把“模型生成”与“可作为知识依据”区分开。后续扩展审核页面、知识版本和撤回能力时，应继续保持只有已发布内容进入默认检索。
