# SmartTicket: An AI-Assisted Smart Ticket and Approval Platform

**CST3492 — Java Enterprise Application Development**  
**Assignment B (Final Project)**  
Academic Year 2026–2027, Semester 1

**Team:** Sun Mingkun (孙铭坤), Lei Kai (雷凯), Pang Leming (庞乐鸣)  
**Repository:** <https://github.com/Stonerxx/smart-ticket>  
**Version:** 1.0 — 22 December 2026

> **Submission report.** This report is based on the merged `main` implementation at commit `954fff8` (after PRs #1, #9–#13, #15 and #16) and the verification performed on 22 December 2026. Quantitative claims are tied to repository evidence and the team's recorded test and verification results.

## Contents

1. Team and Project Information
2. Implemented Functionalities and Features
3. User Manual, Deployment and Configuration
4. System Architecture, Components and Data Storage
5. Selected Engineering Highlights
6. Project-wide AI4SE Record
7. Other Technical Details and Information

---

## 1. Team and Project Information

### 1.1 Project and team particulars

| Item | Particulars |
| --- | --- |
| Project name | SmartTicket — AI-Assisted Smart Ticket and Approval Platform |
| Course | CST3492 Java Enterprise Application Development |
| Assessment | Assignment B (Final Project), Academic Year 2026–2027, Semester 1 |
| Source repository | <https://github.com/Stonerxx/smart-ticket> |
| Report date | 22 December 2026 |

| Role in the project | Full name | Matriculation No. | Email | Contact number |
| --- | --- | --- | --- | --- |
| Team lead; backend and architecture | Sun Mingkun (孙铭坤) | 2451883 | <2793719179@qq.com> | 18695881778 |
| AI, audit/notification and quality | Lei Kai (雷凯) | 2353294 | <2323406875@qq.com> | 18215880811 |
| Frontend and delivery | Pang Leming (庞乐鸣) | 2451460 | <3412738291@qq.com> | 13892433383 |

### 1.2 Project overview and creativity

SmartTicket is a multi-tier Jakarta EE web application for handling internal requests. An employee submits a ticket; a server-side AI assessment suggests a category, priority, risk level, summary and suggested action; an administrator reviews the suggestion and makes the final decision; the system records an audit trail and delivers in-app notifications. The application is deliberately small enough to be understood and demonstrated end to end, while still covering a complete business workflow with three tiers: a browser client, Jakarta EE server components and relational storage.

The team's main creative choices are:

- **AI as an assistant, not a decision maker.** Every AI result is labelled with its mode (`LLM`, `MOCK` or `FALLBACK`) and the interface tells the administrator that manual review is required. The model is never allowed to approve or reject a ticket.
- **A complete AI degradation story.** A real OpenAI-compatible provider, an offline deterministic mock and a keyword-based rule fallback share one service contract. Timeouts, missing configuration, HTTP errors and malformed model output do not block ticket submission.
- **Privacy-aware external calls.** Before a real request is sent, a dedicated redactor masks common credentials, contact details, e-mail addresses, long numbers and IPv4 addresses in copies of the title and description. The original ticket remains unchanged in local storage, and the API key never reaches the browser.
- **A no-build frontend.** The single-page application uses native HTML, CSS and ES Modules, with hash routing and `fetch` against the same origin. It can be served directly by the WAR without a Node tool chain.
- **Asynchronous accountability.** Submission and decision events are published after the transaction commits. Independent CDI asynchronous observers write audit records and notifications in separate transactions, so an audit failure cannot roll back a completed business action.
- **An explicit, human-reviewed AI process.** The team recorded prompts, decisions, verification evidence and rejected AI output throughout the project, and used AI in testing and documentation as well as implementation (Section 6).

### 1.3 Division of work and collaboration

| Member | Primary responsibilities | Main outputs |
| --- | --- | --- |
| Sun Mingkun | Requirements and scope; architecture and API contract; authentication, ticket and approval backend; OpenAPI; integration and final report; branch integration | Backend core, OpenAPI/Swagger, API design, release integration |
| Lei Kai | AI provider, redaction, structured validation and fallback; asynchronous audit and notifications; test system; AI4SE records | AI/audit/notification modules, test suite, verification records |
| Pang Leming | Same-origin SPA; frontend interaction; Docker, Compose and PostgreSQL; deployment documentation; CI/CD sprint if time permits | Login, employee/admin views, audit/notification UI, Dockerfile, Compose stack and deployment guide |

The team used a shared GitHub repository with short-lived feature branches (`feat/smk-*`, `feat/lk-*`, `feat/plm-*`, `fix/*`). Work was tracked with GitHub issues #1–#8, covering architecture, backend, AI, async processing, testing, frontend, deployment and delivery. Each merge into `main` required a pull request and at least one teammate approval; interface, entity, event or contract changes had to update the corresponding architecture/OpenAPI document first. Pull requests and review comments are retained in the repository history. Important working agreements and the definition of done are recorded in `docs/team.md` and `README.md`.

### 1.4 Status at the time of this report

The complete feature set is merged into `main` at commit `954fff8`: session authentication, ticket submission and approval, AI assessment with mock/fallback, audit and notifications, the SPA, OpenAPI/Swagger, automated unit and API tests, and containerization with WildFly 31 and PostgreSQL 16. The final verification included the default 77-test build, the team's six REST Assured API tests, a post-redaction live LLM re-check, and the Compose stack (build, healthy services, full employee/admin flow, persistence across `down`/`up`, and an app restart reusing its configured datasource). CI/CD was an optional sprint item and was not implemented in this MVP.

---

## 2. Implemented Functionalities and Features

### 2.1 Roles and access rules

| Capability | Anonymous | Employee | Administrator |
| --- | --- | --- | --- |
| Log in / log out / check current session | Login and health only | Yes | Yes |
| Submit a ticket | No | Yes | No (enforced by the server) |
| List and read tickets | No | Own tickets only | All tickets |
| Approve or reject a ticket | No | No | Yes, `PENDING_APPROVAL` tickets only |
| Read a ticket's audit timeline | No | Own tickets only | All tickets |
| List notifications and mark read | No | Own notifications only | Own notifications only |

Access-control checks are enforced by the server, not only hidden in the interface. The JAX-RS authentication filter denies every non-public endpoint without an authenticated session. Employees trying to read another employee's ticket or audit receive `404` (the resource is hidden rather than disclosed); a notification belonging to another user also returns `404`.

### 2.2 Implemented features

| Area | Implemented capability | Evidence |
| --- | --- | --- |
| Authentication | `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`; server-side HTTP session; cookie-based same-origin authentication; seeded demo accounts | `src/main/java/com/cst3492/ticket/auth/`, OpenAPI paths |
| Password protection | PBKDF2-HMAC-SHA-256 password hashes with random salt (120,000 iterations, 16-byte salt, 256-bit derived key); hashes are compared in constant time | `PasswordHasher.java`, `PasswordHasherTest.java` |
| Ticket submission | Employee creates a ticket with title (≤120 characters) and description (≤4000 characters); Bean Validation; uniform error model | `TicketResource`, `TicketTransactionalService`, `TicketCreateRequest` |
| Ticket tracking | Employee sees own tickets; administrator sees all; status filter (pending, approved, rejected); detail view including AI fields and approval | `TicketRepository`, `TicketResource`, SPA `views/tickets.js`, `ticket-detail.js` |
| Review workflow | Administrator approves or rejects a pending ticket with an optional comment (≤1000 characters); one final decision per ticket; duplicate/stale decisions return `409 Conflict` | `TicketTransactionalService.decide`, `ApprovalRecord`, integration test |
| AI assessment | OpenAI-compatible Chat Completions provider; offline deterministic mock; keyword-based fallback; structured output validation; timeouts; mode and model metadata | `DefaultAiAssessmentService`, `OpenAiCompatibleProvider`, `TicketRedactor`, `AiAssessmentServiceTest` |
| Audit trail | Asynchronous audit records for submission, AI assessment/fallback, approval and rejection; owner/administrator read access | `AuditService`, `AuditLog`, `AuditResource`, `AuditNotificationIT` |
| In-app notifications | Every administrator is notified of a new pending ticket; the submitter is notified of the decision; per-user list; idempotent “mark read”; owner-only access | `NotificationService`, `Notification`, `NotificationResource` |
| Same-origin SPA | Login, employee workbench, my tickets, ticket detail, administrator queue, approval panel, audit timeline, notification centre, loading/empty/error states, responsive CSS | `src/main/webapp/app/`, Figures 1–6 |
| API documentation | OpenAPI 3.0.3 contract (10 paths) and a bundled Swagger UI 5.36.0; examples, error responses and session-cookie security scheme | `src/main/webapp/openapi.yaml`, `src/main/webapp/swagger-ui/`, Figure 7 |
| Containerized deployment | Multi-stage Dockerfile (Maven build → WildFly 31 runtime), `compose.yaml` with the app and PostgreSQL 16, named volume, health checks, and an entrypoint that registers the datasource before deploying the WAR | `Dockerfile`, `compose.yaml`, `docker/`, Section 5.4 |
| Operations | Health endpoint `/api/health`; environment-based AI configuration; H2 datasource verified on WildFly 31; Maven WAR packaging | `HealthResource`, `.env.example`, `README.md` |
| Automated verification | 77 unit/service tests in the default Maven build; 6 REST Assured API tests under the `api-it` profile against a deployed instance; opt-in live-provider test; browser checks during review | `src/test/java/`, `docs/testing.md`, Section 7.2 |

### 2.3 Ticket lifecycle

```text
             submit (EMPLOYEE)
                    │
                    ▼
             PENDING_APPROVAL ──APPROVE──▶ APPROVED
                    │
                    └────────────REJECT───▶ REJECTED
```

A newly submitted ticket is stored directly as `PENDING_APPROVAL` after its AI assessment completes (or falls back). Only an administrator can make one final transition to `APPROVED` or `REJECTED`. In this MVP a rejected ticket cannot be resubmitted, and a decided ticket cannot be decided again.

### 2.4 Deliberate scope boundaries

The following are not implemented and are explicitly outside this one-week MVP: multi-level approval, attachments, withdrawal or resubmission, organisation-directory integration, e-mail/SMS/push channels, microservice decomposition, JMS, distributed transaction coordination, a full observability stack and a retry/outbox system for asynchronous events. CI/CD was treated as an optional sprint item and was not implemented. Containerized deployment is implemented and verified (Section 5.4).

---

## 3. User Manual, Deployment and Configuration

The user interface is in Chinese; this manual and the captions are in English. The figures show the final polished interface.

### 3.1 Prerequisites and quick start

Verified environments:

- JDK 17 (Temurin 17.0.20.1 used for the final local checks)
- Maven 3.9 or newer
- WildFly 31.0.1.Final (Jakarta EE 10 compatible)
- Docker Engine 29.10.2 with Docker Compose v2 for the containerized PostgreSQL 16 environment
- H2 in-memory for local development/test

#### Recommended: Docker Compose (application + PostgreSQL 16)

Copy `.env.example` to `.env`, set a local-only alphanumeric `POSTGRES_PASSWORD`, keep `SMARTTICKET_AI_PROVIDER=mock` for an offline demo (or configure the real AI variables from Section 3.6), then run:

```bash
docker compose up --build
```

The application container builds the WAR in a Maven stage, waits for PostgreSQL to become healthy, registers the PostgreSQL datasource on first start, and deploys the WAR. Both services expose health checks and the database uses the named volume `pgdata`. Open <http://localhost:8080/> and use the demo accounts in Section 3.2. `docker compose ps` should show both services healthy. An initial build takes several minutes; subsequent builds reuse Maven and Docker caches.

If `registry-1.docker.io` is not reachable in the local network, configure a Docker registry mirror or proxy, or pre-pull the required base images (`postgres:16`, `maven:3.9-eclipse-temurin-17`, `quay.io/wildfly/wildfly:31.0.1.Final-jdk17`) and tag them with those names before running Compose.

#### Alternative: local WildFly + H2

Build the application and run the default tests:

```bash
mvn clean verify
# Optional standalone package: target/smart-ticket.war
mvn clean package
```

Start WildFly, add the JTA datasource if it is not already present, and deploy the WAR:

```bash
$WILDFLY_HOME/bin/standalone.sh

$WILDFLY_HOME/bin/jboss-cli.sh --connect
# In the CLI:
data-source add --name=SmartTicketDS \
  --jndi-name=java:jboss/datasources/SmartTicketDS \
  --driver-name=h2 \
  --connection-url="jdbc:h2:mem:smartticket;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE" \
  --user-name=sa --password=sa --enabled=true
```

Copy `target/smart-ticket.war` into `$WILDFLY_HOME/standalone/deployments/`. Wait for the log line `WFLYSRV0010: Deployed "smart-ticket.war"`, then open:

- Application: <http://localhost:8080/>
- Swagger UI: <http://localhost:8080/swagger-ui/>
- Health check: <http://localhost:8080/api/health>

On Windows the same commands run from PowerShell (`standalone.bat`, `jboss-cli.bat`, `Copy-Item`). The developer runtime used for the project's local checks is `D:\PersonalFiles\JavaFinal\.tools\wildfly-31.0.1.Final` with `JAVA_HOME=C:\Users\stoner\.jdks\temurin-17`.

H2 is configured as an in-memory database, so stopping WildFly clears tickets, audits and notifications; the three demo accounts are recreated at startup by `StartupDataSeeder`. Use the Compose + PostgreSQL path when data must survive a restart.

### 3.2 Demo accounts

| Role | Username | Password |
| --- | --- | --- |
| Employee | `employee` | `employee123` |
| Employee | `employee2` | `employee123` |
| Administrator | `admin` | `admin123` |

These are synthetic course/demo credentials, not production accounts.

### 3.3 Scenario 1 — Employee submits a ticket

1. Open <http://localhost:8080/>. The login page is shown in **Figure 1**. On the left is the SmartTicket introduction; on the right are the login form and the demo-account chips.
2. Click the **员工 employee** chip and press **登录**. The employee workbench appears (**Figure 2**). The form asks for a title and a description; the heading above the recent-tickets list is **我的工单**.
3. Enter a title such as `VPN 无法连接` and a description such as `办公电脑无法连接公司 VPN，请协助检查客户端配置。`, then press **提交工单**.
4. The browser opens the ticket detail page (**Figure 3**). The page shows the ticket title and status, the description, the AI assessment card, and — below it — the audit timeline. The blue notice **“AI 辅助，需人工复核。”** (“AI assistance; human review required.”) is always visible when an AI assessment is shown. The AI-mode badge identifies the result as `LLM`, `MOCK` or `FALLBACK`.

![Figure 1 — SmartTicket login page](images/01-login.png)

*Figure 1 — SmartTicket login page (final polished interface).*

![Figure 2 — Employee workbench](images/02-employee-workbench.png)

*Figure 2 — Employee workbench with the new-ticket form and the “我的工单” (My tickets) section.*

![Figure 3 — Ticket detail with AI assessment and audit timeline](images/03-ticket-detail.png)

*Figure 3 — Ticket detail after submission: AI assessment (MOCK mode in this local run) and the first two audit entries.*

The AI fields are:

| Field | Meaning |
| --- | --- |
| `category` | `IT_SUPPORT`, `HR`, `FINANCE`, `ADMINISTRATION` or `OTHER` |
| `priority` | `LOW`, `MEDIUM` or `HIGH` |
| `riskLevel` | `LOW`, `MEDIUM` or `HIGH` |
| `summary` | Short description of the request (≤200 characters) |
| `suggestion` | Suggested action for the reviewer (≤500 characters) |
| `aiMode`, `aiModel` | Server-supplied mode/model metadata; never taken from model output |

With the default configuration the mode is `MOCK` and the displayed summary and suggestion come from the deterministic mock provider. The page does not imply that these are a real model's answer.

### 3.4 Scenario 2 — Administrator reviews the ticket

1. Press **退出** (log out), then log in with the administrator chip.
2. The administrator lands on **待审批队列** (pending-approval queue, **Figure 4**). The top bar shows an unread-notification count (for example, `1`) for tickets submitted while the administrator was logged out.
3. Click the ticket card to open **Figure 5**. The administration view includes the same ticket and AI information plus a **人工审批** (manual review) panel with a comment field and the buttons **通过** (approve) and **驳回** (reject).
4. Choose an action. A comment is optional; for rejection, the UI asks for confirmation. After the decision, the page reloads the latest ticket state, shows the approval result, and appends the decision to the audit timeline.
5. Submitting a second decision for the same ticket cannot overwrite the first one: the server returns `409 Conflict` and the page refreshes to the latest state.

![Figure 4 — Administrator pending-approval queue](images/04-admin-queue.png)

*Figure 4 — Administrator pending-approval queue after the employee submits a ticket.*

![Figure 5 — Administrator ticket detail with manual review panel](images/05-admin-ticket-detail.png)

*Figure 5 — Administrator ticket detail with the manual-approval panel.*

### 3.5 Scenario 3 — Audit timeline and notifications

- **Audit timeline.** A ticket timeline lists, in order, the submission, the AI assessment (or fallback) and, after review, the decision. Each entry shows an action, the actor, a timestamp and a short description. The timeline does not copy the ticket description or the administrator's private comment.
- **Notifications.** After an employee submits a ticket, every administrator receives one unread notification. After an administrator decides, the submitter receives one unread notification. The notification centre (**Figure 6**) lists the user's own notifications newest first and lets the user mark one as read. Marking an already-read notification again is safe and returns `204`.
- **Unread badge.** The header shows a numeric badge only while the current page's notification state has unread items; with no unread items it is hidden. The badge is refreshed at login, when the notification centre is opened, and when the page state is updated. There is no WebSocket or polling push in this MVP: a notification generated by another session becomes visible after refreshing or logging in again.
- The review flow was verified through the real API using a clean H2 database: submission produced two audit rows and an administrator notification; approval produced a third audit row and an employee notification; cross-user audit/read attempts returned `404`, anonymous attempts `401`, and two mark-read calls both returned `204`.

![Figure 6 — Notification centre](images/06-notifications.png)

*Figure 6 — Administrator notification centre with one unread notification and the unread-count badge visible in the header.*

### 3.6 Configuring the AI provider and fallback

The default configuration is offline `mock`, so the application runs without a key. Real calls are explicitly enabled with environment variables that WildFly inherits at process start (a `.env` file is **not** read by the WAR):

| Variable | Purpose / example |
| --- | --- |
| `SMARTTICKET_AI_PROVIDER` | `mock` (default) or `openai-compatible` |
| `SMARTTICKET_AI_BASE_URL` | Trusted HTTPS service root including version, e.g. `https://host/v1`; `/chat/completions` is appended; the full endpoint is also accepted. HTTP is allowed only for localhost/loopback test stubs. |
| `SMARTTICKET_AI_API_KEY` | API key only, without the `Bearer ` prefix; never committed or printed |
| `SMARTTICKET_AI_MODEL` | Provider model ID (≤128 characters) |
| `SMARTTICKET_AI_TIMEOUT_SECONDS` | Positive integer; default 15 seconds |

To force deterministic fallback for an offline demonstration, set `SMARTTICKET_AI_PROVIDER=openai-compatible` but leave a required setting empty. The service then uses the rule fallback and marks the ticket `FALLBACK`. To return to offline mock, unset the provider or set it to `mock`; restart WildFly after changing environment variables.

Real-call safeguards:

- Only the server calls the model; the key is sent only in the `Authorization` header.
- The title and description are copied and passed through `TicketRedactor` before being placed in a JSON user message. Common e-mail addresses, long numbers, IPv4 addresses, labelled contact details and credentials are masked. The system prompt treats the JSON as data, not instructions.
- The response must be a single JSON object with valid enum values and non-blank, length-checked summary/suggestion fields. Extra fields are ignored. Invalid output, non-200 responses, timeouts and configuration errors produce a complete deterministic fallback.
- `aiMode` and `aiModel` are set by the server, never copied from the model response.
- The remote call uses a connect timeout and a total request timeout; logs contain the failure type or HTTP status, not provider messages or credentials.

The optional real-provider check is described in `README.md`. A fictional VPN ticket was sent to the Tongji AI platform's `DeepSeek-V4.1-Flash` model on 2026-12-20 and returned `LLM`, `IT_SUPPORT`, `MEDIUM`, `LOW` (summary and suggestion lengths 31 and 47). That first call preceded the final redaction revision. After the revision, `LiveAiIT` was run again on 2026-12-22 and returned `LLM`, `IT_SUPPORT`, `MEDIUM`, `LOW` (summary length 51, suggestion length 105). Loading the same `SMARTTICKET_AI_*` variables into the WildFly process and submitting a fictional ticket through `/api/tickets` returned `aiMode=LLM`, `aiModel=DeepSeek-V4.1-Flash` in about 1.7 seconds. The outgoing request was also checked with a local HTTP stub. The evidence is recorded in `docs/ai-live-evidence.md`; the API key is not stored in the repository.

### 3.7 Containerized deployment (verified)

The recommended demonstration environment is the Compose stack described in Section 3.1. Its main pieces are:

- **`Dockerfile`** — a multi-stage build uses `maven:3.9-eclipse-temurin-17` to build the WAR and fetch the PostgreSQL JDBC driver (42.7.4), then uses `quay.io/wildfly/wildfly:31.0.1.Final-jdk17` as the runtime image. The runtime image registers the `com.postgresql` module and includes a `curl` health check against `/api/health`.
- **`docker/entrypoint.sh`** — validates `POSTGRES_*`, starts WildFly, waits for the management interface, renders the PostgreSQL CLI template and registers `SmartTicketDS` before copying the WAR into `deployments`. On later starts it detects the existing datasource and reuses it. The temporary rendered CLI file (which contains the database password) is deleted after successful configuration.
- **`compose.yaml`** — starts `app` and `postgres:16`. PostgreSQL uses the named volume `pgdata` and a `pg_isready` health check; the app depends on PostgreSQL being healthy, maps port 8080, and receives its environment from `.env`. The database service is given only `POSTGRES_DB`, `POSTGRES_USER` and `POSTGRES_PASSWORD`, not the AI key.
- **`.env.example`** — documents the PostgreSQL settings and the optional AI settings. Copy it to the git-ignored `.env`; use a local-only, alphanumeric `POSTGRES_PASSWORD` because the value is rendered into the CLI template via `sed`. The default `SMARTTICKET_AI_PROVIDER=mock` keeps the stack offline.

Verification on 22 December 2026 with Docker Engine 29.10.2 on Windows: the image built successfully; `docker compose` brought up two healthy services; the PostgreSQL-backed employee → administrator flow, audit timeline, notifications, authorization checks and data persistence across `down`/`up` were exercised. A subsequent app restart printed `SmartTicketDS already configured; reusing it.` and retained the already-approved ticket. The test project (`smartticket-review16`) was removed after verification. In this network, Docker Hub was unreachable directly; the required images were pulled through a registry mirror and tagged locally. Other environments may need a proxy or mirror for Docker Hub. The complete record is `docs/container-verification.md`.

---

## 4. System Architecture, Components and Data Storage

### 4.1 Architectural style and technology baseline

SmartTicket is a single-WAR, three-tier Jakarta EE application. It deliberately avoids microservices, JMS and a frontend build chain to keep the one-week MVP understandable and testable.

| Layer | Technology | Responsibility |
| --- | --- | --- |
| Client | Native HTML/CSS/ES Modules SPA | Login, role-specific navigation, forms, ticket views, approval panel, audit timeline, notifications |
| HTTP / REST | JAX-RS (Jakarta RESTful Web Services), JSON-B/JSON-P | `/api` resources, status codes, validation entry points, JSON serialization |
| Authentication | `HttpSession`, servlet container cookie, PBKDF2 hasher | Session login/logout, authentication filter, employee/admin authorization |
| Application services | CDI (`@ApplicationScoped`) | Ticket orchestration, AI assessment selection, audit/notification observers |
| Persistence | JPA 3.1 with a JTA datasource | Entities, repositories, transactions, schema generation |
| Async processing | CDI `Event.fireAsync` + `@ObservesAsync` | Post-commit audit and notification side effects |
| AI integration | Java 17 `HttpClient`, OpenAI-compatible Chat Completions | Provider selection, redaction, JSON parsing/validation, fallback |
| Runtime | WildFly 31.0.1.Final, Java 17 | Jakarta EE 10 runtime |
| Storage | H2 in-memory (local/test); PostgreSQL 16 in Docker Compose (verified) | Users, tickets, approvals, audit logs, notifications |
| Build | Maven WAR project | `target/smart-ticket.war` |
| Tests | JUnit 5.11.4, Mockito 5.11.0, REST Assured, JDK `HttpServer`, `HttpClient` | Unit/service tests, REST Assured API tests against a deployed instance, opt-in live-provider test |

### 4.2 Logical structure

```text
┌──────────────────────── Browser (same origin) ────────────────────────┐
│  SPA: app/{api,state,router,components,views,styles}                 │
│  fetch(credentials: include) + hash routing + DOM rendering          │
└───────────────────────────────┬───────────────────────────────────────┘
                                │ JSON / Session cookie
┌───────────────────────────────▼───────────────────────────────────────┐
│ WildFly 31.0.1.Final / smart-ticket.war                              │
│                                                                       │
│  JAX-RS resources                                                     │
│   AuthResource  TicketResource  AuditResource  NotificationResource  │
│   HealthResource                                                      │
│           │                                                           │
│  AuthenticationFilter (default deny; @PublicEndpoint exceptions)     │
│           │                                                           │
│  CDI application services                                             │
│   AuthService   TicketService   TicketTransactionalService           │
│   DefaultAiAssessmentService   AuditService   NotificationService    │
│           │                │                         │                │
│      JPA repositories   AiProvider → LLM / mock     CDI async events  │
│           │                │                         │                │
│           └────────────────┴──── JTA ────────────────┘                │
│                                  │                                    │
│             ┌────────────────────▼────────────────────┐               │
│             │ SmartTicketDS (JTA DataSource)          │               │
│             └────────────────────┬────────────────────┘               │
└──────────────────────────────────┼────────────────────────────────────┘
                                   ▼
                 H2 (local/test)  ──▶  PostgreSQL 16 (Docker Compose, verified)
```

### 4.3 Components and responsibilities

| Component | Main code | Responsibility |
| --- | --- | --- |
| API application | `ApiApplication.java` | JAX-RS application at `/api` |
| Authentication filter | `auth/AuthenticationFilter.java` | Rejects unauthenticated non-public calls; reads the session user |
| Authentication support | `auth/AuthenticationSupport.java`, `SessionUser` | Obtains the authenticated actor from the HTTP session for resources |
| Auth service/resource | `AuthService`, `AuthResource` | Login, logout, current user; starts and invalidates the HTTP session |
| Password hasher | `PasswordHasher` | PBKDF2-HMAC-SHA-256 hashing and verification |
| Ticket resource | `ticket/TicketResource` | Create/list/detail/decision endpoints; validation and role entry points |
| Ticket orchestration | `ticket/TicketService` | Role check before AI, calls AI, delegates transaction, publishes post-commit events |
| Ticket transaction service | `ticket/TicketTransactionalService` | Transactional create/list/get/decide; pessimistic lock for decisions; persists approval |
| Ticket repository | `ticket/TicketRepository` | JPA queries for tickets and approval records |
| Domain entities | `User`, `Ticket`, `ApprovalRecord` | Persistent ticket and approval state, enums and constraints |
| AI SPI and implementation | `AiAssessmentService`, `AiAssessment`, `DefaultAiAssessmentService` | Provider selection, validation and fallback |
| OpenAI-compatible provider | `OpenAiCompatibleProvider` | HTTP request, structured output parsing, timeouts, redaction use |
| Redactor | `TicketRedactor` | Masks sensitive content in the outgoing copies only |
| Audit | `AuditLog`, `AuditService`, `AuditResource` | Async audit records and owner/admin timeline query |
| Notifications | `Notification`, `NotificationService`, `NotificationResource` | Async notifications and per-user list/read endpoints |
| Events | `TicketSubmittedEvent`, `TicketDecidedEvent` | Immutable scalar snapshots supplied to asynchronous observers |
| Error handling | `common/ApiException`, exception mappers | Uniform error response with HTTP status, code, message and `fieldErrors` |
| Frontend | `src/main/webapp/app/` | Views and state for login, employee, tickets, ticket detail, admin, notifications |

### 4.4 Key flows and transaction boundaries

**Ticket submission.** `TicketResource.create` validates the request and calls `TicketService.create`. The service first checks that the actor is an `EMPLOYEE`, then resolves the AI assessment outside any database transaction. `TicketTransactionalService.create` opens a transaction, persists the ticket with the AI result (or a minimal fallback), and returns the detail after commit. Only after that does `TicketService` publish `TicketSubmittedEvent` asynchronously.

**Audit and notifications.** `AuditService.submitted` and `NotificationService.submitted` are asynchronous observer methods, each with `@Transactional(REQUIRES_NEW)`. The audit observer writes two rows (`TICKET_SUBMITTED` and `AI_ASSESSED` or `AI_FALLBACK`). The notification observer queries all `ADMIN` users and creates one notification per administrator. Exceptions from observers are reported through the `CompletionStage` returned by `fireAsync`; they do not undo the already-committed ticket. A failed side effect is logged, not silently retried (see limitations).

**Decision.** `TicketService.decide` delegates to the transactional service, which requires the `ADMIN` role, loads the ticket with a pessimistic write lock, validates the transition through `TicketPolicy`, creates a unique `ApprovalRecord`, and commits. A second decision on the same ticket returns `409 Conflict`; an `@Version` field on `Ticket` provides an additional optimistic guard. After commit, `TicketDecidedEvent` triggers an `APPROVED`/`REJECTED` audit row and a notification to the submitter. The event's comment and timestamp come from the persisted approval record, not from an untrusted or transient source.

**AI selection.** At bean creation, `DefaultAiAssessmentService` reads `SMARTTICKET_AI_PROVIDER`: `mock` (default) uses a deterministic local assessment; `openai-compatible` builds an `OpenAiCompatibleProvider`; unknown or invalid configuration selects the rule fallback without preventing CDI startup. Provider failures are caught at the service boundary and produce a complete fallback result with `aiMode = FALLBACK`.

**Frontend data flow.** `state/store.js` holds the current user and notification list. `views/*` call `api/endpoints.js`; `api/client.js` normalizes fetch errors, sends JSON and handles `401` by raising a global `auth:expired` event (except for the login request). The router enforces role-specific views as a usability measure; the server still enforces every authorization rule.

### 4.5 Data model and storage

Five JPA entities are used:

| Table / entity | Key fields | Relationships and constraints |
| --- | --- | --- |
| `app_users` / `User` | `id`, `username` (unique), `password_hash`, `display_name`, `role`, `created_at` | Role is `EMPLOYEE` or `ADMIN`; seeded demo accounts only |
| `tickets` / `Ticket` | `id`, `title` (≤120), `description` (≤4000), `status`, `category`, `priority`, `risk_level`, `summary`, `suggestion`, `ai_mode`, `ai_model`, `submitted_by`, `created_at`, `updated_at`, `version` | Submitted by one employee; status is `PENDING_APPROVAL`, `APPROVED` or `REJECTED` in the implemented flow; AI result is embedded; `version` guards concurrent updates |
| `approval_records` / `ApprovalRecord` | `id`, `ticket_id` (unique), `reviewer_id`, `decision`, `review_comment` (≤1000), `created_at` | One final approval per ticket; reviewer is an administrator; comment is optional |
| `audit_logs` / `AuditLog` | `id`, `ticket_id`, `actor_id`, `action`, `detail`, `created_at` | Many per ticket; index on (`ticket_id`, `created_at`); actions are `TICKET_SUBMITTED`, `AI_ASSESSED`, `AI_FALLBACK`, `APPROVED`, `REJECTED` |
| `notifications` / `Notification` | `id`, `recipient_id`, `ticket_id`, `message`, `read`, `created_at` | Per-user notifications; index on (`recipient_id`, `created_at`); recipient is the viewing/owning user |

The schema is generated/updated by JPA (`jakarta.persistence.schema-generation.database.action=update`), which is sufficient for the MVP. H2 is used locally and in automated tests; PostgreSQL 16 was exercised in the verified Compose environment. A data-source change is a WildFly configuration change rather than an application-code change; both use the same JNDI name, `java:jboss/datasources/SmartTicketDS`.

The database deliberately stores the original ticket title and description unchanged. Redaction is applied only to copies sent to the external model; this is required so the employee's request and the audit trail remain accurate in local storage.

### 4.6 API design

The REST API is described by the repo-maintained OpenAPI 3.0.3 contract (`src/main/webapp/openapi.yaml`, version 1.0.0) and served alongside the app:

| Method | Path | Access | Summary |
| --- | --- | --- | --- |
| `POST` | `/api/auth/login` | Public | Authenticate and create a session |
| `POST` | `/api/auth/logout` | Authenticated | Invalidate the session |
| `GET` | `/api/auth/me` | Authenticated | Current user |
| `GET` | `/api/health` | Public | Service health |
| `POST` | `/api/tickets` | Employee | Submit a ticket and receive its AI-assisted detail |
| `GET` | `/api/tickets?status=` | Authenticated (scope by role) | List own/all tickets, optionally filtered by status |
| `GET` | `/api/tickets/{id}` | Owner or administrator | Ticket detail |
| `POST` | `/api/tickets/{id}/decision` | Administrator | Approve or reject a pending ticket |
| `GET` | `/api/tickets/{id}/audit` | Owner or administrator | Ordered audit timeline |
| `GET` | `/api/notifications` | Authenticated | Current user's notifications |
| `POST` | `/api/notifications/{id}/read` | Notification owner | Mark as read (idempotent) |

The API uses JSON, standard HTTP status codes (`200`, `201`, `204`, `400`, `401`, `403`, `404`, `409`) and a uniform error body with `code`, `message` and `fieldErrors`. Login uses an HTTP-only session cookie; the OpenAPI document declares a `sessionCookie` security scheme. Examples of platform failures (unauthorized, not found, validation, conflict) are documented in the contract.

### 4.7 Security and privacy design

- **Authentication and authorization.** Default-deny JAX-RS request filter; public endpoints are explicitly opted in. Employee/admin role and resource-ownership checks execute in the server service layer. Unauthorized access to another employee's ticket/audit/notification is reported as `404`.
- **Session and credentials.** The JSESSIONID cookie is configured with `HttpOnly`; the session timeout is 30 minutes and cookie tracking is used. Demo passwords are stored as PBKDF2 hashes, not plain text. Local HTTP means the `Secure` cookie flag is currently false; production deployment should enable HTTPS and mark cookies Secure.
- **Input handling.** Bean Validation plus explicit length checks on ticket title/description and approval comments; invalid JSON and unexpected processing errors are mapped to structured errors. The SPA escapes dynamic values before inserting them into HTML.
- **AI privacy.** The external LLM call is server-side only and uses a trusted HTTPS endpoint (non-loopback HTTP is rejected in configuration). The redactor masks common sensitive patterns in the outbound copies. API keys and the full model response are never placed in the UI or logs. Error logging records only exception classes or HTTP status codes.
- **AI safety.** The prompt forbids following instructions inside the ticket and requires a structured JSON response rather than free-form analysis. The server validates enums and field lengths, and the model cannot set `aiMode`, `aiModel` or an approval decision. The UI always displays the review notice and AI-mode badge.
- **Audit and notification minimisation.** Audit `detail` uses fixed operation descriptions; it does not copy ticket text or approval comments. Notification messages contain only ticket IDs and status wording. This reduces accidental disclosure but also limits context in the notification centre by design.

### 4.8 Consistency, failure handling and current limits

- Ticket submission and decisions are transactional. The external AI call occurs before the write transaction so that a slow provider does not hold database resources.
- Audit and notifications are eventually consistent: they are written after the business transaction by asynchronous observers. Manual and automated checks found they were usually visible by the next request, but no ordering or completion guarantee is exposed to the client.
- Asynchronous observer failures are logged and do not roll back the committed ticket or approval. There is no outbox, retry queue or dead-letter handling in this MVP; a process crash between commit and observer completion could lose an audit/notification side effect. This is a known limitation to be presented honestly.
- No CSRF token is implemented in the MVP; the application relies on same-origin session cookies. Production hardening would add CSRF protection, Secure cookies behind HTTPS, and rate limiting.
- Schema management uses JPA update rather than migrations. Schema creation was exercised on a fresh PostgreSQL 16 database in the verified Compose environment (and on the H2 test instance).

---

## 5. Selected Engineering Highlights

The course requires at least three engineering highlights from the published list. SmartTicket selected four: SE4AI (LLM integration), API documentation, comprehensive software testing and containerization. All four are implemented and verified.

### 5.1 SE4AI — LLM integration with redaction, validation and fallback

Implementation: `src/main/java/com/cst3492/ticket/ai/`.

The AI module keeps all provider-specific behavior behind `AiAssessmentService` and a package-private `AiProvider` abstraction. The server can operate in three explicit modes:

| Mode | How it is selected | Behaviour |
| --- | --- | --- |
| `LLM` | `SMARTTICKET_AI_PROVIDER=openai-compatible` and complete valid configuration | Calls an OpenAI-compatible `/chat/completions` endpoint and accepts only a validated JSON assessment |
| `MOCK` | Default; `SMARTTICKET_AI_PROVIDER=mock` | Returns a deterministic local assessment, labelled `MOCK` |
| `FALLBACK` | Invalid/missing configuration, provider timeout, HTTP error or invalid model output | Returns a complete rule-based assessment, labelled `FALLBACK` |

For a real call the provider builds a system message (fixed prompt, no user data) and a user message containing only a JSON object with redacted `title` and `description`. The prompt requires one JSON object with category, priority, risk level, summary and suggestion; it forbids following instructions inside the JSON and forbids making an approval decision. `TicketRedactor` masks labelled credentials and contact data, bearer tokens, sk-, e-mail addresses, long numbers and IPv4 addresses. The redactor is intentionally best-effort; unlabelled personal data can still remain, so demo tickets are fictional and teams must not send real sensitive data.

`OpenAiCompatibleProvider` enforces HTTPS for non-loopback endpoints, rejects userinfo/query/fragment in the configured base URL, uses a configurable timeout, and reads the API key only from the environment. `DefaultAiAssessmentService` catches provider failures and returns the rule-based result; invalid model output is handled the same way. The raw model response is never logged.

Fallback rules classify by fault context before category keywords (for example, a broken reimbursement system is IT support rather than finance), handle common negations such as “not urgent” and “no leak”, and raise priority/risk for urgent or sensitive terms. They are heuristic and deliberately deterministic.

**Evidence.**

- Unit and HTTP-stub tests: `src/test/java/com/cst3492/ticket/ai/AiAssessmentServiceTest.java` (54 test cases across validation, malformed output, timeouts, redaction, fallback rules and interruption).
- Live call record: `docs/ai-live-evidence.md` (Tongji AI platform, `DeepSeek-V4.1-Flash`, fictional VPN ticket; mode `LLM` and `IT_SUPPORT/MEDIUM/LOW`). The first call preceded the redaction revision; a post-redaction live re-check on 2026-12-22 also returned `LLM`, and the WildFly `/api/tickets` path returned `aiMode=LLM` with the same model. The revised outbound request body was additionally verified with a local HTTP stub.
- Optional live test: `LiveAiIT` (run explicitly with `-Dsmartticket.live=true`; reads a local ignored `.env`).
- AI usage and decisions: `docs/ai-usage-log.md`, Section 6 below.

### 5.2 API documentation — OpenAPI 3.0.3 and Swagger UI

The API contract is maintained in the repository at `src/main/webapp/openapi.yaml` (OpenAPI 3.0.3, API version 1.0.0). It covers all 10 application paths, request/response schemas, error responses, examples, role notes and the session-cookie security scheme. Swagger UI 5.36.0 is bundled as static resources (with its licence and notice files) and served at `/swagger-ui/`; the same contract is available at `/openapi.yaml`.

The team chose a contract-first, repo-maintained YAML file rather than relying on a server-side generator that was not enabled in the default WildFly profile. Any API/DTO/error/enum change must update the contract in the same pull request. The document was validated with `@apidevtools/swagger-parser`, the Swagger UI was rendered in headless Chrome on WildFly, and the API integration test checks the implemented endpoints against the same DTO/enum shapes.

![Figure 7 — Swagger UI](images/07-swagger-ui.png)

*Figure 7 — Bundled Swagger UI at `/swagger-ui/` rendering the v1 OpenAPI contract.*

**Evidence.** `src/main/webapp/openapi.yaml`; `src/main/webapp/swagger-ui/`; Figure 7 in this report; `docs/architecture.md` Section 6; AI usage record entry for the API contract (2026-12-18).

### 5.3 Comprehensive software testing

The default `mvn clean verify` build runs 77 automated tests with JUnit 5 and Mockito; it passed on JDK 17 after the merged backend, frontend, AI, asynchronous and testing work (22 December 2026). The test classes cover:

| Test class | Tests (approx.) | Focus |
| --- | ---: | --- |
| `AiAssessmentServiceTest` | 54 | Provider request/response, redaction, rule fallback, invalid output, timeouts, interrupts |
| `AuditServiceTest` | 2 | Owner/not-found audit access and query behaviour |
| `AuthServiceTest` | 3 | Login validation and authentication rules |
| `PasswordHasherTest` | 3 | PBKDF2 hash/verify behaviour |
| `TicketPolicyTest` | 3 | Role and state-transition policy |
| `TicketServiceTest` | 10 | Role checks, AI fallback, event publication, observer-failure isolation |
| `NotificationServiceTest` | 1 | Administrator fan-out and message minimisation |
| `HealthResourceTest` | 1 | Health endpoint contract |

In addition to the default suite, `mvn -Papi-it verify` runs six REST Assured API tests against a separately deployed WildFly instance. The Project's test record (`docs/testing.md`, 21 December 2026) reports all six passing against both the MOCK and missing-key FALLBACK deployments, with 77 unit tests also passing in each run:

- `TicketApiIT` — health/session, ticket validation, role restrictions, ownership checks and approve/reject flows through REST Assured with independent role sessions.
- `AuditNotificationIT` — submission and both decision outcomes, audit timeline contents and privacy, authorization checks, duplicate approval (`409`), notification ownership and idempotent mark-read (`204`).

`LiveAiIT` remains a separate opt-in check for the real provider (`-Dsmartticket.live=true` with a local `.env`); it asserts `LLM` and is not part of regular builds. Browser checks during reviews verified authentication, page rendering, the unread-badge states and error states; the polished UI screenshots are in Section 3.

The test guide records the remaining coverage limits: two administrators racing on the same ticket and natural session expiry are not covered; the async checks assert normal eventual results rather than failure recovery. CI/CD was not implemented and remains an optional follow-up.

### 5.4 Containerization and PostgreSQL — implemented and verified

The containerization work package (#7) is implemented and verified. The multi-stage Dockerfile builds the WAR in a Maven/JDK 17 stage and copies it into a WildFly 31 image; it also installs PostgreSQL JDBC driver 42.7.4 as a WildFly module. `compose.yaml` defines the application and PostgreSQL 16 services with a named volume, health checks, a service-health dependency, and explicit environment wiring. The entrypoint registers the PostgreSQL datasource before deploying the WAR and reuses it on later starts.

Local verification on 22 December 2026 used Docker Engine 29.10.2. The Dockerfile image built successfully, both Compose services became healthy, and the PostgreSQL-backed employee/administrator flow passed: a submitted ticket was stored with its AI assessment; approvals, authorization checks, the three-record audit timeline, notification creation and mark-read were verified. PostgreSQL contained 1 ticket, 1 approval record, 3 audit rows and 2 notifications after the flow. A `docker compose down` / `up` cycle without removing the volume retained the approved ticket, audit rows and read notification; a subsequent app restart logged `SmartTicketDS already configured; reusing it.` and retained the data. The test project containers, network and volume were removed after verification.

One environment note: in the verification network, a direct Docker Hub pull timed out, so the `postgres:16` and `maven:3.9-eclipse-temurin-17` images were obtained through a registry mirror and locally tagged; the WildFly base image was pulled directly from Quay. A different network may need a Docker registry mirror or HTTP(S) proxy. CI/CD is an optional sprint item and was not implemented. The detailed verification record is `docs/container-verification.md`.

---

## 6. Project-wide AI4SE Record

### 6.1 Approach and guardrails

AI was used across the project, but as an assistant whose output was reviewed and tested by the team. The working record is `docs/ai-usage-log.md`; it records the date, stage, tool/model, prompt summary, adoption/rejection reason, verification evidence and decision owner. This section is the report-level, stage-by-stage summary required by the assignment; `docs/ai4se-evidence/stage-exchanges.md` contains the corresponding curated prompt/response/follow-up excerpts. The log is not a claim that AI made final decisions: each member could explain and defend their submitted code, important decisions were recorded in the repository, and unresolved or rejected AI suggestions were not merged.

Tools used across the project:

- **DeepSeek Harness (deepseek-flash)** — requirements/design drafting, backend and architecture work, review-driven revisions, UI copy polish, documentation.
- **OpenAI Codex (GPT-6)** — the AI provider, redaction/fallback rules, test scaffolding and async audit/notification implementation, as logged by Lei Kai.
- **Trae (GLM-5.3-Flash)** — Pang Leming's recorded SPA implementation and Docker/Compose/PostgreSQL work, including its review-driven revisions.
- **Tongji University AI platform (`DeepSeek-V4.1-Flash`)** — the external model called by the application's optional live integration test. It was used only for a fictional ticket; its key never appears in the repository or this report.

The team's working rules included: human decision ownership; do not send real personal data or credentials to models; treat live provider output as evidence only after the team checks it; preserve prompts and follow-ups with credentials/personal data removed; do not backfill records for stages where AI was not used. The chronological log records AI use by all three members, including Pang Leming's Trae entries for SPA implementation and containerization and their review revisions (recorded in commit `efb8ab4`). Where a stage did not use AI, no entry is invented.

### 6.2 Requirements and planning

**Goal.** Turn the assignment brief and screenshots into a realistic one-week MVP: roles, scope, non-goals, state flow, technical baseline, deliverables and a three-person division.

**AI request (condensed from the working log).** Analyse the assignment/screenshots and propose a concise MVP: employee and administrator roles, ticket lifecycle, necessary endpoints/entities, non-goals, architectural constraints, and the team split.

**Team output and decisions.** The team adopted the one-week MVP scope in `README.md`, the technical baseline and module boundaries in `docs/architecture.md`, and the division/DoD in `docs/team.md`. The design intentionally excluded microservices, JMS, multi-level approval, attachments and email/SMS. The idea of using AI as a reviewer-approved assistant (not an automatic approver) was set as a core principle. Scope was frozen for the sprint; later changes had to be documented.

**Verification/evidence.** The team reviewed and committed the baseline documents; the skeleton built and the repository remained buildable. Evidence paths: `README.md`, `docs/architecture.md`, `docs/team.md`. Commit: `8f4a4f0` (repository baseline and skeleton).

### 6.3 Design and planning

**Goal.** Freeze a contract-first API and architecture before parallel implementation: data model, REST endpoints, DTOs, error model, event snapshots, AI SPI and security/role rules.

**AI request (condensed).** Using the agreed MVP/architecture baseline, produce an OpenAPI 3.0.3 v1 contract for the application, a Swagger UI entry, root-context deployment descriptors, and update the architecture notes for approvals, notification read state and current status.

**Team output and decisions.** The team adopted a repo-maintained OpenAPI YAML rather than a generated document that WildFly does not expose by default. It chose a single WAR rather than microservices, an H2/PostgreSQL-swappable JTA datasource, CDI async events rather than JMS, and a same-origin session-cookie API. The architecture makes ticket state, role/ownership checks and AI fallback explicit. `approval` and notification-read fields were included in the contract before implementation.

**Verification/evidence.** `src/main/webapp/openapi.yaml` was validated with `@apidevtools/swagger-parser`; WildFly served `/openapi.yaml` and `/swagger-ui/` with HTTP 200 and headless Chrome rendered Swagger UI. `docs/architecture.md` was reviewed by the team. AI usage log entry: 2026-12-18 API contract and documentation. Commit: `621d3dc` (OpenAPI/Swagger/docs; merged in `919d00a`).

### 6.4 Implementation

**Goal.** Build the complete vertical slice: authentication and ticket/approval backend; AI assessment; same-origin SPA; audit and notification processing; deployment/configuration support.

**AI requests and follow-ups.**

- DeepSeek Harness was asked to generate the Maven skeleton and, later, to implement session authentication, ticket/approval entities and services, validation/error handling, the AI SPI contract, event snapshots and regression tests. After the PR #9 review, it was instructed to add a role check before the AI call, require complete LLM/MOCK results, remove raw exception details from logs (`AI assessment failed...` only), and source event comment/timestamp from the persisted approval.
- OpenAI Codex (Lei Kai) was asked to implement the OpenAI-compatible provider, mock and deterministic fallback, structured-output validation, timeouts, redaction and an HTTP-stub test harness; later to implement async audit/notifications with ownership and idempotent read handling.
- Trae (GLM-5.3-Flash), used by Pang Leming, generated the initial same-origin SPA skeleton from the OpenAPI contract and later drafted the Dockerfile, Compose file, entrypoint, datasource scripts and deployment documentation. The SPA's temporary automatic mock fallback for then-unimplemented audit/notification endpoints was removed after review. For the containerization PR, the review-driven revision changed the datasource operation to the valid WildFly operation, corrected the H2 persistence description, passed only `POSTGRES_*` to the database service and removed the temporary CLI file that contained the DB password.
- DeepSeek Harness (Sun Mingkun) was asked during the delivery stage to review interface copy, remove irrelevant text, diagnose the unread badge and fix the CSS/state behaviour; the change was merged as `e1db11a` (PR #13).

**Team output and decisions.** Implemented modules and tests were merged as `956b241` (auth/ticket/approval), `cc98f4a` (SPA), `4ae8100` (AI) and `cb65ce4` (async audit/notifications), followed by `e1db11a` (frontend polish), `93717fd` (REST Assured API tests) and `954fff8` (containerization). The SPA skeleton was generated with Trae, reviewed by the team, and its initial frontend automatic mock fallback for audit/notifications was rejected once the real endpoints existed: errors now remain visible and retryable instead of being hidden by demo data. The containerization files were also generated with Trae and then corrected through review. The team kept the explicit backend AI `MOCK` mode and the fallback chain. It accepted the AI provider's deterministic fallback after checking that invalid configuration never prevents startup. A privacy review added redaction before real external calls. Frontend polish (PR #13, commit `e1db11a`) removed unnecessary course/internal-implementation wording and fixed a badge whose `hidden` attribute was overridden by the `.badge` display rule.

**Verification/evidence.** Default build: `mvn clean verify` — 77 tests pass. Manual API/UI checks verified login, ticket submission, approval/rejection, audit/notification creation and access control. AI test class: 54 cases, including malformed model output, HTTP errors, slow responses and redaction. Evidence: `docs/ai-usage-log.md` entries from 2026-12-16 to 2026-12-22, including Pang Leming's Trae rows (commit `efb8ab4`); `docs/web-integration.md`, `docs/async-verification.md`, `docs/testing.md`, source files and tests; commits listed above.

### 6.5 Testing and review

**Goal.** Verify normal and failure paths, review AI-generated code, and ensure AI/async features are safe and operable.

**AI requests (condensed).** Generate tests for validation, auth, AI output parsing, fallback rules, timeout, redaction, role checks and async observers; produce an HTTP test stub; review and revise implementation in response to PR review comments, including the SPA and containerization files; run/inspect a fictional live call; investigate UI badge/UX issues.

**Team output and decisions.** The AI test harness (local HTTP `HttpServer`) lets tests run without a key; hostile inputs such as invalid JSON, missing choices, invalid enums, over-long fields, HTTP 429/503, stalled responses and interrupted requests all produce fallback. Review-driven changes were adopted after tests passed: add role check before AI, validate completeness of LLM/MOCK fields, sanitize logs, derive event timestamp/comment from persisted data. Later review changed the fallback keyword logic (fault context, negation) and added redaction before external calls. PR #15 (`93717fd`) added REST Assured API tests and a Maven `api-it` profile, with independent sessions and six API tests covering login/logout, validation, roles, ownership, decisions, audit and notifications. The audit/notification flow was checked for ownership and idempotency. The frontend mock fallback was rejected and removed after review. The notification badge bug was diagnosed in review and fixed with a global `[hidden]` rule and clearing zero-count text. The PR #16 review caught the invalid WildFly CLI operation name and deployment configuration issues; after Pang's Trae-assisted revision, the H2 script and the Compose + PostgreSQL stack were re-verified.

The team also recorded test limits rather than hiding them: `docs/testing.md` notes that two administrators racing on the same ticket and natural session expiry are not covered, and that asynchronous checks verify normal eventual results rather than failure recovery. The LLM `LiveAiIT` call was made before the final redaction revision and was re-run after it on 2026-12-22 (mode `LLM`, both in the live test and through the WildFly `/api/tickets` path). Post-revision requests were additionally verified with a local stub. Docker Compose + PostgreSQL was exercised separately on 2026-12-22 as described in Section 5.4.

**Verification/evidence.** `docs/testing.md` (77 unit tests, six API tests under `api-it`, coverage limits, reproduction steps); `docs/ai-live-evidence.md` (live call output, no credentials); `docs/async-verification.md` (three AI modes, roles, idempotency, errors, browser checks); test classes in `src/test/java`; AI usage log entries dated 2026-12-19 to 2026-12-22, including Pang Leming's `efb8ab4` entries; commits `956b241`, `4ae8100`, `cb65ce4`, `93717fd` include their tests; PR #9/#11/#12/#15 reviews and comments in the repository.

### 6.6 Delivery

**Goal.** Produce an honest, verifiable package: English report, English slides, user manual, demo script, evidence, clean repository and submission ZIP.

**AI contribution.** DeepSeek Harness assisted with drafting this English report from the repository's verified code, tests and logs; it generated the report structure, collated evidence and captured UI screenshots. The team supplied the team particulars and is responsible for reviewing every statement before submission. This entry is completed by the final presentation, report PDF and packaging described in the delivery index.

**Checks.** The report was compared against the assignment's required order, against code/tests for every numerical claim, and against the AI usage log for provenance. No API key or credential is included; team contact details appear only because the assignment requires them. Automated tests, the live AI re-check and the Docker Compose/PostgreSQL run were completed before submission.

**Evidence/commit.** This file (`docs/report/SmartTicket_Final_Report.md`), figures in `docs/report/images/`, and the English stage log `docs/ai4se-evidence/stage-exchanges.md` were first committed as the delivery-stage commit `0c65b0d` (rebased onto `954fff8`). The final documentation and presentation are included in the submission tagged `v1.0.0`.

### 6.7 Evidence index

| Stage | Main evidence files | Key commits (current main unless noted) |
| --- | --- | --- |
| Requirements and planning | `README.md`, `docs/architecture.md`, `docs/team.md`, `docs/ai-usage-log.md` rows 1–2 | `8f4a4f0` |
| Design and planning | `src/main/webapp/openapi.yaml`, `src/main/webapp/swagger-ui/`, `docs/architecture.md`, AI log 2026-12-18 | `621d3dc`, merged in `919d00a` |
| Implementation | Source modules `auth/`, `ticket/`, `ai/`, `audit/`, `notification/`, SPA `app/`, Docker/Compose, tests; `docs/web-integration.md`; AI log 2026-12-18→22 | `956b241`, `cc98f4a`, `4ae8100`, `cb65ce4`, `e1db11a`, `954fff8` |
| Testing and review | `src/test/java/**`, `docs/testing.md`, `docs/ai-live-evidence.md`, `docs/async-verification.md`, `target/surefire-reports` (build output), PR reviews; AI log 2026-12-19→22 | `956b241`, `4ae8100`, `cb65ce4`, `93717fd` (tests/revisions included) |
| Delivery | This report and figures; English presentation and slides PDF; demo script; final packaging and evidence index | `0c65b0d` (delivery-stage draft); release tag `v1.0.0` |

The per-commit `git show` evidence files are stored under `docs/ai4se-evidence/git-show/`; the condensed stage exchanges are in `docs/ai4se-evidence/stage-exchanges.md`; and the saved build output is `docs/ai4se-evidence/mvn-verify-output.txt`. Pang Leming's own Trae AI-usage records were committed in `efb8ab4` and are included in this evidence set. An index and caveats are in `docs/ai4se-evidence/README.md`.

---

## 7. Other Technical Details and Information

### 7.1 Build and test commands

```bash
# Default automated tests + WAR build (77 tests)
mvn clean verify

# REST Assured API tests against an already deployed WildFly + H2 instance (default port 8080)
mvn -Papi-it verify

# Optional external model call (requires local ignored .env and may consume quota)
mvn -Dtest=LiveAiIT -Dsmartticket.live=true test
```

The `api-it` profile does not start or deploy the server; it expects a disposable WildFly instance with the same WAR and demo accounts (port overridable with `-Dsmartticket.port=...`). It writes three fictional tickets and should not be pointed at a shared database. The original standalone check remains `mvn -Dtest=AuditNotificationIT -Dsmartticket.asyncIT=true test`. The live test reads `SMARTTICKET_AI_*` keys from a local `.env`; the file is git-ignored and never shipped. See `docs/testing.md` for the full commands, assertions and limits.

### 7.2 Test inventory and evidence

- 77 tests in the default Maven build, split across `AiAssessmentServiceTest`, `AuditServiceTest`, `AuthServiceTest`, `PasswordHasherTest`, `TicketPolicyTest`, `TicketServiceTest`, `NotificationServiceTest` and `HealthResourceTest`.
- Saved build output: `docs/ai4se-evidence/mvn-verify-output.txt` (77 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS).
- 6 REST Assured API tests (`TicketApiIT` and the rewritten `AuditNotificationIT`) under the `api-it` profile against a deployed WildFly instance; the project test record reports all six passing in both MOCK and missing-key FALLBACK setups (`docs/testing.md`).
- 1 external-provider check (`LiveAiIT`); opt-in, asserts `LLM` mode.
- Browser checks with Chromium/Playwright during reviews (login, employee workbench, ticket detail, admin queue, audit/notification, unread badge, error handling). The clean screenshots in Section 3 are captured from the polished SPA.

**Coverage limits recorded by the test work package:** two administrators racing on the same ticket and natural session expiry are not covered; asynchronous checks assert normal eventual results rather than failure recovery. CI is not configured.

### 7.3 Known limitations and planned work

- **Containerization/PostgreSQL**: verified with Docker Compose on 2026-12-22 (Section 5.4). In networks where Docker Hub is unreachable, base images must be pulled through a mirror/proxy and locally tagged.
- **API test harness**: the REST Assured `api-it` profile requires a separately started WildFly instance; it is not part of default `mvn verify`. The project test record notes that concurrent approval and natural session expiry remain uncovered.
- **Real LLM after redaction**: verified on 2026-12-22 with `LiveAiIT` (mode `LLM`) and a full WildFly `/api/tickets` call; the optional live test still depends on an external key, network and provider quota.
- **Async durability**: in-process CDI events; no outbox/retry. Audit/notification records may arrive a moment after the business action; they are not recovered if the process crashes between commit and observer completion.
- **Notification refresh**: the SPA refreshes notification state at login/notification-centre load; there is no cross-session push/polling in the current MVP.
- **Security hardening**: CSRF protection and Secure cookies behind HTTPS are not implemented for local HTTP; they are appropriate production follow-ups.
- **Schema migrations**: JPA `update` is used; no Flyway/Liquibase.
- **CI/CD**: not configured; optional sprint item.

### 7.4 Repository structure (summary)

```text
smart-ticket/
├── README.md
├── pom.xml
├── .env.example
├── Dockerfile
├── compose.yaml
├── docker/
│   ├── configure-datasource-h2.cli
│   ├── configure-datasource-postgres.cli.template
│   └── entrypoint.sh
├── docs/
│   ├── architecture.md
│   ├── team.md
│   ├── testing.md
│   ├── ai-usage-log.md
│   ├── ai-live-evidence.md
│   ├── async-verification.md
│   ├── web-integration.md
│   └── report/                  # this report and UI figures
├── src/main/java/com/cst3492/ticket/
│   ├── auth/    ticket/    ai/    audit/    notification/
│   ├── common/  health/    ApiApplication.java
├── src/main/resources/META-INF/persistence.xml
├── src/main/webapp/
│   ├── app/         # SPA: api, state, router, components, views, styles
│   ├── openapi.yaml
│   ├── swagger-ui/
│   ├── WEB-INF/
│   └── index.html
└── src/test/java/com/cst3492/ticket/
    ├── api/  ai/  auth/  audit/  notification/  ticket/  HealthResourceTest.java
```

### 7.5 Submission evidence and commit outputs

The submission includes:

- the Markdown AI log (`docs/ai-usage-log.md`, plus the stage-by-stage English record/extracts);
- saved `git show` output for each commit cited in Section 6 (at minimum `8f4a4f0`, `621d3dc`, `956b241`, `cc98f4a`, `4ae8100`, `cb65ce4`, `e1db11a`, `93717fd`, `954fff8`, and the delivery draft `0c65b0d`);
- this report's PDF and the English presentation PPTX/PDF in the documents folder, with the demo script;
- container/deployment verification evidence (`docs/container-verification.md`, Section 5.4 and the saved Compose run) and the final tagged release.

Keep API keys, local `.env` files and other secrets out of both folders. The final ZIP places source code and documents in separate folders and is submitted through Canvas; contact details appear only in the report because the assignment requires them.

### 7.6 References

- WildFly 31 documentation: <https://docs.wildfly.org/31/>
- Jakarta EE 10 platform: <https://jakarta.ee/specifications/platform/10/>
- OpenAPI Specification 3.0.3: <https://spec.openapis.org/oas/v3.0.3>
- Swagger UI 5.36.0 (bundled with its `LICENSE` and `NOTICE` files)
- Assignment brief: CST3492 Assignment B (Final Project), AY 2026–2027 Semester 1, provided as `6932247.pdf`

---

*End of report.*
