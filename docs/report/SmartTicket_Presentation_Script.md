# SmartTicket — Final Presentation Script

**CST3492 Java Enterprise Application Development · Assignment B**  
**Team:** Sun Mingkun (2451883) · Lei Kai (2353294) · Pang Leming (2451460)  
**Target:** 20 minutes presentation + Q&A  
**Deck:** `SmartTicket_Final_Presentation.pptx` / `.pdf` (19 slides: 15 main + 4 backup)

The timings below are a guide, not a strict clock. Slides 16–19 are backup material for Q&A and should not be presented in the main 20 minutes.

---

## Slide 1 — Title · 0:00–0:40

Good morning. We are Sun Mingkun, Lei Kai and Pang Leming, and our project is SmartTicket: an AI-assisted smart ticket and approval platform. The whole project follows one principle: let AI suggest, let a human decide, and let the system record what happened. Over the next twenty minutes we will show you the product, the architecture, four engineering highlights, and the evidence behind how we used AI to build it.

## Slide 2 — The problem · 0:40–1:55

Internal requests arrive as free text. One person triages a VPN problem as high priority, another treats it differently. The employee does not know what happens next, and later it is hard to reconstruct why a decision was made.

Our answer is not a chatbot that silently runs the help desk. It is a small, accountable loop. The AI produces a structured suggestion: category, priority, risk, summary and suggested next step. A named administrator makes the final approve-or-reject decision. Audit entries and notifications record the outcome. That separation is a product rule and also a technical boundary.

## Slide 3 — Product tour · 1:55–3:25

This is the interface. The user interface is in Chinese because that is the language our users work in; the report and this presentation are in English.

On the left is the employee view. The employee enters a title and description, submits, and can then see the ticket and its current state. On the right is the administrator view. The AI assessment is clearly labelled as advice requiring human review. The administrator sees the suggested category, priority and risk, can enter an approval comment, and then approve or reject. The audit timeline is visible in the same detail view. After a decision, the notification count in the header updates.

The screenshots come from the verified build. We will not walk through every button now; the report is the user manual.

## Slide 4 — Workflow and state · 3:25–4:50

This is the same story as a state machine. Submission creates a `PENDING_APPROVAL` ticket. The server performs AI assessment before the write transaction, so a slow provider does not hold database resources. The ticket is stored with its assessment already attached.

Only an administrator can make the one final transition to `APPROVED` or `REJECTED`. A second decision returns `409 Conflict`; an employee trying to decide gets `403`. The decision commits first. Audit and notification observers then run asynchronously. In our verified flow the audit timeline had three records: submitted, AI assessed, approved. An audit failure is logged and does not undo a completed business decision.

## Slide 5 — Architecture · 4:50–6:25

We deliberately built one WAR. A same-origin SPA in native HTML, CSS and ES modules calls JAX-RS resources on WildFly 31. A default-deny authentication filter protects the API, while services enforce role and ownership rules.

CDI application services hold the ticket workflow, AI orchestration and the async observers. JPA 3.1 over JTA persists five entities: users, tickets, approvals, audit logs and notifications. H2 is used locally and in tests; PostgreSQL 16 is the verified Compose database.

The AI provider is an outbound adapter. It is not in the middle of the database transaction. Audit and notifications are after-commit observers with separate transactions. We did not use microservices, JMS or a frontend build chain: for a one-week MVP, those would add cost without improving the user outcome.

## Slide 6 — Highlight 1: SE4AI · 6:25–8:10

Our first highlight is SE4AI. The AI layer has three explicit modes under one contract. `LLM` uses an OpenAI-compatible provider. `MOCK` is deterministic and offline. `FALLBACK` uses deterministic rules when configuration is missing, the provider times out, returns an HTTP error or produces invalid output.

A real call is never sent raw. We redact credentials, contact details, e-mail addresses, long numbers and IPv4 addresses in copies of the title and description. The original ticket remains unchanged for local accuracy. The response must be one JSON object with valid enums and bounded fields. The server sets `aiMode` and `aiModel`, so the model cannot claim a mode or approve a ticket.

On 22 December, after the redaction revision, the live test returned `LLM` with category `IT_SUPPORT`, priority `MEDIUM` and risk `LOW`. A full submission through WildFly returned `aiMode=LLM`, model `DeepSeek-V4.1-Flash`, in about 1.7 seconds. The API key was not present in the repository or logs.

## Slide 7 — Highlight 2: API documentation · 8:10–9:30

Our second highlight is API documentation. The OpenAPI 3.0.3 contract covers ten paths and eleven operations. It includes the session-cookie security scheme, role and ownership expectations, explicit success and error status codes, and a uniform error envelope with `code`, `message` and `fieldErrors`.

