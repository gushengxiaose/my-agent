# 本机本地 RAG 部署计划

制定日期：2026-10-12。本文是实施计划，尚未安装模型、修改应用配置或执行真实模型评测。

## 1. 本机配置与结论

| 项目 | 实测结果 |
| --- | --- |
| 系统 | Windows 11 家庭版，已配置 WSL 2，默认发行版 Ubuntu |
| CPU | Intel i7-13650HX，14 核、20 线程 |
| 系统内存 | 可用总量约 23.73 GiB；检查时空闲约 10.02 GiB |
| GPU | RTX 4060 Laptop，显存 8188 MiB；检查时空闲 6682 MiB |
| NVIDIA 驱动 | 581.80 |
| 磁盘 | C 盘空闲 103 GiB；D 盘 40.1 GiB；E 盘 296 GiB |
| Java | 检测到 D:\JAVA\java21\bin\java.exe |
| Docker | CLI 29.8.0，当前未连接到 Docker Desktop Linux 引擎 |
| Ollama | PATH 和常见安装路径中均未检测到 |

本机适合单用户本地 RAG 开发与评测。第一阶段建议 Ollama 原生 Windows 安装 + Qwen3-4B 量化聊天模型 + BGE-M3 embedding + 现有 Qdrant/MySQL/Redis。先完成可测量的基线，再比较 Qwen3-8B。

4B、8B 都应核对下载版本的实际量化格式。8B 量化模型可以作为候选，但 8GB 显存还需容纳 KV cache、计算缓冲和其他程序；不能承诺长上下文或与其他 GPU 模型常驻时仍完全在显存内运行。下载体积和占用以实际模型为准。

暂不引入 reranker、检索规划大模型、A2A，也无需为模型推理再装一套 WSL/vLLM。保留现有单体和混合检索。

## 2. 目标链路

问题 → 本地 BGE-M3 → Qdrant 向量候选 + 现有词法候选 → 现有排序和边界过滤 → 本地 Qwen3 → 答案及来源。

文档入库时也使用本地 BGE-M3。检索与回答分别提供调试、评测能力；embedding 不是生成式检索 Agent。

## 3. 阶段一：安装与单模型验证

### 操作

1. 从 https://ollama.com/download/windows 安装 Ollama。使用 Windows 原生运行器，避免增加 GPU 容器配置工作。
2. 模型文件建议放到 `E:\AI\OllamaModels`。通过 Windows“编辑当前账户的环境变量”设置用户变量 `OLLAMA_MODELS` 为该路径，创建目录，然后完全退出并重新启动 Ollama。该设置应在第一次下载前完成；无需修改 HOME。
3. 关闭占用显存的游戏等程序。保持 NVIDIA 驱动可用；先使用 Ollama 自带运行环境，出问题后再排查，不预先安装完整 CUDA Toolkit。
4. 在新 PowerShell 窗口执行：

```powershell
ollama --version
ollama pull qwen3:4b
ollama pull bge-m3
ollama list
ollama run qwen3:4b
```

先只让聊天模型运行。用 10 个熟悉的 Java 问题检查中文回答与响应速度；这一步是模型连通性测试，不是知识库质量验收。

另一个 PowerShell 窗口检查：

```powershell
ollama ps
nvidia-smi
```

测试本地 embedding 接口：

```powershell
$ragEmbeddingBody = @{ model = 'bge-m3'; input = 'Java ConcurrentHashMap 的实现原理是什么？' } | ConvertTo-Json
$ragEmbeddingResponse = Invoke-RestMethod -Uri 'http://127.0.0.1:11434/api/embed' -Method Post -ContentType 'application/json' -Body $ragEmbeddingBody
$ragEmbeddingResponse.embeddings[0].Count
```

首次调用可能加载模型。此测试可能导致聊天模型卸载或 embedding 改用 CPU，不要求两个模型同时驻留 GPU。BGE-M3 的预期向量维度为 1024，以实测输出和运行模型信息核对。

### 验收

