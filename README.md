# 链枢 · 制造业供应链智能协同平台

面向制造企业的采购协同演示系统：采购员提需求 → AI 找供应商并自动询价 → AI 六维比价 → 人工确认 → 采购订单与供应商在线确认 → 超时自动替补 → 到货验收入库 → 库存与供应商评级回写。

四个入口：

| 入口 | 地址 | 谁用 |
|---|---|---|
| 管理端 | `/app/**`（登录后） | 管理员、采购经理、采购员、审批人、仓库管理员 |
| 供应商注册 | `/apply` | 任何供应商（免登录） |
| 报价页 | `/quote/{token}` | 被询价的供应商（免登录，72 小时有效） |
| 订单确认页 | `/po/{token}` | 被下单的供应商（免登录，12 小时内有效） |

## AI 助手：既能回答问题，也能发起采购

聊天页 `/app/agent-chat` 现在有两个入口动作，由 AI 路由自动区分：

- **系统问答**：例如“现在库存还有多少？”“目前有哪些采购订单？”“哪家供应商评级最高？”“为什么推荐这家供应商？”“那在途呢？”。助手通过 **MCP（Model Context Protocol）** 调 Java 后端实时查询后回答，不再把这些话误建成采购需求。
- **发起采购**：例如“采购 500 个 M8 螺栓，12 天内送到四川民族学院”。识别到明确采购意图后仍走原有创建需求 → AI 评估 → 询价 → 比价 → 人工确认 → 下单发邮件流程，原有采购状态机与 LangGraph 工作流不受影响。

调用链：

```
Vue AgentChat → Java POST /api/agent/chat（用户 JWT）
  → Python POST /api/ai/assistant/chat（X-Internal-Key + X-Operator-Id）
    → DeepSeek 意图路由 / 工具调用
      → 内置 MCP 客户端 POST /internal/mcp（X-Internal-Key + X-Operator-Id）
        → Java MCP 服务端（JSON-RPC 2.0，Streamable HTTP 2025-03-26）
          → Java 业务 Service → MySQL / Redis
```

- Java MCP 服务端位于 `org.td.mcp`，工具只读，复用 Java 业务服务，不连库写数据。
- 工具清单由 MCP `tools/list` 动态发现。当前 21 个只读工具覆盖：系统总览、库存三口径、库存流水、采购需求（列表/详情）、供应商（列表/详情/评级）、询价与报价（列表/详情）、采购订单（列表/详情/时间线/替补建议）、AI 评估与六维得分/报告、我的待办、通知邮件、审计日志、仓库、品类物料、到货验收（列表/详情）、供应商入驻申请。
- **流式输出**：聊天页调用 `POST /api/agent/chat/stream`（SSE，事件 `meta → tool* → delta* → done`，异常为 `error`）。Python 用 DeepSeek/OpenAI 兼容 `stream=True` 逐块产出 token，经 FastAPI `StreamingResponse` → Java `StreamingResponseBody` 原样透传 → 前端 `fetch + ReadableStream` 实时追加；等待首字时显示“正在思考/正在查询系统数据”，正文生成时显示光标并逐字输出。需要先调用 MCP 工具时，工具轮不刷屏，拿到数据后的最终回答仍是流式的。原非流式 `POST /api/agent/chat` 保留兼容。
- **权限与页面一致**：AI 透传当前登录操作人 ID；MCP 工具按 `stock:view`、`supplier:read`、`receipt:confirm`、`supplier:audit`、`audit:view`、`demand:read` 等权限校验，未授权会返回工具错误而不是数据。总览也会按权限裁剪敏感聚合项。
- **只读边界**：助手只回答问题；创建/取消订单、审批、调整库存等写操作仍只在对应业务页面进行。问答不会自动修改任何业务数据。
- 未配置 `LLM_API_KEY` 时退化为有限的关键字查询（库存、供应商、需求、订单、待办）；要获得自然语言理解与多步工具调用，需要真实模型 key。参考实现：`ai_backend/services/assistant_service.py`、`ai_backend/services/mcp_client.py`、`backend/src/main/java/org/td/mcp/`。

