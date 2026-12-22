# 架构基线（v1.1）

> 状态：v1.1 实现基线；核心功能、AI、异步审计/通知、SPA、测试与容器化均已实现（2026-12-22）
> 更新日期：2026-12-22
> 主责：孙铭坤

本文档记录 SmartTicket 的技术基线、模块边界和接口约定。若实现阶段需要偏离，先更新本文档并通知全员，再合并代码。

## 1. 目标与约束

- 交付一个一周内可演示、可测试、可解释的多层 Jakarta EE Web 应用：客户端界面、服务端组件和数据存储三层齐全。
- 顶层只部署一个 WAR；MVP 不拆微服务，不引入 JTA 分布式事务、JMS 或复杂可观测性，把时间花在核心流程和四个必选亮点上。
- 业务规则保持少而清晰：AI 给出辅助结果，管理员做最终决定；AI 不可用时系统仍可继续流转。
- 所有外部依赖（LLM、PostgreSQL）都通过环境变量配置；本地或离线演示必须可以退回 mock/降级路径。
- 所有新增能力都要有可验证证据：测试、日志、文档或演示步骤；未验证的功能不能标成已完成。

## 2. 系统结构

```text
客户端：同源 SPA（原生 HTML / CSS / ES Modules）
  员工端：提交工单、我的工单、AI 评估、通知
  管理端：待审批队列、工单详情、通过/驳回、审计时间线
        │ JSON over REST + Session Cookie
        ▼
WildFly 31 / Jakarta EE 10 / smart-ticket.war
  JAX-RS Resources
        │
        ▼
  CDI Services（认证、工单、审批、AI 评估编排）
        ├── JPA Repositories ────────────────────────────┐
        ├── AiAssessmentService                          │
        │       └── AiProvider → LLM / mock              │
        │               └── 超时、缺配置或非法输出 → 规则降级
        └── CDI Event.fireAsync                          │
                └── 审计监听器 / 通知监听器 ─────────────┤
                                                         ▼
                                      JTA DataSource（SmartTicketDS）
                                                         │
                                                         ▼
                           PostgreSQL 16（最终环境）/ H2（本地开发与测试）
```

说明：AI 评估在提交工单时同步编排，审计和通知在状态变化后异步写入；真实 Provider 调用只发生在服务端。

## 3. 目标模块与包结构

| 路径 | 内容 | 主责 | 当前状态 |
| --- | --- | --- | --- |
| `com.cst3492.ticket.ApiApplication` | JAX-RS 入口，统一前缀 `/api` | 孙铭坤 | 已创建 |
| `com.cst3492.ticket.health` | `GET /api/health` 健康检查 | 孙铭坤 | 已实现 |
| `com.cst3492.ticket.common` | 统一错误响应、异常映射、通用配置/工具 | 孙铭坤 | 已实现 |
| `com.cst3492.ticket.auth` | User、登录/登出、会话过滤器、种子账号 | 孙铭坤 | 已实现 |
| `com.cst3492.ticket.ticket` | Ticket、ApprovalRecord、服务、状态流转、REST 资源、DTO | 孙铭坤 | 已实现（审计/通知查询不在本包） |
| `com.cst3492.ticket.ai` | `AiAssessmentService` 契约；Provider/mock/真实调用/解析/降级实现 | 雷凯 | 已实现，真实服务验证见 AI 使用记录 |
| `com.cst3492.ticket.audit` | AuditLog、异步审计监听器、审计查询 | 雷凯 | 已实现 |
| `com.cst3492.ticket.notification` | Notification、异步通知监听器、通知查询 | 雷凯 | 已实现 |
| `src/main/webapp/**` | SPA 页面、样式和脚本 | 庞乐鸣 | 已实现（原生 ES Modules SPA） |
| `src/main/webapp/{openapi.yaml,swagger-ui/**}` | v1 API 契约与 Swagger UI 静态资源 | 孙铭坤 | 已创建 |
| `src/main/webapp/WEB-INF/jboss-web.xml` | 根上下文部署描述符（`/`） | 庞乐鸣 | 已创建（Day 1） |
| `src/main/webapp/WEB-INF/web.xml` | Session Cookie、超时和跟踪模式配置 | 孙铭坤 | 已创建 |
| `src/test/java/**` | 单元测试与 API 集成测试 | 全员，雷凯统筹 | 单元测试和跨模块 API 测试已在本地 H2 环境验证 |
| `Dockerfile`、`compose.yaml`、部署脚本 | 容器化和本地演示环境 | 庞乐鸣 | 已实现并在 Docker Compose + PostgreSQL 16 中验证 |
| `src/main/resources/META-INF/persistence.xml` | JPA 持久化单元与数据源配置 | 孙铭坤 | 已创建 |

