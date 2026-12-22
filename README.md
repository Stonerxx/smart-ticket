# SmartTicket

**AI 辅助的智能工单/审批协同平台（精简版）**

CST3492 Java Enterprise Application Development · 2026–2027 学年第一学期 · Assignment B（Final Project）

## 项目简介

SmartTicket 面向企业内部的轻量申请场景：员工提交工单，系统通过 AI 完成分类、摘要、处理建议和风险提示，管理员结合 AI 结果进行人工审批；工单状态变化后，通过 CDI 异步事件写入审计日志和站内通知。

项目采用单 WAR 部署的三层 Web 架构：同源浏览器单页应用、Jakarta EE 服务端和关系型数据库。MVP 不拆微服务，优先保证核心流程闭环、可测试、可演示。

```text
浏览器 SPA（原生 HTML / CSS / ES Modules）
        │ 同源 REST + Session
        ▼
WildFly 31 · smart-ticket.war
  JAX-RS → CDI Service → JPA
                ├─ AI 适配层 → OpenAI 兼容 LLM（失败时可降级）
                └─ CDI 异步事件 → 审计日志 / 站内通知
        │
        ▼
PostgreSQL（本地开发/测试可使用 H2）
```

## 一周 MVP 范围

本期要做：

- 员工和管理员两类角色使用演示账号登录。
- 员工提交工单（标题、描述），查看自己的工单列表、详情和 AI 评估结果。
- 工单提交时同步生成分类、优先级、风险等级、摘要和处理建议；真实 LLM 不可用时自动降级，不阻塞主流程。
- 管理员查看待审批工单，执行通过或驳回并填写审批意见；只有 `PENDING_APPROVAL` 状态可以审批。
- 审批动作通过 CDI 异步事件写入审计日志，并生成站内通知。
- REST API 文档、自动化测试、Docker Compose 环境以及 AI4SE 使用记录。

本期不做：多级审批、附件上传、撤回/重提、组织架构同步、邮件/短信、微服务拆分、JTA 分布式事务、JMS、复杂可观测性。范围变更需要先更新本文档和 [架构基线](docs/architecture.md)。

状态流转：

```text
SUBMITTED
    │ AI 评估完成（真实模型、mock 或降级结果）
    ▼
PENDING_APPROVAL ──APPROVE──▶ APPROVED
    └─────────────REJECT───▶ REJECTED
```

AI 调用超时、未配置密钥或返回内容非法时，系统使用可预测的规则结果继续流转，并在工单中记录 `aiMode = FALLBACK`。AI 结果仅作辅助，最终决定必须由管理员人工完成。

## 工程亮点

课程要求从给定的工程亮点中至少选择三项。本项目基线选择以下四项，另将 CI/CD 作为冲刺项：

| 类别 | 本项目做法 | 验收证据 | 负责人 |
| --- | --- | --- | --- |
| 实践 SE4AI（LLM 集成） | Provider 适配层、结构化输出校验、超时与降级、真实调用与 mock 均可配置；全过程记录 AI 使用与人工决策 | 真实 LLM 调用记录，降级/异常单元测试，AI 使用记录完整 | 雷凯 |
| API 文档 | 维护 OpenAPI 3 文档，静态 Swagger UI 可直接浏览并试调 MVP 接口 | Swagger UI 可访问，接口、请求/响应示例与实现一致 | 孙铭坤 |
| 全面软件测试 | JUnit 5 + Mockito 单元测试，REST Assured API 集成测试，覆盖状态流转、权限、校验、AI 降级和异常路径 | `mvn test` / `mvn verify` 通过，测试报告和关键用例可演示 | 雷凯统筹，全员补齐本模块测试 |
| 容器化 | Dockerfile 打包应用，Docker Compose 启动应用和 PostgreSQL，使用命名卷、健康检查与环境变量 | 干净环境下 `docker compose up --build` 能完成演示流程 | 庞乐鸣 |
| CI/CD（冲刺项） | 在代码托管平台配置自动构建、测试和产物留存；时间允许时再增加镜像构建 | 每次提交/PR 自动运行并可见结果 | 庞乐鸣 |

前四项是达标承诺；CI/CD 是加分冲刺，不挤压核心功能。若进度紧张，先保证前四项和演示链路。

## 技术基线