## 供应商入驻邮件通知

- **提交成功回执**：供应商入驻申请事务提交后发送，主题为「【链枢】入驻申请已提交成功，等待审核（供应商编号）」。正文包含联系人称呼、企业名称、供应商编号、申请编号、提交时间、当前状态，并明确告知：**将在 3~5 个工作日内完成资料审核并通过邮件答复结果**。
- **审核通过通知**：管理员审核通过的事务提交后发送，主题为「【链枢】入驻申请已通过审核（供应商编号）」。正文告知已正式成为平台供应商、账号已启用，并提示后续通过登记邮箱接收询价邀请与采购订单、打开专属链接报价或确认订单；管理员填写的审核说明也会展示（如有）。
- 两种邮件均落 `notification_log`，业务类型分别为 `SUPPLIER_APPLY_RECEIVED`、`SUPPLIER_APPLY_APPROVED`，在后台「通知记录」可按类型筛选并预览正文。
- **邮件失败不影响业务**：通知在数据库事务提交后执行，发送失败只把通知记录标为 `FAILED` 并记错误，不回滚已成功的申请/审核。本地未启用真实 SMTP（`TD_MAIL_ENABLED=false`）时记录状态为 `SKIPPED`，仍生成正文供后台预览。
- 开启真实投递需配置 QQ 邮箱 SMTP 授权码（不是登录密码）：`TD_MAIL_ENABLED=true`、`MAIL_USERNAME=你的QQ邮箱`、`MAIL_PASSWORD=SMTP授权码`、`TD_MAIL_FROM=你的QQ邮箱`。Docker Compose 演示默认把邮件投递到 MailHog，不会真实外发。

## 技术栈与目录

```
smart-supply-chain-platform/
├── backend/        Java 17 + Spring Boot 3.5 + MyBatis(XML) + MySQL + Redis + RabbitMQ + MinIO
├── ai_backend/     Python 3.11 + FastAPI + SQLAlchemy 2.0 async + LangGraph + PostgreSQL/pgvector
├── front-end/      Vue 3 + Vite + Pinia + Vue Router + Axios + Element Plus
├── database/       mysql/schema.sql、mysql/seed.sql、pgvector/init.sql（表结构已定，不要改）
├── docs/           00 方案 / 01 架构 / 02 数据模型 / 03 需求分析 / 04 功能说明书
└── docker-compose.yml
```

核心约束：Java 是唯一数据权威方；AI 服务不连 MySQL，只通过 `/internal/**` 工具接口读写业务数据；长周期流程由 MQ + 定时扫表驱动。

## 一键启动（Docker Compose）

前置：安装 Docker Desktop（含 Compose v2），并确保 80 / 8080 / 8300 / 3306 / 5432 / 6379 / 5672 / 9000 / 9001 / 1025 / 8025 端口空闲。

```bash
# 可选：配置大模型与向量化 key；不配置则 AI 自动走 mock，全流程仍可跑通
cp .env.example .env

docker compose up -d --build
```

启动后：

| 服务 | 地址 | 说明 |
|---|---|---|
| 管理端 / 公开页 | http://localhost | Nginx 托管前端并反向代理 `/api` |
| 后端接口文档 | http://localhost:8080/doc.html | knife4j |
| AI 服务 | http://localhost:8300 | FastAPI |
| MailHog 收件箱 | http://localhost:8025 | 开发环境所有邮件进这里 |
| MinIO 控制台 | http://localhost:9001 | minioadmin / minioadmin |
| RabbitMQ 控制台 | http://localhost:15672 | linkshu / linkshu123 |

默认账号：`admin / admin123`（后端首次启动自动创建；其余角色与权限由 `seed.sql` 预置）。

首次启动会自动执行 `database/mysql/schema.sql`、`seed.sql` 和 `database/pgvector/init.sql`；**这些脚本只在数据卷为空时执行**。