不新增独立 Maven 子模块；通过包边界和小范围评审控制耦合。HTTP 资源只做参数绑定、权限入口和响应映射，业务规则放在 CDI 服务中，JPA 查询放在 Repository 中。

AI 集成契约与最小降级：`com.cst3492.ticket.ai.AiAssessmentService#assess(title, description)` 返回 `AiAssessment`，AI 工作包提供实现 Bean。当前 `TicketService` 在实现未安装、抛异常或返回空结果时使用最小 `FALLBACK` 继续流转；调用 AI 前会先校验 EMPLOYEE 角色，LLM/MOCK 结果缺少分类、优先级、风险等级或摘要/建议为空时也按失败处理。最小降级的 AI 字段可为空，DefaultAiAssessmentService 在 Provider 失败时返回完整规则结果。

## 4. 领域模型

| 实体 | 关键字段 | 说明 |
| --- | --- | --- |
| `User` | id、username（唯一）、passwordHash、displayName、role、createdAt | 演示账号；密码以加盐哈希保存，不存明文 |
| `Ticket` | id、title、description、status、category、priority、riskLevel、summary、suggestion、aiMode、aiModel、submittedBy、createdAt、updatedAt、version | AI 结果内嵌在工单中，MVP 不单独建评估实体 |
| `ApprovalRecord` | id、ticket、reviewer、decision、comment、createdAt | 管理员每次最终决定的记录；MVP 中一张工单只有一次决定 |
| `AuditLog` | id、ticket、actor、action、detail、createdAt | 提交、AI 评估/降级、通过、驳回等审计事件 |
| `Notification` | id、recipient、ticket、message、read、createdAt | 站内通知，MVP 不发送邮件或短信 |

枚举约定：

```text
Role: EMPLOYEE | ADMIN
TicketStatus: SUBMITTED | PENDING_APPROVAL | APPROVED | REJECTED
Category: IT_SUPPORT | HR | FINANCE | ADMINISTRATION | OTHER
Priority: LOW | MEDIUM | HIGH
RiskLevel: LOW | MEDIUM | HIGH
AiMode: LLM | MOCK | FALLBACK
Decision: APPROVE | REJECT
```

Ticket 使用 `version` 支持乐观锁，避免两个管理员同时审批同一张工单时互相覆盖。工单的 AI 字段允许为空（例如系统降级且只产生部分结果时），但 `aiMode`、`status`、`submittedBy` 必须有值。

## 5. 状态、权限与业务规则

### 5.1 生命周期

```text
SUBMITTED
    │ AI 评估完成（LLM、MOCK 或 FALLBACK）
    ▼
PENDING_APPROVAL ──APPROVE──▶ APPROVED
    └─────────────REJECT───▶ REJECTED
```

