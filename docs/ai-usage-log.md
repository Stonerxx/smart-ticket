# AI 使用记录（AI4SE）

本文件记录团队在需求、设计、实现、测试和交付各阶段实际使用 AI 的过程。课程要求每支队伍负责任地使用 AI，指导工作、检查输出并记录决策；本文件是最终提交材料的一部分，不能补写成与实际不符的记录。

## 使用原则

- **人做决定**：AI 可以辅助分析和生成草案，最终范围、架构、接口和提交内容由团队负责。每个提交者必须能解释自己提交的代码和设计理由。
- **先验证再采用**：生成的代码必须经过编译、测试和人工评审；事实性结论、库版本和配置项必须核对官方文档或实际环境。
- **保护秘密和数据**：不向任何模型输入 API Key、密码、真实个人敏感信息或未公开的课程材料；演示和测试只使用虚构工单数据。
- **区分真实与模拟**：在代码、测试和演示中明确区分真实 LLM、mock 和规则降级，不能把 mock 结果描述成真实 LLM 调用。
- **记录重要使用**：需求澄清、架构/设计决策、关键实现、测试设计、文档与演示材料中使用了 AI 的，都记录实际提示摘要、采用/拒绝情况和验证证据。IDE 自动补全等低影响辅助可按团队约定从简。
- **连续维护**：每次相关 PR 由主责人追加记录，雷凯负责审核完整性。

## 记录表