| 领域 | 基线 |
| --- | --- |
| 语言与构建 | Java 17，Maven WAR 项目，单个可部署 `smart-ticket.war` |
| 平台与运行时 | Jakarta EE 10，WildFly 31.0.1.Final |
| 服务端技术 | JAX-RS、CDI、JPA、Bean Validation |
| 客户端 | 同源轻量 SPA，原生 HTML/CSS/ES Modules，MVP 不引入前端构建链 |
| 数据存储 | 本地开发/测试使用 H2，最终环境使用 PostgreSQL 16 |
| AI | OpenAI 兼容 HTTP 接口，适配层隔离 Provider；支持 mock 和确定性降级 |
| 异步处理 | CDI `Event.fireAsync` + `@ObservesAsync`，MVP 不引入 JMS |
| 身份认证 | 基于 `HttpSession` 的同源会话登录，密码哈希保存，角色校验由服务端执行 |
| API 文档 | OpenAPI 3 文档 + 静态 Swagger UI，随接口变更同步更新 |
| 部署 | Dockerfile + Docker Compose（应用 + PostgreSQL） |

尚未完成环境验证的部分和负责人见 [架构基线](docs/architecture.md) 的“风险与待验证事项”。

## 分工概览

| 成员 | 角色 | 主责范围 |
| --- | --- | --- |
| 孙铭坤 | 组长 / 后端与架构 | 需求与架构、工单/审批/认证后端、OpenAPI、分支集成、演示统稿 |
| 雷凯 | AI 与质量 | AI 适配与降级、异步审计/通知、测试体系、AI4SE 使用记录 |
| 庞乐鸣 | 前端与交付 | SPA 界面、Docker/Compose/PostgreSQL、部署文档、CI/CD（冲刺） |

全员共同负责：细化需求、评审接口、为本人代码补测试、互相评审、更新 AI 使用记录，以及最终报告和答辩。每个模块只有一个主责人；跨模块改动先同步接口，再提 PR。完整职责、协作边界和时间表见 [三人分工与协作约定](docs/team.md)。

## 仓库结构

```text
.
├── docs/
│   ├── ai-usage-log.md
│   ├── architecture.md
│   └── team.md
├── src/main/java/com/cst3492/ticket/
│   ├── ApiApplication.java
│   ├── ai/
│   ├── auth/
│   ├── common/
│   ├── health/
│   └── ticket/
├── src/main/resources/META-INF/persistence.xml
├── src/main/webapp/
│   ├── openapi.yaml
│   ├── swagger-ui/
│   ├── WEB-INF/
│   │   ├── beans.xml
│   │   ├── jboss-web.xml
│   │   └── web.xml
│   └── index.html
├── src/test/java/com/cst3492/ticket/
│   ├── auth/
│   ├── ticket/
│   └── HealthResourceTest.java
├── .editorconfig
├── .env.example
├── .gitattributes
├── .gitignore
├── Dockerfile
├── compose.yaml
├── docker/
│   ├── configure-datasource-h2.cli
│   ├── configure-datasource-postgres.cli.template
│   └── entrypoint.sh
├── pom.xml
└── README.md
```

当前已实现：健康检查、v1 API 契约与 Swagger UI、Session 认证、工单提交/查询/审批主链路、同源轻量 SPA（登录、员工提交、工单列表与详情、管理员审批、审计与通知展示），以及对应的单元测试。异步审计与通知接口已完成本地 H2 联调；跨模块 API 测试已在 H2 验证，Docker/PostgreSQL 链路已在容器环境验证（含重启持久化）。SPA 与接口的对接方式见 [前端接口对接说明](docs/web-integration.md)。目标模块划分见 [架构基线](docs/architecture.md)。

## 快速开始

前置条件：JDK 17、Maven 3.9+。Docker 与 Docker Compose v2 在容器化阶段需要。

```bash
# 运行单元测试
mvn clean test

# 构建可部署的 WAR，产物为 target/smart-ticket.war
mvn clean package
```

### 部署与运行

应用通过 `WEB-INF/jboss-web.xml` 部署在根上下文 `/`：SPA 位于 `http://localhost:8080/`，健康检查为 `GET /api/health`，OpenAPI 文档位于 `/openapi.yaml`，Swagger UI 位于 `/swagger-ui/`。两种运行环境共用同一 WAR 与 JNDI 数据源名 `java:jboss/datasources/SmartTicketDS`，schema 由 JPA 自动建表，切换环境无需改应用代码。

#### 方式一：Docker Compose（推荐，完整演示/验收环境）

前置：Docker Desktop 或 Docker Engine + Compose v2，内存建议 6 GB 以上（WildFly + PostgreSQL）。

```bash
cp .env.example .env   # 按需修改 POSTGRES_PASSWORD；.env 已被 gitignore，禁止提交
docker compose up --build
```

首次构建包含容器内 Maven 打包（几分钟），之后应用约 20 秒内就绪。拓扑：