- Ollama 本地 API 可调用，聊天和 embedding 分别成功。
- `ollama ps` 确认实际 GPU/CPU 分配，记录模型标签、量化、显存、加载时间和响应时间。
- 无内存不足；模型目录位于 E 盘。
- 预留约 20～30GB 磁盘空间用于起步模型和下载余量；不是精确容量需求。

## 4. 阶段二：恢复依赖并增加独立 local 配置

### 操作

1. 启动 Docker Desktop，检查 `docker info` 和 `docker ps -a`。
2. 现有 `start-deps.bat` 会启动 Docker、尝试启动名为 `my-agent-qdrant` 的已有容器，并从 `D:\Redis\redis-server.exe` 启动 Redis。先确认容器和路径存在；脚本不会创建缺失的 Qdrant 容器，也不负责启动 MySQL。
3. 确认 MySQL 3306、Redis 6379、Qdrant HTTP 6333/gRPC 6334 可用。只绑定本机需要的接口，保留现有数据。
4. 新增 `application-local.yaml`，保留当前配置作为回退方案，明确激活 local profile。
5. Maven 增加与 Spring AI 1.1.2 对齐的 `spring-ai-starter-model-ollama`，使用 Spring AI 原生 Ollama 集成。虽然 Ollama 也支持部分 OpenAI 兼容接口，本阶段直接使用原生集成即可。
6. local 配置将 chat、embedding provider 均设为 Ollama，base URL 指向 `http://127.0.0.1:11434`，chat model 为 `qwen3:4b`，embedding model 为 `bge-m3`。验证 DashScope 自动配置被禁用，不发生隐式云端回退。

配置属性、模型选项和自动配置条件需以项目实际使用的 Spring AI 版本验证，不能直接套用其他版本教程。当前 pom 主要接入 DashScope，尚未接入 Ollama。

### 必须处理的源码接入点

- `attachment/infrastructure/SpringAiAttachmentAiClient.java` 当前只在 chat provider 为 dashscope 时启用，并使用 DashScope 专属视觉选项。需要提供 local 附件适配器，或明确关闭本地 profile 的附件 AI 能力，不能仅改 provider 后就认为附件也已迁移。
- 检查 `QwenChatService`、回答生成器和面试评分器是否存在云端专属选项或模型名，统一走本地 ChatClient。
- 明确 `ConversationService` 的通用回答回退使用本地服务；本地模式故障不得自动改用云端。
- 检查超时：现有模型调用默认 45 秒、向量调用 15 秒。先测冷启动与首次入库，再决定 local profile 是否调整，且保持有界超时。

### 验收

- local profile 启动成功，业务仍运行在 8010。
- 普通聊天、基于资料回答、面试评分分别可用，JSON 输出经过实际验证。
- 运行时确认 chat/embedding 的请求目标均为本机；不只检查配置文件名称。

## 5. 阶段三：重建本地向量索引

### 操作

1. 创建新 collection，例如 `my-agent-knowledge-bge-m3-local-v1`。根据实际 embedding 维度初始化，不删除或混写旧 collection。
2. 使用本地 embedding 为 214 道现有题目重新建立向量。保留目前题目级切分、标题、标签和分类信息，避免同时改变多个变量。
3. 首次批量建索引时先让 embedding 单独运行，避免和聊天模型争用 8GB 显存。
4. 第一阶段优先使 embedding 在 CPU 运行或限制模型同时驻留 GPU，聊天使用 GPU。具体控制方式应在 Ollama 和 Spring AI 所用版本确认；必要时比较模型加载/卸载方案，以实测延迟决定。
5. 检查 `/api/rag/status`，确认 `vectorReady=true`，题目数量与资料一致。

### 注意

- 新旧模型向量空间不同，即使维度相同也不可混用。
- 现有相似度阈值 0.5 应重新评测，不能视为 BGE-M3 的通用最优值。
- 保留词法降级，但评测时记录是否降级，避免将词法命中误认为 embedding 效果。

## 6. 阶段四：分开评测检索和回答

### 检索评测

沿用 `/api/rag/retrieve`、现有标注题集，并增加真实用户表达：同义改写、缩写、缺少题库原词、多个概念、域外问题和知识库无答案问题。

