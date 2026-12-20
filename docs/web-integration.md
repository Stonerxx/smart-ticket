# 前端与后端接口对接说明（SPA · OpenAPI v1）

本文档描述同源轻量 SPA 与后端 REST 接口的对接方式，作为前端（庞乐鸣）与后端（孙铭坤）、AI 与质量（雷凯）之间的接口边界约定。接口契约以 [openapi.yaml](../src/main/webapp/openapi.yaml) 为唯一事实来源，本文档只描述前端如何消费契约，不重复定义契约。

## 1. 运行形态

| 项目 | 约定 |
| --- | --- |
| 部署形态 | 与后端同源，随 `smart-ticket.war` 一起部署，部署在根上下文 `/` |
| 技术栈 | 原生 HTML / CSS / ES Modules，无构建链、无打包步骤 |
| 入口 | `src/main/webapp/index.html` 只保留 `#app` 容器，由 `app/main.js` 渲染 |
| 路由 | hash 路由（`#/tickets/1`），避免 WildFly 为 history 路由配置服务端 fallback |
| 静态资源 | `/app/**`、`/openapi.yaml`、`/swagger-ui/` |
| 跨域 | 不做 CORS 配置，所有请求同源 |

页面刷新任意 `#/xxx` 都由同一个 `index.html` 承载，服务端不需要额外的 rewrite 规则。

## 2. 认证与会话

- 认证方式为服务端 `HttpSession`，浏览器侧只持有 `JSESSIONID` Cookie（HttpOnly）。
- 所有请求统一走 `app/api/client.js` 的 `request()`，固定 `credentials: 'include'`，前端不保存任何 token、密钥或 LLM 凭据。
- 登录成功后后端会更换 Session ID（防会话固定），前端无需感知。
- 启动流程：`main.js` 先调用 `GET /api/auth/me` 恢复会话，再初始化路由；401 视为「未登录」，不是错误。
- 任意非登录接口返回 401 时，`client.js` 派发全局 `auth:expired` 事件，`main.js` 清理用户状态、提示重新登录并跳转 `#/login`。
- 登录接口自身传 `skipAuthEvent`，避免输入错误密码时触发全局跳转。

## 3. 接口对接清单

| 后端接口 | 前端封装（`app/api/endpoints.js`） | 调用位置 |
| --- | --- | --- |
| `POST /api/auth/login` | `api.login` | `views/login.js` |
| `GET /api/auth/me` | `api.me` | `state/session.js`、`main.js` |
| `POST /api/auth/logout` | `api.logout` | `state/session.js`（顶栏「退出」） |
| `POST /api/tickets` | `api.createTicket` | `views/employee.js` |
| `GET /api/tickets?status=` | `api.listTickets` | `views/employee.js`、`views/tickets.js`、`views/admin.js` |
| `GET /api/tickets/{id}` | `api.getTicket` | `views/ticket-detail.js` |
| `POST /api/tickets/{id}/decision` | `api.decideTicket` | `views/ticket-detail.js` |
| `GET /api/tickets/{id}/audit` | `api.getTicketAudit` | `views/ticket-detail.js` |
| `GET /api/notifications` | `api.listNotifications` | `state/session.js`、`views/notifications.js` |
| `POST /api/notifications/{id}/read` | `api.markNotificationRead` | `views/notifications.js` |

页面与路由的对应关系：

| 路由 | 页面 | 可见角色 | 依赖接口 |
| --- | --- | --- | --- |
| `/login` | 登录 | 未登录 | `auth/login`、`auth/me` |
| `/employee` | 员工工作台（提交工单 + 最近 5 条） | EMPLOYEE | `tickets`（POST/GET） |
| `/tickets` | 工单列表（状态筛选） | EMPLOYEE、ADMIN | `tickets?status=` |
| `/tickets/:id` | 工单详情（AI 面板、审批、审计） | EMPLOYEE、ADMIN | `tickets/{id}`、`decision`、`audit` |
| `/admin` | 待审批队列 | ADMIN | `tickets?status=PENDING_APPROVAL` |
| `/notifications` | 通知中心 | EMPLOYEE、ADMIN | `notifications`、`notifications/{id}/read` |

路由守卫行为：未登录访问受保护页面重定向 `#/login`；已登录访问 `#/login` 回到角色首页；角色不符时提示并跳回首页（如员工访问 `#/admin`）。前端守卫只用于体验，真正的权限校验全部由服务端执行。

## 4. 字段与枚举约定

- 用户对象统一为 `UserView`：`id`、`username`、`displayName`、`role`。
- 时间字段（`createdAt`、`updatedAt`、`approval.createdAt`、审计与通知的 `createdAt`）为 ISO-8601 字符串，前端统一按本地时区格式化展示。
- 可空字段：`category`、`priority`、`riskLevel`、`aiModel`、`summary`、`suggestion`、`approval`。AI 降级时这些字段为 `null`，前端展示 `—` 并给出降级说明，不视为错误。
- `TicketSummary` 与 `TicketDetail` 的差异：详情多出 `description`、`summary`、`suggestion`、`approval`；列表接口不返回这些字段。
- 枚举中文标签集中在 `app/constants.js`，与契约一一对应，新增枚举值必须先改契约再改这里。