- `postgres`：PostgreSQL 16，数据存命名卷 `pgdata`（只有 `down -v` 才清空），`pg_isready` 健康检查；
- `app`：由仓库根 [Dockerfile](Dockerfile) 多阶段构建，启动时 `docker/entrypoint.sh` 先注册 PostgreSQL 数据源、再部署 WAR，保证 JPA 建表时数据库已就绪。

**验收清单**（干净环境下逐条可复现）：

```bash
curl -s http://localhost:8080/api/health          # {"status":"UP",...}
```

1. 浏览器打开 `http://localhost:8080/`，用 `employee / employee123` 登录并提交工单；
2. 退出后用 `admin / admin123` 登录，在待审批队列通过或驳回并填意见；
3. 回到 `employee` 查看工单状态、审计时间线与通知（自动生成）；
4. 持久化验证：`docker compose down && docker compose up -d`（不带 `-v`）后重新登录，工单与通知应原样保留。

常用命令：

| 命令 | 用途 |
| --- | --- |
| `docker compose up --build -d` | 后台重建并启动 |
| `docker compose logs -f app` | 跟踪应用启动与 `[entrypoint]` 日志 |
| `docker compose restart app` | 仅重启应用（数据库保留） |
| `docker compose down` | 停止并移除容器，保留数据卷 |
| `docker compose down -v` | 连 PostgreSQL 数据一起清空（慎用） |

#### 方式二：本地 WildFly + H2（开发调试，不依赖 Docker）