## 本地开发（不使用 Docker）

中间件先就绪：MySQL 8（库 `linkshu`）、PostgreSQL 16 + pgvector（库 `linkshu_vec`）、Redis 7（密码默认 `123456`）、RabbitMQ、MinIO，邮件用 MailHog（SMTP 1025）。

```bash
# 1. 初始化数据库（仅首次）
mysql -uroot -p < database/mysql/schema.sql
mysql -uroot -p < database/mysql/seed.sql
psql -U postgres -d linkshu_vec -f database/pgvector/init.sql

# 2. 后端（8080）
cd backend
mvn spring-boot:run

# 3. AI 服务（8300，Windows 本机用 serve.py）
cd ai_backend
pip install -r requirements.txt
python serve.py

# 4. 前端（5173，/api 已代理到 127.0.0.1:8080）
cd front-end
npm install
npm run dev
```

Windows 本地一键启动：在项目根目录运行 `startup.cmd`（实际逻辑在 `scripts\dev-services.ps1`）：

| 命令 | 行为 |
|---|---|
| `startup.cmd` | **幂等启动**：逐个检查健康接口，已健康的服务直接复用不重启、不重复开进程；缺失或异常的托管服务才启动 |
| `startup.cmd restart` | 强制停掉全部托管服务并清理旧版启动器遗留窗口，再全部重启 |
| `startup.cmd stop` | 停止 MinIO、后端、AI、前端全部托管进程 |
| `startup.cmd status` | 查看端口、健康状态、监听进程 PID |

> 建议在 CMD / PowerShell 里执行这些命令；脚本不再为每个服务弹出常驻终端窗口，而是隐藏后台运行。各服务日志写到 `logs\minio.log`、`logs\backend.log`、`logs\ai.log`、`logs\frontend.log`，进程记录在 `.run\*.pid.json`（两者都是运行产物）。旧版遗留的 `Linkshu Backend / AI / Frontend / MinIO` 窗口会在 `restart` 或 `stop` 时自动关闭。若 9000 被非 MinIO 程序占用（常见是 VMware NAT Service 的 `vmnat.exe`），脚本会报端口冲突而不会误杀或误当作 MinIO。

启动顺序为 MinIO → Backend → AI → Frontend：MinIO 未运行时调用 `D:\app\Minio\startup.cmd`（API 9000 / 控制台 9001，数据目录 `D:\app\Minio\data`）；已运行时直接复用。资质附件只写 MinIO，路径形如 `smart-supply-chain/supplier/YYYY-MM-DD/<uuid>.<ext>`，MinIO 不可用时申请事务会整体回滚。

本地默认连接参数在 `backend/src/main/resources/application.yml` 与 `ai_backend/config/settings.py`，可用环境变量覆盖（见下表）。邮箱默认不真实投递（`TD_MAIL_ENABLED=false`）；本地想收信可把后端配置改为 MailHog：`SPRING_MAIL_HOST=localhost`、`SPRING_MAIL_PORT=1025`、`SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=false`、`SPRING_MAIL_PROPERTIES_MAIL_SMTP_SSL_ENABLE=false`、`TD_MAIL_ENABLED=true`。

## 主要环境变量