- 只有 `EMPLOYEE` 可以提交工单；提交后系统同步生成 AI 评估结果，工单进入 `PENDING_APPROVAL`。
- AI 评估失败、超时或未配置密钥时使用规则降级，工单仍进入 `PENDING_APPROVAL`，并在 `aiMode` 中标记 `FALLBACK`；不得因为 AI 失败把工单留在不可操作状态。
- 只有 `ADMIN` 可以对 `PENDING_APPROVAL` 工单执行一次 `APPROVE` 或 `REJECT`，同时写入一条 `ApprovalRecord` 和意见。
- 对已决定工单再次审批、对非 `PENDING_APPROVAL` 工单审批，均返回 `409 Conflict`，不覆盖原决定。
- 员工仅可查看自己的工单及其审计，管理员可查看全部工单及审计。审计由监听器写入。所有角色只能查询和标记本人的通知。后端必须做角色和所有权校验，不能只依赖前端隐藏按钮。
- 被驳回的工单在本 MVP 中不可重提；撤回、重开和关闭流程不在范围内。

### 5.2 校验与错误

- 工单标题非空，最长 120 个字符；描述非空，最长 4000 个字符；审批意见最长 1000 个字符。
- 请求 DTO 使用 Jakarta Bean Validation；校验失败统一返回 `400`，字段错误放入 `fieldErrors`。
- 未登录返回 `401`；权限不足返回 `403`；资源不存在或不属于当前员工时返回 `404`；非法状态流转返回 `409`。
- 错误响应建议结构：

```json
{
  "code": "INVALID_TICKET_STATE",
  "message": "只有待审批工单可以审批",
  "fieldErrors": {}
}
```

错误码由实现和测试共同维护；改错误码时同步更新 OpenAPI 和 API 测试。

### 5.3 审计与通知

- 提交成功后发布事件，生成 `TICKET_SUBMITTED` 和 `AI_ASSESSED`/`AI_FALLBACK` 审计记录；异步通知所有管理员有新工单待审批。
- 审批成功后发布事件，生成 `APPROVED` 或 `REJECTED` 审计记录；异步通知工单提交者审批结果。
- 事件只携带标量快照：ticketId、actorId、action、title、decision 等，不传递懒加载 JPA 实体。
- 已定义的事件类型：`TicketSubmittedEvent(ticketId, actorId, title, aiMode, aiModel, occurredAt)` 和 `TicketDecidedEvent(ticketId, actorId, submitterId, title, decision, comment, decidedAt)`，位于 `ticket.event`。`TicketService` 在事务提交后通过 CDI `fireAsync` 发布；审批事件的 `comment` 和 `decidedAt` 取自持久化的 `ApprovalRecord`（空白意见统一为 `null`）。
- 监听器使用 CDI `@ObservesAsync` 独立处理审计和通知；监听器异常写入服务端日志，不回滚已经完成的工单/审批主流程。MVP 不做失败重试队列。
- 两个监听器分别使用独立事务，按事件中的用户和工单 ID 在事务内取得关联对象。提交与 AI 记录同一事务写入，按事件时间、主键升序展示。通知按时间、主键降序展示，已读操作幂等。异步处理完成前查询可能暂时缺少新记录。

## 6. REST API 契约（v1）

统一前缀 `/api`，请求和响应使用 JSON；登录后使用同源 `HttpSession`，前端 `fetch` 不需要跨域配置。路径和字段以本节和 OpenAPI 文档为准。

| 方法 | 路径 | 权限 | 请求/说明 | 成功响应 |
| --- | --- | --- | --- | --- |
| POST | `/auth/login` | 公开 | `{ "username", "password" }` | `200` 当前用户并设置会话 Cookie；失败 `401` |
| POST | `/auth/logout` | 已登录 | 清除会话 | `204` |
| GET | `/auth/me` | 已登录 | 当前用户 | `200` 用户信息 |
| GET | `/health` | 公开 | 进程健康检查 | `200 { "status": "UP", "service": "smart-ticket" }` |
| POST | `/tickets` | 员工 | `{ "title", "description" }` | `201` 工单详情（含 AI 结果） |
| GET | `/tickets?status=` | 员工/管理员 | 员工仅见自己的；管理员可筛选状态 | `200` 工单摘要列表 |
| GET | `/tickets/{id}` | 本人/管理员 | 工单详情 | `200` 工单详情 |
| POST | `/tickets/{id}/decision` | 管理员 | `{ "decision": "APPROVE" 或 "REJECT", "comment": "..." }` | `200` 更新后的工单 |
| GET | `/tickets/{id}/audit` | 本人/管理员 | 工单审计时间线 | `200` 审计列表 |
| GET | `/notifications` | 已登录 | 当前用户通知 | `200` 通知列表 |
| POST | `/notifications/{id}/read` | 通知所有者 | 标记已读 | `204` |