| 日期 | 阶段 | 工具/模型 | 任务与提示摘要 | 采用/拒绝及原因 | 验证与证据 | 决策与后续 | 记录人 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 2026-12-16 | 需求与设计 | DeepSeek Harness（deepseek-flash） | 对照课程作业截图与选题截图，整理精简版 MVP、用户角色、状态流转、非目标、三个成员的分工建议和技术基线。 | 采用为初始草案：符合“一周精简版、实体少、前端简单、四个亮点”的选题方向；不把任何未评审建议标成已定方案。 | 逐条对照两张截图与课程要求；草案写入 `README.md`、`docs/architecture.md`、`docs/team.md`，待三人评审确认。 | 评审通过后由孙铭坤更新为 v1；不同意的条目要在此写明原因和替代决定。 | 孙铭坤 |
| 2026-12-16 | 工程初始化 | DeepSeek Harness（deepseek-flash） | 生成 Maven WAR 项目骨架、健康检查占位端点及单元测试、仓库规范文件与初始化文档草稿。 | 采用为初始骨架：Java 17 + Jakarta EE 10 + WildFly 31/Maven 结构与课程技术栈一致；健康检查仅用于验证构建，不代表业务功能完成。 | 本地运行 `mvn clean package`（包含测试）成功，生成 `target/smart-ticket.war`；检查工作树只包含预期文件；待全员评审。 | 各模块主责人按分工实现并替换/扩展占位内容；在本文件追加自己的 AI 使用记录。 | 孙铭坤 |
| 2026-12-18 | API 契约与文档 | DeepSeek Harness（deepseek-flash） | 根据三人确认的分工和架构基线，生成 OpenAPI 3.0.3 v1 契约（10 个路径）、Swagger UI 静态入口、根上下文部署描述符，并补充架构中的 `approval` 字段、通知已读字段和当前状态。 | 采用为 v1 API 契约草案，待 PR 评审；Swagger UI 使用固定版本 5.36.0，并保留 LICENSE/NOTICE 文件。 | `@apidevtools/swagger-parser` 校验通过；WildFly 31.0.1.Final 部署后 `/api/health`、`/openapi.yaml`、`/swagger-ui/` 均返回 200，无头 Chrome 成功渲染 Swagger UI；`mvn clean package` 通过。 | 合并后作为前后端接口依据；业务接口、真实 LLM 和 Docker/PostgreSQL 仍按分工继续实现与验证。 | 孙铭坤 |
| 2026-12-18 | 后端实现 | DeepSeek Harness（deepseek-flash） | 实现 Session 认证、工单/审批主链路、JPA 实体与持久化配置、AI SPI 契约和事件快照；补充会话 Cookie 安全配置、单元测试与本地 API 冒烟验证。 | 采用为后端第一版：认证和工单主链路可运行；AI Bean 未安装时使用最小 FALLBACK（AI 字段为空），真实 LLM、mock 与完整规则降级留给 AI 工作包。 | `mvn clean test`：14 个测试通过；WildFly 31.0.1.Final + H2 `SmartTicketDS` 部署验证；本地 API 冒烟覆盖登录/登出、角色校验、提交、审批、越权、重复审批、字段校验和非法 JSON；真实 LLM 与 PostgreSQL 仍待验证。 | AI 接口和事件快照已记录到架构文档；后续由 AI、异步、测试、前端和部署工作包继续。 | 孙铭坤 |
| 2026-12-19 | 代码评审修订 | DeepSeek Harness（deepseek-flash） | 根据 PR #9 的 CHANGES_REQUESTED 评审，在 AI 调用前增加角色校验，校验 LLM/MOCK 评估字段完整性，AI 异常日志不再记录原始消息/堆栈，并让审批事件使用已持久化的 approval comment 与 createdAt。 | 采用全部阻塞修复和两项非阻塞建议；审批事件字段 `occurredAt` 调整为 `decidedAt`，并读取 `ApprovalRecord` 的规范化结果。 | 新增回归测试覆盖 403 前不调用 AI、缺失字段在 LLM/MOCK 下回退、日志脱敏、审批事件使用持久化意见/时间；`mvn clean test` 通过。 | 推送同一分支并请求重新评审；真实 LLM 与 PostgreSQL 验证仍由对应工作包继续。 | 孙铭坤 |
| 2026-12-20 | AI 评估设计与实现 | OpenAI Codex（GPT-6） | 根据 Issue #3 和 PR #9 的接口约定，实现 OpenAI 兼容 Provider、mock、结构化输出校验与规则降级。 | 沿用 `AiAssessmentService` 和 `AiAssessment`，由一个 CDI Bean 选择 Provider；使用 Java 17 HttpClient 和 Jakarta JSON-P，默认 mock，超时、缺少配置或返回非法时走规则降级。 | 对照工单模块核对枚举、摘要和建议长度限制及 `aiMode`；补齐 Provider 后编译通过，原有 19 个单元测试通过。 | AI 只提供建议，审批仍由管理员完成；真实调用和降级分别验证。 | 雷凯 |
| 2026-12-20 | AI 测试与文档 | OpenAI Codex（GPT-6） | 生成 HTTP 测试替身和异常路径用例，补充 README、架构说明和独立真实调用测试。 | 采用本地 HTTP 替身验证请求与解析，Parsson 仅用于测试；真实调用单独运行，避免日常构建依赖密钥或消耗额度。 | 本机允许回环监听后，`mvn verify` 通过 43 项测试（新增 24 项），覆盖 HTTP 429、响应超时、非法 JSON、缺字段、枚举和长度边界；WAR 未包含测试依赖或密钥文件。 | 本机 JDK 25 使用 Byte Buddy 兼容参数，部署环境仍需联调。 | 雷凯 |
| 2026-12-20 | 真实 LLM 调用验证 | OpenAI Codex（GPT-6）、同济大学人工智能服务平台（DeepSeek-V4.1-Flash） | 对照平台 Chat Completions 示例排查 HTTP 403，使用 `smart-ticket-v1` 提示词对虚构 VPN 连接失败工单进行分类、风险评估并生成摘要和建议。 | 保留 TLS 校验，仅在测试 JVM 中将同济域名设为直连；以返回 `LLM` 且通过字段校验作为成功依据。 | `LiveAiIT` 通过，分类 IT_SUPPORT、优先级 MEDIUM、风险 LOW，摘要和建议长度分别为 31、47，见[脱敏调用记录](ai-live-evidence.md)。 | 此次验证在外发脱敏修订前完成，建议内容和部署后的工单详情仍需人工核对。 | 雷凯 |
| 2026-12-20 | 代码评审修订 | OpenAI Codex（GPT-6） | 根据评审意见，修正降级关键词误判，补充业务规则测试，并在调用外部模型前对标题和描述脱敏。 | 采用标题优先、故障语境和否定词判断，区分报销申请与报销系统故障；只处理外发副本，保留原文用于本地规则判断。 | 新增 17 项业务规则和 13 项脱敏相关测试，检查 HTTP 替身收到的请求及调用失败后的风险判断；`mvn verify` 通过 73 项测试，未重复调用真实模型。 | 规则仍可能误判或漏识别未标注的个人信息，需结合更多虚构工单复核。 | 雷凯 |
| 2026-12-21 | 异步审计与通知 | OpenAI Codex（GPT-6） | 根据 Issue #4 和后端事件契约，生成审计、通知实体、CDI 异步监听器和三个 REST 接口，补充权限及异步失败测试。 | 审计与通知各用独立事务。按 OpenAPI 限定本人通知，管理员可查全部工单审计；记录固定操作说明，避免复制工单和审批意见中的敏感内容。 | JDK 17 下 `mvn verify` 通过 75 项测试；WildFly 31 + H2 分别验证 mock、缺密钥和连接失败，检查提交、通过、驳回、越权、重复审批和通知已读，见[联调记录](async-verification.md)。 | 权限和失败处理已通过人工评审，修订见下行；PostgreSQL 随容器化联调。 | 雷凯 |
| 2026-12-21 | 代码评审修订 | OpenAI Codex（GPT-6） | 根据对 Issue #4 的评审，移除审计和通知接口的前端自动 mock 回退，避免隐藏真实请求错误。 | 保留后端 AI 的 MOCK 模式和异步失败仅记日志的处理。列表加载失败时提示重试，已读请求失败时保留未读状态。 | JDK 17 下 `mvn verify` 通过 75 项测试。Chromium 模拟 404、501 和网络中断，验证错误提示、重试与已读操作，见[联调记录](async-verification.md)。 | 本次涉及前端 API 封装和视图，合并前同步前端负责人；PostgreSQL 随容器化验证。 | 雷凯 |
| 2026-12-21 | 测试与验证 | OpenAI Codex（GPT-6） | 对照 Issue #5 和团队分工，配置 REST Assured 与 Failsafe，补充跨模块用例，复核会话、权限、输入边界及 AI 降级。 | 把 API 测试放入独立的 `api-it` Profile，复用 #4 的审计与通知场景；各模块负责人维护本人单测，真实模型测试独立执行。 | 无 `.env` 的副本执行 `mvn clean verify` 通过 77 项；WildFly 31 + H2 在 MOCK 和缺密钥 FALLBACK 下各通过 6 项 API 测试，服务不可达时构建失败，见[测试说明](testing.md)。 | 复核通过，认可权限与异常路径覆盖、异步断言及测试隔离，无需修改。PostgreSQL 和重启持久化随 #7 验证。 | 雷凯 |
| 2026-12-21 | 前端文案润色与徽标修复 | DeepSeek Harness（deepseek-flash） | 审查登录页、员工工作台、工单列表与详情、审批队列和通知中心的界面文案，删除重复说明、技术实现措辞和课程标签；定位无未读通知时红点仍显示旧数字的问题。 | 采用：保留 AI 辅助/人工复核提示及操作、状态和错误提示，精简冗余文案。未读徽标改为 `[hidden]` 强制隐藏，并在计数归零时清空文本。 | `mvn clean verify` 通过；WildFly + Chromium（Playwright）验证无未读时徽标 `display:none`，收到通知显示 1，标记已读后隐藏且文本为空，页面无未捕获异常。 | 已合并为 `e1db11a`；未增加跨会话实时推送，红点刷新仍依赖登录、进入通知中心及当前页面内的状态更新。 | 孙铭坤 |
| 2026-12-21 | 前端实现 | Trae（GLM-5.3-Flash） | 对照 `openapi.yaml` v1 契约与 PR #9 后端实现，生成无构建链 SPA 骨架：hash 路由与角色守卫、Session 会话管理、员工提交/工单列表/详情、管理员审批队列、通知中心，以及 400/401/403/404/409 错误契约映射与加载/空/错误态；并为当时尚未实现的审计/通知接口设计 404/501 自动回退 mock，页面显式标注演示数据。 | 采用整体骨架与模块划分；mock 回退收敛到 3 个当时未实现的接口并打印 `[mock]` 日志；AI 面板固定"AI 辅助，需人工复核"提示，`FALLBACK` 时展示降级空态而非报错；API key 与 LLM 调用一律不进前端。 | 16 个 ES Module 语法检查通过；静态预览验证登录页无未捕获控制台错误；后端合并后经 WildFly 联调走通员工提交 → 管理员审批 → 审计/通知完整链路；前端与接口的对接约定沉淀为 `docs/web-integration.md`。 | hash 路由规避 WildFly SPA fallback 服务端配置；前端自动回退随后端接口就绪按 #4 评审意见调整（见上表 2026-12-21 记录），避免掩盖真实请求错误；会话与密钥只存服务端。 | 庞乐鸣 |
| 2026-12-22 | 真实 LLM 脱敏后复测 | DeepSeek Harness（deepseek-flash） | 用户提供本机 `.env` 密钥后，将 `SMARTTICKET_AI_PROVIDER` 从 `mock` 调整为 `openai-compatible`，复核脱敏修订后的真实调用，并确认 WildFly 进程环境注入方式。 | 采用：`LiveAiIT` 直接读取 `.env`；WAR 不读取 `.env`，应把 `SMARTTICKET_AI_*` 注入 WildFly 启动环境。密钥未写入仓库或日志。 | `LiveAiIT` 通过：`mode=LLM`，category=IT_SUPPORT、priority=MEDIUM、risk=LOW，summaryLength=51、suggestionLength=105；WildFly `/api/tickets` 返回 `aiMode=LLM`、`aiModel=DeepSeek-V4.1-Flash`，约 1.7 秒；`server.log` 未发现 key。 | 记录于 `docs/ai-live-evidence.md`；后续真实模型配置须先导出环境变量再启动 WildFly。 | 孙铭坤 |
| 2026-12-22 | 容器化实现 | Trae（GLM-5.3-Flash） | 按容器化工作包目标生成 Dockerfile（多阶段：容器内 Maven 打包并拉取 PostgreSQL JDBC 驱动 → WildFly 31 运行时）、compose.yaml（postgres:16 + 命名卷 + 双健康检查）、entrypoint.sh（启动时渲染 CLI 模板注册数据源后再部署 WAR）、H2/PostgreSQL 数据源脚本、`.dockerignore` 与 README 部署说明。 | 采用"先数据源、后部署 WAR"时序（JPA 建表依赖数据源就绪）；实测修正生成稿三处：官方镜像无 microdnf，改用镜像自带 curl；容器版 jboss-cli 不支持 `--embed-server`，改后台启动 + `--connect`；构建期 root 属主的 WAR 无法被 jboss 用户部署，改放 extra/ 目录启动时复制。 | macOS arm64（Docker Desktop 4.103）干净构建通过；`docker compose up --build` 双服务 healthy；员工提交 → 管理员审批 → 审计/通知返回 201/200/403/409 符合契约；`down` + `up`（保留命名卷）重启后工单与通知原样保留；AI 默认 mock，离线可演示。 | 两种环境共用 JNDI `SmartTicketDS`，应用代码与 persistence.xml 零改动；口令与 AI key 只经环境变量注入进程，`.env` 不入库；PostgreSQL 链路（含重启持久化）首次完整验证，此前仅 H2。 | 庞乐鸣 |
| 2026-12-22 | 容器化评审与 Compose 验证 | DeepSeek Harness（deepseek-flash） | 复核 Dockerfile、compose.yaml、entrypoint 与数据源脚本，定位数据源测试操作名和 H2 持久化说明问题；修正后再审并在本机执行 Docker Compose 验收。 | 采用修正后的 `test-connection-in-pool`、PostgreSQL 环境变量白名单、临时 CLI 文件清理和更正后的 README；评审中未输出 `.env` 密钥。 | H2 CLI exit=0，连接测试为 true；`mvn clean verify` 77 项通过；Docker 29.10.2 镜像构建成功，app/postgres healthy；员工提交/管理员审批/审计/通知/权限检查正常；`down`/`up` 和 restart 后数据保留；测试容器与卷已清理。 | Docker Hub 直连超时，拉取镜像时使用镜像站并在本地打标签；干净网络需配置镜像或代理。 | 孙铭坤 |
| 2026-12-22 | 代码评审修订 | Trae（GLM-5.3-Flash） | 根据 PR #16 评审（孙铭坤）：CLI 末行操作名 `test-connection-in-datasource` 在 WildFly 31 不存在，`set -e` 下 entrypoint 失败、WAR 不部署；README 把内存 H2 误写成重启保留；postgres 服务经 `env_file` 一并拿到 AI 密钥；entrypoint 未清理含口令的临时 CLI 文件；两处注释仍写 embed-server。 | 全部采纳：操作名改为评审查证的 `test-connection-in-pool`（阻塞项）；README 如实改为内存库行为；postgres 改 `environment:` 白名单只传 `POSTGRES_*`；CLI 执行成功后删除临时文件；同步两处注释；README 补口令仅限字母数字的说明。 | 重建容器 10 秒内 healthy，entrypoint 日志确认数据源注册与 WAR 部署成功；`docker exec` 确认 postgres 容器无 AI 变量、app 容器 /tmp 无残留 CLI 文件；完整链路回归（登录/提交/审批/审计/通知）全部通过，无回归。 | 评审在本机 WildFly 直跑脚本即复现了容器内会发生的同一错误；后续 CI 落地后由流水线自动重复该回归路径。 | 庞乐鸣 |
| 2026-12-22 | 交付文档撰写 | DeepSeek Harness（deepseek-flash） | 依据完整作业说明撰写英文最终报告草稿、整理 UI 截图、按阶段整理 AI4SE 记录与 git show 证据；对未确认信息按用户要求保留占位符。 | 采用：按作业要求的报告顺序和阶段证据组织材料；未确认的团队信息、最终打包提交等未虚构。 | `docs/report/SmartTicket_Final_Report.md`、7 张 UI 截图、`docs/ai4se-evidence/`、`mvn clean verify` 77 项通过、Docker Compose 验收结果；PR #14。 | 待团队提供学号/邮箱/电话/英文姓名，并完成最终 PDF/PPT/打包。 | 孙铭坤 |
| 2026-12-22 | 最终演示与交付材料 | DeepSeek Harness（deepseek-flash） | 根据最终报告生成英文 19 页演示（15 页正文 + 4 页备份）及讲稿，核对数字、截图与页面；补入团队学号/联系方式、更新 README 与证据索引，并制作源码/文档分包 ZIP。 | 采用：报告和演示的每个数字对应测试/运行记录；不把未记录的 AI 使用写成事实；提交包保留密钥与本地 `.env` 隔离。 | `docs/report/SmartTicket_Final_Report.pdf`（29 页）与 Markdown 源文件；`SmartTicket_Final_Presentation.pptx` / `.pdf`（19 页）及讲稿；`mvn clean verify` 77 项；release tag `v1.0.0`。 | 最终合并/审阅由团队完成；提交前仍需用 Canvas 上传 ZIP。 | 孙铭坤 |

## 后续必须补齐的记录

以下阶段在发生时继续追加记录，不能只写“使用 AI 完成”：

- **需求/设计**：LLM Provider 选择、API 契约、实体/状态模型、UI 流程的关键提示和人工修订。
- **实现**：AI 代码生成、重构和排错中实际使用的内容；尤其记录对生成代码的测试和拒绝原因。
- **测试**：AI 辅助产生的测试用例、边界条件和人工补充的断言；记录覆盖了哪些失败路径。
- **交付**：AI 辅助生成的 README、部署说明、演示脚本和幻灯片内容；核对事实后再写入最终材料。
- **真实 LLM 调用验证**：记录 Provider、模型名、调用日期、输入数据是否虚构、输出验证结果和演示截图/日志位置，不记录 API Key。

## 记录模板

```text
日期：
阶段：需求 / 设计 / 实现 / 测试 / 交付
工具/模型：
提示摘要：
输出采用/拒绝：
人工验证方式与证据：
形成的决策与负责人：
记录人：
```

相关验证记录：[真实模型调用](ai-live-evidence.md)、[异步审计与通知](async-verification.md)。
