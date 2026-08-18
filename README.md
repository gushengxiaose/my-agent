# my-agent

## 项目简介

`my-agent` 是一个面向 Java 面试学习场景的桌面智能助手。应用以桌宠形式常驻桌面，点击桌宠可以打开聊天窗口，进行普通对话和 Java 高频面试题问答。

## 当前功能

- JavaFX 桌宠窗口：透明、置顶、可拖动。
- 单击桌宠打开或隐藏聊天窗口。
- 右键桌宠可以打开对话或退出应用。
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
- MySQL 5.7+，并确保服务已启动
- Redis 6+，并确保服务已启动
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

然后编辑 `application-qwen.yaml`，将 `REPLACE_WITH_...` 替换成真实配置。当前基础 `application.yaml` 只负责激活 `qwen` profile，所有运行参数统一由 `application-qwen.yaml` 提供。

如果希望把 JavaFX WebView 的缓存也放到指定位置，可以额外配置：

```powershell
$env:MY_AGENT_DATA_DIR = "E:\my-agent-data"
```

未配置时，WebView 数据默认位于项目运行目录的 `data/webview`，不会再使用用户目录下的 C 盘路径。`data/` 已加入 Git 忽略规则。

## 启动桌面版

在项目根目录执行：

```powershell
.\mvnw.cmd javafx:run
```

启动后，桌宠会出现在主屏幕右下角：

- 单击：打开或隐藏聊天窗口。
- 拖动：移动桌宠位置。
- 右键：打开对话或退出应用。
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
- 增加模拟面试与复习计划。