主要 DTO：

```text
TicketCreateRequest { title, description }
TicketDecisionRequest { decision, comment }
UserView { id, username, displayName, role }
TicketDetail {
  id, title, description, status, category, priority, riskLevel,
  summary, suggestion, aiMode, aiModel,
  submittedBy, createdAt, updatedAt, approval
}
```

访问 `/api` 下除 `/auth/login` 和 `/health` 之外的接口必须已登录。登录接口和健康检查之外，不提供匿名访问。

### API 文档

- 已创建 OpenAPI 3.0.3 的 v1 契约 `src/main/webapp/openapi.yaml`（版本 1.0.0）和静态 Swagger UI `src/main/webapp/swagger-ui/`；部署后分别通过 `/openapi.yaml` 和 `/swagger-ui/` 访问。
- 应用通过 `WEB-INF/jboss-web.xml` 固定部署在根上下文 `/`，因此 OpenAPI 的 `servers.url: /` 与 `/api/...` 接口路径一致。
- MVP 采用仓库内维护的 OpenAPI YAML，避免依赖 WildFly 默认配置中未启用的 MicroProfile OpenAPI 子系统；实现代码变化时必须在同一个 PR 中同步更新文档。若后续启用自动生成，必须先验证生成结果与静态文档一致。
- Swagger UI 加载 v1 契约并覆盖所有 MVP 接口；提交工单、审批、错误响应和登录均提供请求/响应示例。接口实现后还需用真实响应核对示例与错误码。

## 7. AI 集成设计

### 7.1 调用流程

1. 员工提交工单后，工单服务调用 `AiAssessmentService.assess(title, description)`。
2. 服务根据 `SMARTTICKET_AI_PROVIDER` 选择 Provider：`mock` 为本地确定性 mock；`openai-compatible` 为真实 LLM HTTP 调用。
3. 真实调用设置连接/读取超时。构造请求前，`TicketRedactor` 分别处理标题和描述的副本，遮盖常见邮箱、长号码、IPv4、带标签的个人信息和凭据。凭据可能包含空格，命中后可遮盖至行尾。只将处理后的两个字段作为用户数据发送，要求模型输出约定结构的 JSON。
4. 解析并校验输出：分类、优先级、风险等级必须属于枚举；摘要和建议不能超长或为空。校验失败视为调用失败。
5. Provider 调用失败、超时、配置缺失或输出非法时，使用确定性规则降级，返回 `aiMode = FALLBACK`；`mock` 模式返回 `aiMode = MOCK`；真实成功返回 `LLM`。
   - 降级使用本地原文，标题能分类时优先使用标题，否则参考描述。单个字段内先判断登录或系统故障，再依次匹配财务、人事、IT、行政，无法匹配时返回 OTHER。
   - 优先级和风险综合两个字段，过滤“非紧急”“未发生泄露”等常见表达；中断或紧急提升优先级，密码、权限或泄露等提升风险。规则不能穷尽否定和多意图表达。
6. 工单服务保存结果并进入 `PENDING_APPROVAL`。AI 结果只是建议，管理员界面必须同时显示“AI 辅助，需人工复核”的提示和 `aiMode`。

当前后端通过 CDI `Instance<AiAssessmentService>` 查找实现：未安装、调用异常或返回空结果时使用最小 `FALLBACK`，因此工单流程不会被 AI 模块阻塞。已接入 OpenAI 兼容接口，模型输出必须为单个 JSON 对象。