| 枚举 | 取值 |
| --- | --- |
| `Role` | `EMPLOYEE`、`ADMIN` |
| `TicketStatus` | `SUBMITTED`、`PENDING_APPROVAL`、`APPROVED`、`REJECTED` |
| `Category` | `IT_SUPPORT`、`HR`、`FINANCE`、`ADMINISTRATION`、`OTHER` |
| `Priority` / `RiskLevel` | `LOW`、`MEDIUM`、`HIGH` |
| `AiMode` | `LLM`、`MOCK`、`FALLBACK` |
| `Decision` | `APPROVE`、`REJECT` |
| `AuditAction` | `TICKET_SUBMITTED`、`AI_ASSESSED`、`AI_FALLBACK`、`APPROVED`、`REJECTED` |

## 5. 错误处理约定

后端错误统一为 `{ code, message, fieldErrors }`，前端映射如下：

| HTTP | `code` | 前端表现 |
| --- | --- | --- |
| 400 | `VALIDATION_FAILED` | 按 `fieldErrors` 把提示写到对应输入框下方（提交工单、审批意见） |
| 401 | `UNAUTHENTICATED` | 派发 `auth:expired`：清理状态、提示会话失效、跳转登录页 |
| 401 | `INVALID_CREDENTIALS` | 登录页展示「用户名或密码错误」，不触发全局跳转 |
| 403 | `FORBIDDEN` | Toast 提示无权限（如「只有管理员可以审批工单」） |
| 404 | `TICKET_NOT_FOUND` | 详情页错误态 + 「重试」按钮 |
| 409 | `INVALID_TICKET_STATE` | Toast 提示状态已变化，并自动重新拉取最新工单 |
| 0 | `NETWORK_ERROR` | 提示「无法连接后端服务」，页面保持可操作，不白屏 |

`message` 缺失时由 `client.js` 的 `defaultMessage()` 按状态码兜底，因此后端新增错误码不会导致空提示。所有列表与详情区域都有加载态、空状态和错误态三种展示。

## 6. mock 回退机制

后端仍有 3 个接口未实现（审计、通知列表、通知已读），前端按契约做了自动回退，避免接口缺失导致白屏。

触发条件（二者之一）：

1. 请求携带了 mock 工厂，且响应状态为 `404` 或 `501`；
2. 请求携带了 mock 工厂，且网络不可用（`fetch` 抛错）。

具体行为：

- mock 工厂只在 `endpoints.js` 中为上述 3 个接口配置，其余 7 个接口没有 mock，失败即按真实错误处理。
- 一旦回退，路径记入 `mockedPaths`，可通过 `isMocked(path)` 查询。
- 控制台打印 `[mock] <path> 回退到演示数据（原因：HTTP 404/网络不可用）。后端接口就绪后会自动使用真实数据。`
- 页面在审计时间线、通知中心顶部显示「演示数据（已标注 mock）」提示条。
- 审计 mock 由当前工单的真实状态推导（提交 → AI 评估/降级 → 审批），不是伪造的独立数据；通知 mock 为 3 条固定演示记录。

切换到真实数据的唯一条件是后端实现对应接口并返回 2xx：前端代码无需改动。确认后端就绪并验证通过后，删除 `endpoints.js` 中对应 `mock` 工厂与 `app/mocks/data.js` 即可，`client.js` 与视图层的 `isMocked` 判断可一并清理。

## 7. 与真实后端联调

1. 构建：`mvn clean package`，产物 `target/smart-ticket.war`。
2. 在 WildFly 31 配置 JTA 数据源 `java:jboss/datasources/SmartTicketDS`（本地可用 H2，最终为 PostgreSQL）。
3. 部署 WAR 到根上下文，访问 `http://localhost:8080/`。
4. 用 `employee / employee123` 登录，提交一张工单，确认详情页 `aiMode` 显示正确。
5. 用 `admin / admin123` 登录，在待审批队列处理该工单，填写审批意见。
6. 回到 `employee`，检查状态、通知与审计时间线。
7. 打开浏览器控制台，确认只有审计与通知两个路径出现 `[mock]` 日志，且无未捕获异常。

联调检查清单：

- [ ] 登录、登出、刷新页面后会话保持正常。
- [ ] 员工只能看到自己的工单，管理员能看到全部。
- [ ] 员工提交后状态为 `PENDING_APPROVAL`，管理员可通过或驳回。
- [ ] 非 `PENDING_APPROVAL` 工单不再展示审批按钮，重复审批返回 409。
- [ ] 提交空标题或超长内容时，错误提示落在对应字段下方。
- [ ] 会话过期后任意操作跳转登录页，不出现空白页。
- [ ] `aiMode = FALLBACK` 时 AI 面板显示降级说明而非空白。

## 8. 已知限制

- 使用 hash 路由，URL 带 `#`；如需 history 路由，需要服务端为 SPA 增加 fallback 规则。
- 无前端构建链，因此没有前端单元测试，质量保障依赖后端测试与联调检查清单。
- 顶栏未读数由 `GET /api/notifications` 全量数据计算，后端暂未提供独立未读计数接口；通知量增大后需要评估分页。
- AI 适配实现尚未安装时，所有工单 `aiMode` 固定为 `FALLBACK`、AI 字段为 `null`，详情页按降级态展示。
- 审批决定提交后不可修改（契约与后端一致），前端不做二次编辑入口。

## 9. 变更同步约定

改动接口路径、DTO 字段、枚举值或状态流转时，顺序固定为：先更新 `openapi.yaml` → 再同步后端实现 → 再更新 `app/api/endpoints.js` 与 `app/constants.js` → 最后更新本文档。三者不一致时以 `openapi.yaml` 为准，并在 PR 中说明影响的前端页面。