Swagger UI is bundled in the WAR and served same-origin at `/swagger-ui/`. We validated the document with a schema parser and rendered it in headless Chrome against WildFly. The contract is maintained in the repository. If an API, DTO, enum or error changes, the YAML must change in the same pull request. That makes it useful to the frontend, to tests and to a future maintainer, rather than being a document generated after the fact.

## Slide 8 — Highlight 3: Comprehensive testing · 9:30–11:25

The default `mvn clean verify` runs 77 tests with JUnit 5 and Mockito. Fifty-four of them exercise the AI service: malformed output, missing fields, HTTP failures, timeouts, redaction and the deterministic fallback. Ten test the ticket service, and thirteen cover audit, authentication, hashing, policy, notifications and health.

The other number is six: REST Assured API tests under a separate `api-it` profile. They run against a separately deployed WildFly with independent sessions for three roles, and cover login/logout, validation, authorization, approve/reject, duplicate approval, audit and notifications. The project test record reports all six passing in both MOCK and missing-key FALLBACK setups.

We also record limits. Two administrators racing on the same ticket and natural session expiry are not covered. The async checks assert normal eventual results; they do not prove crash recovery. CI was an optional sprint item and was not implemented.

## Slide 9 — Highlight 4: Containerization · 11:25–13:10

The fourth highlight is deployment. The Dockerfile has two stages. The build stage uses Maven with Temurin 17 to build the WAR and fetch PostgreSQL JDBC driver 42.7.4. The runtime stage starts from WildFly 31, adds the driver as a module, copies the WAR and installs an entrypoint.

Order matters here. The entrypoint starts WildFly, waits for the management interface, renders and registers the PostgreSQL datasource, and only then copies the WAR into `deployments`. That guarantees the database is reachable before JPA starts. On later starts it reuses the configured datasource. The temporary CLI file that contains the DB password is removed after successful configuration.

Compose defines two services: the app and PostgreSQL 16. Both have health checks, and the app waits until PostgreSQL is healthy. The database uses a named volume and receives only `POSTGRES_DB`, `POSTGRES_USER` and `POSTGRES_PASSWORD`; it does not receive the AI key. Secrets come from a git-ignored `.env`, documented by `.env.example`.

## Slide 10 — Compose verification · 13:10–14:35

We verified this stack on 22 December with Docker Engine 29.10.2. The image built, both services became healthy, and `/api/health` returned UP. With mock AI, the employee submission and administrator approval flow ran end to end. The database then contained one ticket, one approval, three audit rows and two notifications. The API returned the expected 403, 404 and 409 for forbidden, cross-user and duplicate requests.

Then we ran `docker compose down` without deleting the volume, and started again. The approved ticket, audit entries and read state were still there. An app restart logged `SmartTicketDS already configured; reusing it.` and retained the ticket. After the test, we removed the containers, network and volume.

Two conditions are worth stating. This container run used mock AI; the real-provider check is a separate test. And Docker Hub was not reachable directly in this network, so the base images were pulled through a registry mirror and tagged locally. A different network may need a mirror or proxy.

## Slide 11 — Accountability and privacy · 14:35–16:00

Two cross-cutting choices make the system trustworthy. Audit and notification observers run after the business transaction commits and in separate transactions. A failed audit write cannot roll back an approved decision, and the two side effects do not depend on each other. Audit records use fixed action descriptions, not copies of ticket text or comments. Notifications are owner-only and mark-read is idempotent.

On security, the request filter is default-deny. Role and ownership checks run in the services; another employee gets 404 rather than learning that a ticket exists. Passwords are PBKDF2 hashes. The session cookie is HttpOnly. The AI key is server-side only and never appears in the UI, API responses or logs. Redaction is applied to outbound copies.

The MVP still lacks CSRF protection, Secure cookies over HTTPS, rate limiting and an outbox. We list those as production hardening, not as finished work.

## Slide 12 — Project-wide AI4SE · 16:00–17:40

This is our AI4SE record. It is not a list of prompts; it is a trace from the assignment brief to the evidence.

At requirements, AI helped turn the brief into a one-week MVP and the team froze the scope. At design, it drafted the OpenAPI contract, Swagger entry and architecture notes, which the team accepted after review. During implementation DeepSeek and Codex generated backend modules, tests, the AI provider and async features; Trae, used by Pang, drafted the SPA and the containerization files. The team reviewed every draft and rejected parts of it, including the temporary frontend mock fallback. For testing and review, AI helped propose failure-path tests and acted as an extra reviewer. In delivery, it helped draft this report and the evidence pack.