### 7.2 输出结构

```json
{
  "category": "IT_SUPPORT",
  "priority": "MEDIUM",
  "riskLevel": "LOW",
  "summary": "一句话摘要",
  "suggestion": "可执行的处理建议"
}
```

摘要和建议的长度上限分别为 200 和 500（Java String.length）。不要求模型输出思维过程，只接受结构化结果；多余字段忽略，缺失或非法字段触发降级。

### 7.3 配置与安全

环境变量约定见 [`.env.example`](../.env.example)：

```text
SMARTTICKET_AI_PROVIDER=mock | openai-compatible
SMARTTICKET_AI_BASE_URL
SMARTTICKET_AI_API_KEY
SMARTTICKET_AI_MODEL
SMARTTICKET_AI_TIMEOUT_SECONDS
```

- 默认 `mock` 保证克隆仓库后无网络也能跑通流程；演示真实集成时使用真实 Provider 和可用密钥。真实 LLM 调用证据需要单独留存，不能只用 mock 证明已集成 LLM。
- API Key 仅通过环境变量或本地 `.env` 注入，不能出现在前端、日志、Git 历史或测试报告中。
- 提示词必须明确“只输出 JSON”“不要复述敏感信息”，并记录模型/提示词版本与人工验证结果到 [AI 使用记录](ai-usage-log.md)。
- 规则脱敏可能漏掉无标签姓名、变形凭据等自由文本，也可能遮盖部分业务内容。演示和测试只使用虚构工单；不能向外部模型发送的工单应使用离线 mock。

## 8. 数据存储与配置

- JPA 3.1 持久化，JTA 数据源 JNDI 名暂定 `java:jboss/datasources/SmartTicketDS`。
- 本地开发和测试使用 H2；最终 Compose 环境使用 PostgreSQL 16。两种环境使用同一套实体和业务代码，数据源通过 WildFly 配置切换。
- MVP 不引入 Flyway/Liquibase，schema 由 JPA 生成；开发环境可以重建 schema，演示环境使用独立的数据库卷和稳定的初始化数据。
- 启动时创建演示账号（员工和管理员各至少一个）及少量示例工单；种子账号仅用于演示，密码哈希保存。实现后，演示凭据只写在本地开发说明中，不提交真实密码。
- 配置项约定：

| 变量 | 用途 |
| --- | --- |
| `SMARTTICKET_AI_PROVIDER` | `mock` 或 `openai-compatible` |
| `SMARTTICKET_AI_BASE_URL` | OpenAI 兼容接口地址，不含真实密钥 |
| `SMARTTICKET_AI_API_KEY` | 真实 LLM 密钥，仅通过环境注入 |
| `SMARTTICKET_AI_MODEL` | 模型名 |
| `SMARTTICKET_AI_TIMEOUT_SECONDS` | 外部调用超时时间，默认 15 秒 |
| `POSTGRES_DB`、`POSTGRES_USER`、`POSTGRES_PASSWORD` | Docker Compose 中的 PostgreSQL 参数 |

## 9. 部署设计

- 应用打包为 `target/smart-ticket.war`，部署到 WildFly 31（Java 17）。
- 目标 `Dockerfile` 使用多阶段构建：Maven 构建 WAR，运行镜像只带 WildFly 运行时、WAR、PostgreSQL JDBC 驱动和数据源配置。具体基础镜像标签由庞乐鸣在 D1 验证后固定，不把未验证的镜像写成完成。
- `compose.yaml` 包含应用和 PostgreSQL 两个服务；PostgreSQL 使用命名卷，数据库数据不随容器重建丢失；应用和数据库分别有健康检查，应用等待数据库可用后再对外提供服务。
- `.env` 提供演示环境参数，不提交真实密码和 LLM Key；缺失真实 LLM 配置时应用仍能以 mock/降级路径启动。
- 验收命令目标是 `docker compose up --build`；在干净机器上完成一次员工提交 → AI 评估（真实或降级）→ 管理员审批 → 审计/通知的演示流程。