现有最终只返回 Top 3，应在调试能力中记录 Top 20 候选、各路分数、过滤原因和最终结果，才能区分候选召回失败和排序/过滤失败。评测 Recall@20、最终 Recall@3、首位命中及边界误召回，并检查标注完整性。

`RagKnowledgeService.retrieve()` 目前要求 `specificLexicalScore() > 0`，可能拦住词面差异大的正确向量候选。根据同义改写测试比较门槛变化，不直接删除防误召回规则。

### 回答评测

给本地模型固定的正确资料，独立检查事实准确性、引用、无答案时拒答和面试评分 JSON 格式。再评测完整链路。若模型支持思考模式，应按任务明确控制，尤其防止影响 JSON 解析和延迟。

可以复用 `test/integration/real-model-evaluation.cjs`，设置实际 chat、embedding 和 collection 元数据后执行。它测量的是包含词法和回答回退的完整 API 链路，不证明每次都用了真实生成模型；其中事实检查是关键词匹配，需要人工复核。报告写入 `target/evaluation/real-model-evaluation-report.json`，应保存带版本的副本用于比较。

当前 100% 离线 Recall@3 使用确定性测试 embedding，不是本地 BGE-M3 的质量基线。

### 性能调试

- 起步上下文约 4096 tokens，超过时进行有意识的裁剪；确认资料和对话确实能放入，不静默截断关键证据。
- 单用户、单请求优先，不开启多个聊天模型并发常驻。
- 记录冷/热启动、首 token 时间、总生成时间、检索时间、显存峰值、内存和 CPU/GPU 分配。
- Docker/WSL 占用过高时，根据实测调整内存限额；本机检查时仅约 10GiB 内存空闲。
- 如 4B 质量不足，再 `ollama pull qwen3:8b`，用同一题集比较。8B 可能触发 CPU offload；质量收益和延迟都需记录。

## 7. 阶段五：完成严格本地化

- 图片文本优先评估本地 PaddleOCR；视觉理解确有需求时，再评估视觉模型，避免立即与聊天模型共享显存常驻。
- 附件正文分类和知识提取改用本地模型。迁移完成前，明确关闭相应能力，不能静默转云端。
- 检查日志、监控、工具、备份和回退是否发送正文。天气等外部工具与知识库推理分开管理；严格离线模式需按实际要求关闭。
- Ollama 保持仅本机可访问，不为方便而绑定所有网卡。未来多人使用时再增加身份认证和检索权限过滤。
- 下载模型通常需要联网；模型下载完成后的推理可在本地进行。端点检查和应用实际出网验证通过后，才宣称业务资料全程本地处理。

## 8. 后续升级判断

| 实测问题 | 优先动作 |
| --- | --- |
| 正确资料未进入候选 | 调整 embedding、查询表达、切分、候选阈值和补充召回 |
| 正确资料进入候选但排不到前面 | 调整排序，比较轻量本地 reranker；评估 CPU 延迟 |
| 正确资料已提供但回答不准确 | 调整 prompt，比较 4B/8B，验证生成参数 |
| 复杂问题需要多次查找 | 实验查询改写/拆解，评估是否需要检索规划模型 |
| Agent 需要独立部署、跨应用协作 | 再引入 A2A；普通接口已经能实现独立调试 |

## 9. 执行清单

- [ ] Ollama 安装、E 盘模型目录、4B 和 embedding 独立验证。
- [ ] Docker/Qdrant/Redis/MySQL 检查与恢复。
- [ ] Spring AI Ollama 依赖、local profile、各 AI 适配器处理。
- [ ] 新 collection、本地 embedding 重建和索引验收。
- [ ] 检索、固定上下文回答、完整链路评测及性能记录。
- [ ] 按同一题集比较 8B，选择质量与延迟更合适的模型。
- [ ] 附件/OCR、日志、外部工具和回退的本地化验收。
- [ ] 根据证据决定 reranker、查询规划和 A2A。

建议从第一阶段开始；安装与部署工作尚未执行，不能把计划清单标为已完成。