Every stage has an artifact, a human decision and a commit. The chronological record is `docs/ai-usage-log.md`; the curated stage narrative is `docs/ai4se-evidence/stage-exchanges.md`; and every cited commit has a saved `git show` output. The record also includes what we rejected, not just what we accepted.

## Slide 13 — Review-driven corrections · 17:40–19:00

Three examples show that we did not treat AI output as final.

First, a deployment bug was caught by actually running the script. Pang's Trae-assisted containerization PR used an operation that does not exist on WildFly 31: `test-connection-in-datasource`. The CLI returned “No operation named…”, which would have stopped the entrypoint before the WAR was copied. We changed it to `test-connection-in-pool`, re-ran the script on WildFly, and later verified the full Compose stack.

Second, a review rejected a frontend fallback that filled failed audit/notification requests with mock data. Errors now remain visible and retryable. The backend AI mock mode is explicit and labelled.

Third, we tightened a deployment detail. PostgreSQL was receiving the whole `.env`, including the AI key; now it gets only its three database variables. The temporary CLI file that contains the database password is removed after success. We also corrected the README: H2 is in-memory and does not persist like the Compose volume.

After the redaction revision, we repeated the live LLM call. It passed, and the key never appeared in logs or the repository.

## Slide 14 — Limits and lessons · 19:00–20:00

We are explicit about the limits. The API suite does not cover concurrent approvals or natural session expiry. Audit and notification are in-process events with no outbox or retry. The local HTTP MVP has no CSRF token or Secure cookie. Schema updates use JPA, not migrations. CI and registry publishing were optional and not implemented.

The lessons are simple. Make the boundary visible: AI suggests, people decide, the system records. Test failure paths, not just happy paths. Verify the whole loop; the datasource bug only appeared when the script ran on a real WildFly. And keep the evidence close to the decision, so the process can be inspected later.

## Slide 15 — Closing · 20:00–20:30

To close: SmartTicket is a compact, working product. AI gives a structured suggestion, an administrator makes the decision, and the system records an auditable trail. Four highlights are backed by evidence: a live LLM call with fallback, contract-first API documentation, 77 unit plus six API tests, and a verified Compose/PostgreSQL stack. Thank you. We welcome questions.

---

## Backup slides for Q&A

### Slide 16 — API map
Use this when asked for the endpoint list, access rules or status codes. Highlight that `/api/tickets/{id}` and its audit are owner-or-admin, and notification read is owner-only.

### Slide 17 — Data model
Use this for persistence questions. Five entities: users, tickets, approval records, audit logs and notifications. Tickets embed the AI assessment and use a version field for optimistic locking. Approval is one per ticket.

### Slide 18 — Test inventory
Use this when challenged on the number 77. Fifty-four are AI service; ten ticket; the remaining thirteen cover audit, auth, hashing, policy, notifications and health. Six more are REST Assured API tests and are a separate profile against a deployed server.

### Slide 19 — Reproduce
Use this to show how to run the default build, the API profile, the optional live test and Compose. Point to the evidence map: report, AI usage log, stage exchanges, saved `git show` outputs, testing guide, container verification and live-call evidence.

## Likely Q&A — short answers

- **Why not microservices?** One-week MVP, three students, one WAR; a single transaction boundary and one deployment are easier to test and defend. The service boundaries are still clear inside the application.
- **What if the AI is wrong or unavailable?** It is advisory; the administrator decides. Invalid or missing output becomes a deterministic fallback. The ticket is still stored and labelled `MOCK` or `FALLBACK`.
- **Did you send personal data to the model?** Only redacted copies of title and description. Redaction covers common credentials, contacts, e-mails, long numbers and IPv4. The original stays in local storage. We do not claim perfect anonymisation.
- **How do you know the Compose stack works?** It was built and run on 22 December with Docker 29.10.2: two healthy services, the full employee/admin flow, persistence after `down`/`up`, and an app restart that reused the datasource. The record is in `docs/container-verification.md`.
- **What did AI get wrong?** It proposed the invalid WildFly operation, a frontend mock fallback that would hide errors, and an incomplete Docker environment isolation. Each was caught in review or by running the code, then fixed or rejected.
- **Is this production-ready?** Not yet. No CSRF token, HTTPS hardening, outbox or migrations; only one administrator race is possible in the current UI scale, but we do not test concurrency. These are explicit next steps.
- **Where is the AI evidence?** `docs/ai-usage-log.md`, `docs/ai4se-evidence/stage-exchanges.md`, the saved `git show` files and the live-call record. The report maps each stage to files and commits.
