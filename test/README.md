# 测试与验收说明

更新：2026-09-28。命令均从仓库根目录执行。默认 Maven 测试不访问真实模型或测试容器。

## 1. 快速后端回归

```powershell
.\mvnw.cmd test
```

本机离线命令（其他机器不要照搬缓存路径）：

```powershell
.\mvnw.cmd -o -B '-Dmaven.repo.local=C:\Users\26372\.m2\repository' test
```

默认测试包括 H2 持久化、真实事务提交/回滚、同轮次竞争提交、失联 token 回收、降级评分重试、发布重试、SSE 饱和与超时、向量启动边界和检索评测。H2 不是 MySQL 行为的完整替代品。

V11 及 V12–V14 有 H2 兼容模式迁移测试；完整 V1–V14 MySQL 迁移由下面的可选测试验证。

## 2. 浏览器 smoke

Node 只用于测试，不作为产品前端运行或构建依赖。

```powershell
npm install --prefix target/frontend-tools --no-save playwright@1.62.1
node target/frontend-tools/node_modules/playwright/cli.js install chromium
$env:NODE_PATH = "$PWD\target\frontend-tools\node_modules"
$env:PREVIEW_BROWSER = 'bundled'
node test/frontend/review-smoke.cjs
node test/frontend/attachment-preview-smoke.cjs
node test/frontend/reliability-smoke.cjs
```

若已安装 Chrome，可不设置 `PREVIEW_BROWSER`。脚本使用临时本机 HTTP 服务和模拟接口，不需要启动真实应用。截图在 `target/frontend-smoke/`。

断言覆盖：到期复习空队列/失败恢复/训练结束，附件预览与本地缓存，上传内容不执行脚本，窄屏布局与顶栏遮挡，100 条历史节点保留，长答案无固定逐字等待，降级评分不显示下一题，以及 XHR 超时清理。

## 3. 原生 JavaFX WebView smoke

在具备 JavaFX 图形运行条件的桌面系统执行；不显示应用窗口，也不启动真实数据库或模型。

```powershell
$env:RUN_WEBVIEW_IT = 'true'
.\mvnw.cmd '-Dtest=WebViewCompatibilityIT' test
Remove-Item Env:RUN_WEBVIEW_IT
```

使用项目实际 JavaFX WebKit 加载页面，验证脚本初始化、Markdown 安全样例、历史 DOM 保留和评分降级提示。普通 Linux 无显示环境不自动执行这个测试。物理桌宠窗口、输入法、拖拽、多屏 DPI 和视觉动画仍需人工检查。

## 4. 可选真实依赖测试

使用专用 Docker Compose 项目 `my-agent-it`。仅绑定回环端口 MySQL 13306、Redis 16379、Qdrant gRPC 16334，不挂载现有数据卷。

```powershell
docker compose -p my-agent-it -f test/integration/compose.yaml up -d --wait
$env:RUN_DEPENDENCY_IT = 'true'
.\mvnw.cmd '-Dtest=MySqlReliabilityIT,RedisMemoryIT,QdrantVectorIT' test
Remove-Item Env:RUN_DEPENDENCY_IT
docker compose -p my-agent-it -f test/integration/compose.yaml down --volumes
```

只在专用测试容器上运行。MySQL 测试固定使用 `my_agent_it` 库和测试凭据，执行 Flyway 全量迁移及已有事务用例；Redis 测试只创建并清理带 UUID 的测试键；Qdrant 测试只创建并删除 UUID 命名的测试集合。不要把端口转发到生产实例。

- `MySqlReliabilityIT`：复用七项持久化可靠性测试，在 MySQL 上检查迁移、事务、并发占用和聚合查询。
- `RedisMemoryIT`：真实执行 Lua，验证水位不匹配回源、迟到快照拒绝、追加竞争失效和 TTL。
- `QdrantVectorIT`：真实向量 upsert、重复 ID 与过期点清理；使用固定 embedding，因此不测语义质量。

这些测试名以 `IT` 结尾，默认 `mvn test` 不执行，并受环境变量门禁控制。对应 GitHub 工作流为 `.github/workflows/integration.yml`，通过 `workflow_dispatch` 手动触发。

**本轮状态：代码已编译，未实际连接测试容器。Docker 管道访问被拒绝，自动审批服务随后返回 HTTP 503，提权检查未执行。此项需要在可用环境补验收。**

## 5. 可选真实模型与 embedding 评测

先启动配置正确的真实应用，建议使用独立评测向量集合。运行脚本会产生 embedding/模型调用费用，不在普通 CI 中启用。

```powershell
$env:RUN_REAL_MODEL_EVAL = 'true'
$env:EVAL_BASE_URL = 'http://127.0.0.1:8010'
$env:EVAL_CHAT_MODEL = '填写实际对话模型名'
$env:EVAL_EMBEDDING_MODEL = '填写实际向量模型名'
$env:EVAL_VECTOR_COLLECTION = '填写实际评测集合名'
node test/integration/real-model-evaluation.cjs
Remove-Item Env:RUN_REAL_MODEL_EVAL
```

脚本先检查向量就绪，再分别调用 `/api/rag/retrieve` 和 `/api/chat`；生成 `target/evaluation/real-model-evaluation-report.json`，记录样例、引用、缺失事实词、耗时和操作人填写的模型配置。失败退出码为 1。它不会创建聊天会话。

报告中的模型配置由操作人提供，不是服务端认证结果；运行中的词法/答案降级也可能参与返回。关键词事实检测无法代替专家评分，特别是误解、追问质量和提示注入，需要人工抽查。本轮没有执行付费真实模型测试。

## 6. 上线前人工验收

- 备份原数据库，在副本上检查 V12–V14 升级及旧评分的 LEGACY 显示。
- 检查真实 Redis 故障期间聊天写入正常，恢复后下一轮上下文不丢失中间消息。
- 停止测试 Qdrant，确认 `/api/rag/status` 报降级且词法检索可用；恢复后等待重试，确认向量恢复。
- 让模型超时或返回非法评分，确认仍在原题，学习记录和 SM-2 没有推进；重试只计一次正式提交。
- 桌宠在左侧负坐标副屏、右侧副屏及不同 DPI 屏幕上拖动、缩球、恢复；拔掉副屏后检查位置恢复。
- 在实际 JavaFX 窗口里检查 Enter/Shift+Enter、中文输入法、长回答滚动和附件预览。

默认 CI 已加入三项浏览器脚本并上传截图。远程 CI 是否通过以 GitHub 运行记录为准，本轮没有推送或触发远程工作流。
