# my-agent 接口测试说明

这个文件用于先跑通千问模型对话接口，方便你在 Apifox、Postman 或 IDEA HTTP Client 里可视化测试。

## 0. Swagger UI 测试入口

项目启动后，浏览器打开：

```text
http://localhost:8010/swagger-ui/index.html
```

如果你想看 OpenAPI 原始 JSON，打开：

```text
http://localhost:8010/v3/api-docs
```

在 Swagger UI 页面里：

1. 找到要测试的接口分组，例如 `千问直连对话`。
2. 展开 `POST /api/qwen/chat`。
3. 点击 `Try it out`。
4. 在 Request body 中填写 JSON。
5. 点击 `Execute`。
6. 查看下方 `Response body`。

## 1. 启动前准备

不要把 API Key 写进代码或配置文件。先在 PowerShell 中设置环境变量：

```powershell
$env:AI_DASHSCOPE_API_KEY="你的千问 DashScope API Key"
```

然后启动 qwen 配置：

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=qwen"
```

启动成功后，控制台应该能看到类似信息：

```text
Started MyAgentApplication
Tomcat started on port 8010
```

## 2. 千问直连对话接口

这个接口直接调用千问模型，不走本地 Java 高频题知识库，适合先验证大模型是否接通。

请求配置：

```text
Method: POST
URL: http://localhost:8010/api/qwen/chat
Content-Type: application/json
```

请求体：

```json
{
  "message": "请用面试回答的方式解释 Java HashMap 的底层结构"
}
```

成功响应示例：

```json
{
  "answer": "HashMap 的底层结构可以从 JDK 1.8 的数组、链表和红黑树三个部分来回答..."
}
```

## 3. Java 高频题知识库问答接口

这个接口会先从 `src/main/resources/knowledge/` 中检索相关题目，再把检索到的内容交给千问组织答案。

请求配置：

```text
Method: POST
URL: http://localhost:8010/api/chat
Content-Type: application/json
```

请求体：

```json
{
  "message": "HashMap 的底层结构是什么？"
}
```

成功响应示例：

```json
{
  "answer": "HashMap 的底层结构主要由数组、链表和红黑树组成...",
  "references": [
    {
      "id": "Q001",
      "title": "HashMap 的底层结构是什么？"
    }
  ]
}
```

## 4. 常见问题

如果控制台提示 API Key 相关错误，优先检查：

- 当前 PowerShell 窗口是否设置了 `AI_DASHSCOPE_API_KEY`。
- 是否在同一个 PowerShell 窗口里启动项目。
- 是否使用了 `qwen` profile 启动项目。

如果接口返回 404，优先检查：

- 启动命令是否带了 `"-Dspring-boot.run.profiles=qwen"`。
- 控制台是否真的显示项目启动成功。
- 请求地址是否写成了 `/api/qwen/chat` 或 `/api/chat`。

如果接口返回 400，通常是请求体不符合要求，比如：

```json
{
  "message": ""
}
```

`message` 不能为空。

## 5. Harness 指标与反馈

在 Swagger 中调用 `GET /api/agent/metrics`，可以查看 Agent 成功率、Java 面试题库有依据率、工具成功率、AI 兜底生成率、平均耗时和用户反馈比例。

对聊天响应中的 `runId` 提交反馈：

```text
POST http://localhost:8010/api/agent/runs/{runId}/feedback
Content-Type: application/json
```

```json
{
  "helpful": true
}
```

## 6. 审核 AI 生成知识

题库未命中时，系统会把千问生成的题目保存为 `PENDING_REVIEW`，不会自动写入默认 RAG 索引。可以在 Swagger 中先查询待审核内容：

```text
GET /api/knowledge/generated/pending
```

审核通过并发布：

```text
POST /api/knowledge/generated/{id}/approve
Content-Type: application/json
```

```json
{
  "reviewer": "your-name"
}
```

拒绝候选内容时，把路径中的 `approve` 改为 `reject`。只有 `approve` 成功后，知识才会写入 Qdrant 并参与默认检索。