前置：JDK 17、Maven 3.9+、[WildFly 31.0.1.Final](https://www.wildfly.org/downloads/)，解压后记为 `$WILDFLY_HOME`。

```bash
mvn clean package

# 终端 1：启动 WildFly
$WILDFLY_HOME/bin/standalone.sh

# 终端 2：注册 H2 数据源（首次一次即可，配置持久化）
$WILDFLY_HOME/bin/jboss-cli.sh --connect --file=docker/configure-datasource-h2.cli

# 部署应用
cp target/smart-ticket.war $WILDFLY_HOME/standalone/deployments/
```

访问 `http://localhost:8080/`。H2 使用内存库（`jdbc:h2:mem:smartticket`），WildFly 重启后数据清空；如需保留演示数据，改用 Compose + PostgreSQL 路径。AI 环境变量需在 WildFly 启动前注入进程环境（见「AI 评估与验证」）。

#### H2 / PostgreSQL 环境切换

| 环境 | 数据源注册方式 | 适用 |
| --- | --- | --- |
| 本地 H2 | `docker/configure-datasource-h2.cli`（手动执行一次） | 日常开发调试 |
| 容器 PostgreSQL | 启动时由 `docker/entrypoint.sh` 自动渲染并执行 `docker/configure-datasource-postgres.cli.template` | 演示 / 验收 |

两个脚本注册的是同一个 JNDI 名，应用侧零改动；PostgreSQL 连接信息来自 `.env`（`POSTGRES_HOST/PORT` 由 Compose 注入容器网络），切换环境只换数据源脚本，不改代码与配置。

#### 环境变量

完整约定见 [.env.example](.env.example)；`.env` 仅存本地，禁止提交。

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | `smartticket` / `smartticket` / 需修改 | Compose 数据库与应用数据源共用；`POSTGRES_PASSWORD` 仅支持字母数字，避免 `&` `\|` `\` 等 `sed` 特殊字符 |
| `POSTGRES_HOST` / `POSTGRES_PORT` | `postgres` / `5432` | 由 compose 注入应用容器，本地 H2 环境不需要 |
| `SMARTTICKET_AI_PROVIDER` | `mock` | 离线可用；其余 AI 变量见「AI 评估与验证」 |

当前已实现 `/api/auth/*` 和 `/api/tickets*` 的认证、提交、列表、详情与审批接口；工单提交及审批后异步生成审计与站内通知。容器化链路（多阶段构建、Compose、PostgreSQL 数据源、重启持久化）已在本机验证通过。

### 自动化测试（JDK 17）

| 命令 | 前置条件与结果 |
| --- | --- |
| `mvn test` / `mvn clean verify` | JUnit 5 + Mockito 单元测试。无需部署、`.env` 或真实密钥，需允许本机 HTTP 替身监听。Surefire 报告在 `target/surefire-reports/`。 |
| `mvn -Papi-it verify` | 先运行单元测试，再用 REST Assured 请求已部署的本机测试实例。Failsafe 报告在 `target/failsafe-reports/`。 |

先构建并将同版本 WAR 部署到独立测试库，启用演示账号 `employee`、`employee2`、`admin`，确认 `GET /api/health` 返回 `UP`。默认访问 `127.0.0.1:8080`，服务端用 `mock`。集成测试会写入三张虚构工单及关联记录，不自动清库。请勿指向共享或真实模型实例。Profile 不负责启动或重新部署服务。

其他端口、缺密钥降级、用例与风险见[测试说明](docs/testing.md)。仅运行审计与通知时仍可使用[原联调命令](docs/async-verification.md)。

### AI 评估与验证

默认使用离线 `mock`，返回固定 `MOCK`。真实调用需在 WildFly 启动前将下列配置注入其进程环境（可用 IDE 的环境文件功能加载本机 `.env`）。WAR 不直接读取磁盘上的密钥文件。配置改变后重启服务。

- `SMARTTICKET_AI_PROVIDER=openai-compatible`
- `SMARTTICKET_AI_BASE_URL` 填受信任的 HTTPS 服务根路径（含版本，如 `/v1`），自动追加 `/chat/completions`，也接受该完整地址。
- `SMARTTICKET_AI_MODEL` 填服务方的模型 ID，最长 128；`SMARTTICKET_AI_API_KEY` 只填密钥，不加 Bearer。
- `SMARTTICKET_AI_TIMEOUT_SECONDS` 为正整数，默认 15 秒。

外发前对标题和描述的副本进行规则脱敏，遮盖常见邮箱、长号码、IPv4、带标签的个人信息和凭据。自由文本仍有漏识别风险，请使用虚构工单，禁止外发时使用离线 mock。成功返回 `LLM`。真实配置不全、超时、HTTP 错误、非法 JSON、枚举无效或摘要/建议为空或超长（200/500）时返回完整的规则 `FALLBACK`。规则按关键词判断类别、紧急和敏感程度，最终审批由管理员负责。

`mvn verify` 使用本地回环 HTTP 替身，无需密钥。单独验证真实调用时，在项目根目录的 Git 忽略文件 `.env` 逐行填写上述五项，使用无引号的 KEY=value。确认地址和额度后运行 `mvn -Dtest=LiveAiIT -Dsmartticket.live=true test`。该测试直接读取文件并发送一条虚构 VPN 工单，可能计费，降级即失败。核对 `target/surefire-reports`，只记录脱敏结果到 [AI 使用记录](docs/ai-usage-log.md)。

演示账号（仅用于课程演示，不得用于生产）：

| 角色 | 用户名 | 密码 |
| --- | --- | --- |
| 员工 | `employee` | `employee123` |
| 员工 | `employee2` | `employee123` |
| 管理员 | `admin` | `admin123` |

AI 与 PostgreSQL 的环境变量命名在 [.env.example](.env.example) 中约定。复制为 `.env` 后本地使用；`.env` 已被忽略，禁止提交真实密钥。

## 协作约定

- `main` 始终保持可构建；功能开发使用短生命周期分支：`feat/smk-<topic>`、`feat/lk-<topic>`、`feat/plm-<topic>`，修复使用 `fix/<topic>`。
- 提交信息采用 `type(scope): summary`，例如 `feat(ticket): add approval endpoint`、`test(ai): cover invalid model output`、`docs(team): clarify ownership`。
- 每次合并前至少一名队友评审；接口路径、DTO、状态流转、数据库字段或异步事件变更必须提前同步三人，并同步更新文档。
- 每日 15 分钟同步进展和阻塞；阻塞当天提出，不等到截止前合并。
- 不提交密钥、真实个人数据、构建产物、日志或 IDE 配置。AI 生成或修改的内容须由主责人理解、验证并记录到 [AI 使用记录](docs/ai-usage-log.md)。
- 完成标准见 [三人分工与协作约定](docs/team.md) 的“完成定义（DoD）”。

## 文档

- [三人分工与协作约定](docs/team.md)
- [架构基线（v1.1）](docs/architecture.md)
- [AI 使用记录（AI4SE）](docs/ai-usage-log.md)
- [前端接口对接说明（SPA）](docs/web-integration.md)
- [OpenAPI v1 契约](src/main/webapp/openapi.yaml)
- [最终英文报告（PDF）](docs/report/SmartTicket_Final_Report.pdf) · [Markdown 源文件](docs/report/SmartTicket_Final_Report.md)
- [最终英文演示（PDF）](docs/report/SmartTicket_Final_Presentation.pdf) · [PPTX](docs/report/SmartTicket_Final_Presentation.pptx)
- [演示讲稿与时间分配（英文）](docs/report/SmartTicket_Presentation_Script.md)
- [AI4SE 阶段记录与证据索引](docs/ai4se-evidence/README.md)