| 变量 | 默认值 | 作用 |
|---|---|---|
| `MYSQL_USER` / `MYSQL_PASSWORD` | `root` / `123456` | MySQL 账号 |
| `REDIS_HOST` / `REDIS_PASSWORD` | `localhost` / `123456` | Redis |
| `RABBITMQ_HOST` / `RABBITMQ_USER` / `RABBITMQ_PASSWORD` | `localhost` / `guest` / `guest` | RabbitMQ |
| `MINIO_ENDPOINT` / `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | `http://localhost:9000` / `minioadmin` / `minioadmin` | 资质文件存储 |
| `TD_AI_BASE_URL` | `http://localhost:8300` | Java 调 AI 服务地址 |
| `TD_PUBLIC_BASE_URL` | `http://localhost:5173` | 邮件里报价页/订单页链接前缀 |
| `TD_INTERNAL_KEY` | `linkshu-internal-key-2026` | Java 与 AI 之间的内部密钥 |
| `TD_JWT_SECRET` | 内置演示值 | JWT HS256 密钥（生产必须替换） |
| `TD_MAIL_ENABLED` / `SPRING_MAIL_HOST` / `SPRING_MAIL_PORT` | `false` / `smtp.qq.com` / `465` | 邮件投递开关与 SMTP |
| `TD_SCHEDULER_ENABLED` | `true` | 4h 提醒 / 9h 待办 / 12h 超时 / 补偿任务开关 |
| `LLM_API_KEY` / `LLM_BASE_URL` / `LLM_MODEL` | 空 / DeepSeek / `deepseek-chat` | 需求解析与报告生成；无 key 自动 mock |
| `EMBEDDING_PROVIDER` / `EMBEDDING_API_KEY` | `openai` / 空 | 供应商向量化；无 key 时用确定性 mock 向量 |

## 全链路验收（6 条）

1. 供应商在 `/apply` 提交 → 管理员在「供应商审核」通过 → 供应商列表状态启用、评级为“新供应商”、知识库可检索。
2. 采购员建需求 → AI 解析 → 开始评估 → MailHog 收到询价邮件 → 打开链接报价 → 全部回齐后自动评分并停在“待人工确认” → 确认生成订单草稿。
3. 发送订单 → 供应商在订单页接受；另起一单等 12 小时未确认 → 自动超时、链接失效、在途释放、出现替补建议 → 发送替补；连续 3 家不确认后转“需人工处理”。
4. 供应商发货 → 登记到货（部分合格）→ 确认入库 → 库存三口径、流水、订单进度、供应商评级同步更新。
5. 评估停在“待人工确认”时重启后端与 AI 服务 → 点确认仍能正常生成订单（LangGraph 状态持久化）。
6. 采购员代录电话单 → 不发邮件、直接待收货 → 到货确认 → 库存增加。

## 常用地址速查

- 登录：`POST /api/auth/login`，请求头 `Authorization: Bearer <token>`
- 公开报价：`GET/POST /api/public/quotes/{token}`
- 公开订单：`GET /api/public/po/{token}`，`POST .../accept|reject|reschedule`
- 公开注册：`POST /api/public/supplier/apply`（multipart：`payload` JSON + `files`；附件单个 ≤10MB、最多 10 个且合计 ≤40MB，支持 jpg/jpeg/png/pdf/docx/xlsx；超限由后端返回 413 JSON 提示）
- 我的待办：`GET /api/orders/todos`
- 库存：`GET /api/stock/page`、`GET /api/stock/movements`、`POST /api/stock/adjust`、`POST /api/stock/rebuild`

## 常见问题

- **首次 SQL 没执行**：初始化脚本只在数据卷为空时运行。彻底重置：`docker compose down -v` 后重新 `up`。
- **端口被占用**：修改 `docker-compose.yml` 的端口映射；本机已有 MySQL/Redis 时建议先停掉或换端口。
- **AI 返回演示数据**：未配置 `LLM_API_KEY` 时属正常降级（mock），配置后重新 `docker compose up -d ai-service` 生效。
- **邮件发不出去**：Compose 默认投递到 MailHog，到 http://localhost:8025 查看；不要把演示 SMTP 配置用于生产。
- **资质文件打不开**：确认 MinIO 已启动。Compose 里后端用 `MINIO_ENDPOINT=http://host.docker.internal:9000` 生成预签名地址，保证浏览器可访问；Linux 主机如需在浏览器打开文件，请把 `host.docker.internal` 加入 `/etc/hosts` 指向 127.0.0.1。
- **前端刷新 404**：Nginx 已配置 SPA 回退；若自行改部署，请保留 `try_files $uri $uri/ /index.html`。