## 10. 测试策略

| 层次 | 工具/方式 | 重点 |
| --- | --- | --- |
| 单元测试 | JUnit 5 + Mockito | 状态机、权限判断、请求校验、AI 输出解析/降级、规则分类 |
| API 集成测试 | JUnit 5 + REST Assured，针对已部署的测试实例 | 登录/会话、提交工单、管理员审批、越权、非法状态、审计/通知查询 |
| 容器冒烟测试 | Docker Compose 启动后执行 API/演示脚本 | 应用与 PostgreSQL 连接、健康检查、持久卷、mock/真实 AI 切换 |
| 演示回归 | 手工脚本 + 自动化测试结果 | 员工和管理员完整故事线、异常提示、审计可追溯 |

测试归属：每个模块主责人补本模块测试；雷凯搭建测试基础设施、定义 API 测试用例并评审质量。测试不能只覆盖正常路径，至少覆盖：未登录、员工访问他人资源、重复审批、驳回/通过后的状态、AI 超时/非法 JSON/缺字段、空标题/超长输入。`mvn test` 应可运行单元测试；集成测试的运行方式在 D1 确定并写入 README，不能依赖未提交的本地配置。

当前认证和工单模块已有单元测试（密码哈希、登录校验、角色/状态策略、AI 降级和事件发布），并通过本地 API 冒烟验证（登录、提交、审批、越权、重复审批、校验和非法 JSON）；跨模块 API 集成测试使用 `mvn -Papi-it verify` 对已部署实例执行，见[测试说明](testing.md)。

## 11. 风险与待验证事项

| 风险/待验证项 | 影响 | 应对 | 负责人与时间 |
| --- | --- | --- | --- |
| WildFly 31 的 H2/PostgreSQL 数据源、JDBC 驱动和部署配置 | 阻塞服务启动和持久化 | 已验证 WildFly 31.0.1.Final + Java 17 部署、根上下文、健康检查、Swagger UI 和 H2 `SmartTicketDS`；Docker Compose + PostgreSQL 16 已验证，见 `docs/container-verification.md` | 孙铭坤、庞乐鸣 |
| 真实 LLM 的 Provider、密钥、网络可用性 | 无法演示真实 LLM 路径 | 已确认可用 Provider/密钥；保留 mock 和 FALLBACK 作为离线路径；脱敏修订后的真实调用复测见 `docs/ai-live-evidence.md` | 雷凯 |
| 团队机器缺少 Docker/Compose 环境 | 无法验证容器化亮点 | 已在本机 Docker Engine 29.10.2 验证 Compose + PostgreSQL 16；Docker Hub 不可达时可配置代理或镜像源 | 庞乐鸣 |
| OpenAPI 文档与代码漂移 | 文档不可信，影响 API 文档亮点 | 同一 PR 更新文档；评审清单包含接口检查；不依赖默认未启用的服务端 OpenAPI 子系统 | 孙铭坤，全程 |
| 范围膨胀（多级审批、复杂前端、额外中间件） | 挤压核心流程和测试时间 | 以 README 的 MVP 为准；D5 功能冻结，新需求进入“以后再做” | 孙铭坤，全程 |
| AI 生成的代码/测试理解不足 | 无法解释或隐藏错误 | 提交者逐段理解、补测试；AI 使用记录写明验证方式；PR 评审抽查 | 全员，全程 |

## 12. 参考

- [WildFly 31 is released](https://www.wildfly.org/news/2024/01/25/WildFly-31-is-released/)：WildFly 31 是 Jakarta EE 10 兼容实现，推荐 Java SE 17；MicroProfile OpenAPI 不在默认/Full 配置中，只在 MicroProfile 配置或显式启用后提供。
- [WildFly 31 Admin Guide](https://docs.wildfly.org/31/Admin_Guide.html)：数据源、会话/事务和子系统配置参考。
