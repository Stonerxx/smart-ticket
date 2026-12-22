# AI4SE Working Log — Key Exchanges by Stage

This is a curated, stage-based record of the AI interactions used while building SmartTicket. It complements the chronological working record in `docs/ai-usage-log.md` and the stage summaries in Section 6 of `docs/report/SmartTicket_Final_Report.md`.

The team's working conversations were conducted mainly in Chinese. Early-stage prompts below are condensed English renderings of the prompt summaries recorded in `docs/ai-usage-log.md` at the time of the work; later prompts include translated excerpts of actual follow-up instructions. They are marked **condensed** or **excerpt** so that summaries are not mistaken for verbatim transcripts. No credentials or personal data are included. AI output was accepted, revised, or rejected by the named team member; "rejected" means it was not merged or not claimed as verified.

Tools: DeepSeek Harness (deepseek-flash) and OpenAI Codex (GPT-6). The external model `DeepSeek-V4.1-Flash` was called only through the application's opt-in live test with a fictional ticket.

---

## Stage 1 — Requirements and planning

**Goal.** Convert the assignment brief and initial screenshots into a deliverable, one-week MVP and agree on roles, scope, quality constraints, and work assignments.

**Key exchanges.**

1. **Prompt (condensed, 2026-12-16).** "Using the assignment screenshots and the chosen topic, propose a concise week-long MVP: roles, state flow, non-goals, a three-member split, technical baseline, and the key risks."
   **AI contribution.** A first MVP outline: employee and administrator roles, a single ticket lifecycle, authentication, AI triage, audit/notification, and a three-tier Jakarta EE architecture.
   **Team decision.** Adopted as the baseline after team review. Multi-level approval, attachments, withdrawal, e-mail/SMS, microservices, JMS and complex observability were excluded. The selected highlights were SE4AI, API documentation, testing, and containerization (the last still pending).
   **Check / evidence.** Scope committed in `README.md`; module boundaries and constraints in `docs/architecture.md`; roles and Definition of Done in `docs/team.md`; baseline commit `8f4a4f0`.

2. **Prompt (condensed, 2026-12-16).** "Generate the initial Maven WAR skeleton, a health-check endpoint and test, repository conventions, and documentation drafts consistent with the baseline."
   **AI contribution.** Maven project skeleton, initial health resource/test, repository documents and .gitignore-style conventions.
   **Team decision.** Adopted as scaffolding only; no business feature was treated as complete from this output.
   **Check / evidence.** `mvn clean package` built the skeleton; files were reviewed before commit. `README.md`, `docs/architecture.md`, `docs/team.md`, `pom.xml`; commit `8f4a4f0`.

**Follow-up.** The scope and collaboration agreements became review criteria for later work. No requirements were silently added to the sprint; planned work was tracked in GitHub issues #1–#8.

---

## Stage 2 — Design and planning

**Goal.** Freeze a contract-first REST API and an architecture that could support parallel backend, AI, frontend, and test work.

**Key exchanges.**

1. **Prompt (condensed, 2026-12-18).** "Based on the confirmed roles and architecture baseline, create the OpenAPI 3.0.3 v1 contract for the application: 10 paths, schemas, examples, error responses, session-cookie security, Swagger UI entry, root-context descriptors; add the approval and notification-read fields and current status to the architecture notes."
   **AI contribution.** Draft OpenAPI YAML, Swagger UI static entry, deployment descriptors, and architecture updates.
   **Team decision.** Adopted the repo-maintained YAML as the single contract instead of an unverified server-side generator. Contract-first; API/DTO/enum changes must update the contract in the same pull request. Retained one WAR, JTA datasource, CDP/event-driven design, and same-origin session cookie.
   **Check / evidence.** `@apidevtools/swagger-parser` validation; WildFly served `/openapi.yaml` and `/swagger-ui/` with HTTP 200; headless Chrome rendered the Swagger UI; team review. `src/main/webapp/openapi.yaml`, `src/main/webapp/swagger-ui/`, `docs/architecture.md`; commit `621d3dc` (merged in `919d00a`).

2. **Follow-up review instruction.** "Keep the interface, DTOs, event fields, and docs aligned; make role/ownership and validation rules explicit before implementation."
   **Result.** Architecture DTOs and access rules were recorded before the corresponding implementations; later API/async work updated the same documents.

---

## Stage 3 — Implementation

**Goal.** Implement the complete vertical slice: auth + ticket/approval backend, AI assessment, SPA, audit and notifications.

**Key exchanges.**

1. **Prompt (condensed, 2026-12-18).** "Implement Session authentication and the ticket/approval main flow: JPA entities and persistence, role and ownership checks, validation/error model, AI SPI and event snapshots, session-cookie security, unit tests and local API smoke checks."
   **AI contribution.** Backend classes and tests for auth, ticket, approval, common errors, initial AI SPI/fallback, and events.
   **Team decision.** Adopted after review. AI calls occur outside the DB transaction; events publish only after commit; async observers use independent transactions. The initial placeholder AI fallback was considered a temporary boundary, to be replaced by the AI work package.
   **Check / evidence.** Unit tests and local API smoke checks; later full build with the merged AI code. Commit `956b241`; code under `src/main/java/com/cst3492/ticket/{auth,ticket,common}` and tests under `src/test/java/...`.

2. **Prompt (condensed, 2026-12-20, Lei Kai / OpenAI Codex).** "Implement an OpenAI-compatible provider, offline mock, structured output validation, timeouts and deterministic rule fallback against the existing AiAssessmentService contract."
   **AI contribution.** `AiProvider`, `DefaultAiAssessmentService`, `OpenAiCompatibleProvider`, `TicketRedactor`, fallback patterns and tests.
   **Team decision.** Adopted default mock to keep the project runnable without a key; real calls are explicit. Output metadata is server-controlled. The provider failure path returns a complete fallback result rather than blocking the ticket. Redaction of outbound copies was added after review; local ticket text is not mutated.
   **Check / evidence.** 54 AI test cases and `mvn verify`; local HTTP stub; live fictional call record. `src/main/java/com/cst3492/ticket/ai/`, `src/test/java/com/cst3492/ticket/ai/AiAssessmentServiceTest.java`, `docs/ai-live-evidence.md`; commit `4ae8100`.

3. **Prompt (condensed, 2026-12-21, Lei Kai / OpenAI Codex).** "Implement audit and in-app notifications: entities, CDI asynchronous observers, three REST endpoints, ownership/idempotency checks, failure handling and tests."
   **AI contribution.** Audit/notification modules, asynchronous observers, resources, and tests.
   **Team decision.** Adopted async events after commit with `REQUIRES_NEW` observers. Audit details use fixed text and notifications contain only ticket ID/status wording, not ticket text or approval comments. Administrators get a notification on submission; the submitter gets one on the decision. Observer failure is logged and must not roll back the business transaction.
**Check / evidence.** `mvn verify` (77 tests after the later test work package); WildFly/H2 integration test; browser checks. Source under `src/main/java/com/cst3492/ticket/{audit,notification}`; `docs/async-verification.md`; commit `cb65ce4`.

4. **Prompt (condensed, 2026-12-21, Pang Leming / Trae GLM-5.3-Flash).** The frontend was implemented as a same-origin SPA covering login, employee submission/tracking, admin review, audit and notifications, with loading/empty/error states and responsive styling. The AI generated the native ES-module SPA skeleton from the OpenAPI contract; the team reviewed the generated views, error mappings and states.
   **Team decision.** Kept the no-build native ES-module design. The frontend initially included an automatic mock fallback for not-yet-implemented audit/notification endpoints; after the real endpoints were available, the team **rejected** that fallback in PR #12 and removed it. Errors now surface with retry instead of displaying demo data.
   **Check / evidence.** Team review; `mvn verify`; Chromium tests for 404/501/network failure; screenshots in `docs/report/images/`. Commit `cc98f4a` (SPA). AI usage row and verification: `docs/ai-usage-log.md`, 2026-12-21 "前端实现", Pang Leming / Trae.

5. **Prompt (excerpt, translated, 2026-12-21).** "Front end: please look at whether it can be polished. There seem to be many unimportant words; also the notification red dot seems abnormal."
   **AI contribution.** Trimmed course labels and explanatory/technical filler from login, workbench, ticket, admin and notification screens while preserving AI-review, status, validation and error messages. Diagnosed the badge bug: `.badge { display: inline-flex }` overrode the HTML `hidden` attribute, so the old count stayed visible. Added `[hidden] { display: none !important; }` and clear the count text at zero.
   **Team decision.** Adopted as PR #13 (`1eb6b7e`, open for review at the time of writing). Verified with WildFly + Playwright: no unread → `display:none`, count empty; one unread → `1`; mark-read → hidden/empty; no uncaught JS errors.
   **Check / evidence.** PR #13, merged as `e1db11a`; `src/main/webapp/app/styles/app.css`, `app/components/layout.js`, views; `docs/ai-usage-log.md`; screenshots.

6. **Prompt (condensed, 2026-12-22, Pang Leming / Trae GLM-5.3-Flash).** "Produce the containerization package for this WildFly 31 + PostgreSQL 16 app: multi-stage Dockerfile, Compose, startup entrypoint, datasource scripts, ignore file and deployment documentation."
   **AI contribution.** Initial `Dockerfile`, `compose.yaml`, `docker/entrypoint.sh`, H2 and PostgreSQL datasource scripts, `.dockerignore` and README deployment instructions. Pang logged that he corrected generated assumptions after testing: no `microdnf` in the image, no `--embed-server` in the container's `jboss-cli`, and WAR owned by root had to be copied at runtime.
   **Team decision.** Accepted the "register datasource before WAR deployment" order and the named-volume/health-check design. In PR #16 review the team then required the CLI operation fix (`test-connection-in-pool`), correct H2 persistence documentation, database-only environment whitelist and temporary CLI-file cleanup; Trae's revision was accepted after checks. The merged commit is `954fff8`; the local Compose run is in `docs/container-verification.md`. AI usage rows: `docs/ai-usage-log.md`, 2026-12-22 "容器化实现" and "代码评审修订".

**Follow-up instructions incorporated during implementation.**

- After the PR #9 review: "Add an employee-role check before calling AI; require complete LLM/MOCK results; do not log provider messages or stack traces; use the persisted approval's comment and createdAt for the decision event." All adopted with regression tests; squash merge `956b241`.
- After AI review: "Improve negation/fault-context fallback rules; redact title and description before any external call." Adopted; 73 tests at that stage. Commit `4ae8100`.
- After async review: "Remove frontend automatic mock fallback for audit/notifications; keep error/retry behavior." Adopted; the test count was 75 at that point and 77 after the later REST Assured test work. Commit `cb65ce4`.

---

## Stage 4 — Testing and review

**Goal.** Check normal and failure paths, review AI-generated implementation, and confirm that the team could justify the result.

**Key exchanges.**

1. **Prompt (condensed, 2026-12-20).** "Create a local HTTP test stub and tests for timeout, malformed JSON, missing/invalid fields, enum errors, over-length fields, HTTP errors and interruption; add a separate opt-in live-provider test and document how to run it."
   **AI output.** `AiAssessmentServiceTest`, `LiveAiIT`, HTTP stub; test cases and documentation. Some generated tests were kept only after assertions matched the actual required behavior.
   **Team check.** `mvn verify`; 77 tests at final merge; the team's test record reports six REST Assured API tests passing in both MOCK and missing-key FALLBACK deployments; live output recorded without raw model text/keys. See `docs/testing.md`.

2. **Prompt (condensed, 2026-12-21).** "Review the audit/notification implementation and remove automatic frontend mocks; verify permissions, idempotent read, error handling and browser behavior."
   **AI output.** PR review recommendations and the verification findings recorded in PR #12 review and `docs/async-verification.md`. The team ran the full WildFly/H2 flow and cross-user checks.
   **Team decision.** Accepted core functionality. The reviewer diagnosed a JDK 17 HTTP-client timing problem in the then-current opt-in integration test. The later test work package (#15, `93717fd`) replaced that harness with REST Assured and a separate `api-it` Maven profile; `docs/testing.md` records the resulting API tests passing in both AI modes.

3. **Review of PR #11 (AI integration).** The reviewer checked the AI code, tests, live-call evidence and redaction; ran 73 unit tests, deployed to WildFly and submitted a ticket through a local OpenAI-compatible stub. At review time the recorded real external call preceded the redaction revision; on 2026-12-22 the post-redaction `LiveAiIT` returned `LLM` (summary length 51, suggestion length 105), and a full WildFly `/api/tickets` call returned `aiMode=LLM` with `aiModel=DeepSeek-V4.1-Flash`. The follow-up is therefore verified.

4. **Review of PR #13 (UI copy/badge).** The reviewer's Playwright check confirmed the hidden-badge fix and the copy review; see Stage 3 item 5. The change was merged as `e1db11a`.

5. **Review of PR #16 (containerization).** The reviewer identified that the datasource scripts used the non-existent `test-connection-in-datasource` operation, which would stop the entrypoint before WAR deployment, and that the README misdescribed H2 as persistent. The author changed both scripts to `test-connection-in-pool`, corrected the documentation, added an explicit PostgreSQL environment whitelist and cleaned the temporary CLI file. The reviewer re-ran the H2 script successfully on WildFly 31.0.1.Final and later exercised the Docker Compose + PostgreSQL stack; see `docs/report/SmartTicket_Final_Report.md` Section 5.4 and `docs/container-verification.md`. Merged as `954fff8`.

**Follow-up instructions rejected / revised.** The team rejected showing mock audit/notification data when the real endpoints returned errors, rejected trusting model-supplied `aiMode`/`aiModel`, and rejected claiming containerized or CI results before verification. The AI output was not accepted as proof by itself: build output, tests, HTTP-stub evidence and browser checks were required.

---

## Stage 5 — Delivery

**Goal.** Produce an honest, verifiable submission package: English report, English slides, user manual, demo, evidence and a clean repository.

**Key exchanges so far.**

1. **User instruction (excerpt, translated, 2026-12-21).** "Let's write the documentation first; Pang still needs quite a while."
   **AI contribution.** This draft of the English report, its figures (captured from the polished SPA), the stage-based evidence structure and a gap checklist.
   **Team decision.** Draft created on `docs/final-report`; all unconfirmed facts are bracketed placeholders. Team members must review before submission.

2. **User instruction (excerpt, translated, 2026-12-21).** "Use placeholders for the information that is not filled in yet."
   **AI action.** Team particulars and the final packaging commit ID were left as `[TO CONFIRM]` or `[TO BE ADDED]`; no personal data or unverified results were invented.

3. **Integration close-out (2026-12-22).** The documentation branch was rebased onto `954fff8`; the report was updated with 77 unit tests, six REST Assured API tests, the merged frontend polish (`e1db11a`), the test work (`93717fd`) and the verified Compose/PostgreSQL stack (`954fff8`). Docker verification was performed on the final merged code using a throwaway Compose project with mock AI settings; see `docs/container-verification.md`.

**Checks and evidence.** The draft was compared with the assignment PDF's required report order. Numerical claims (77 tests, 10 API paths, 54 AI tests) came from build output and repository inspection. All screenshot figures came from a browser run with no page errors. `docs/report/SmartTicket_Final_Report.md`; `docs/report/images/*.png`; `docs/ai-usage-log.md`; this file. First delivery-stage commit after the rebase: `0c65b0d`.

**Final delivery.** The team supplied its particulars (names, matriculation numbers, e-mail, phone) for the report. The final report is `docs/report/SmartTicket_Final_Report.pdf`; the English presentation is `docs/report/SmartTicket_Final_Presentation.pdf` with the editable `.pptx` and speaker script beside it. The two-folder submission ZIP and release tag `v1.0.0` complete the delivery. Pang Leming's Trae entries for the SPA and containerization work were added in `efb8ab4` and merged into this reconciled branch.

**Record note.** The chronological log records AI use by all three members: Sun Mingkun and Lei Kai (DeepSeek Harness / OpenAI Codex), and Pang Leming (Trae GLM-5.3-Flash for the SPA and containerization, including review revisions).

---

## Record notes

1. **Frontend/deployment AI usage.** Pang Leming recorded his Trae usage for the SPA and containerization work in `docs/ai-usage-log.md`; his rows were added in commit `efb8ab4` and merged into the reconciled branch. The report's AI4SE section now describes these contributions and the team's review-driven revisions.
2. **Final packaging.** The first delivery-stage commit after rebasing is `0c65b0d` (report, figures and stage log). The final report, presentation and submission package are delivered with release tag `v1.0.0`.
3. **Live LLM re-check (resolved 2026-12-22).** After the redaction revision, `LiveAiIT` returned `LLM` and the full WildFly `/api/tickets` path returned `aiMode=LLM`, `aiModel=DeepSeek-V4.1-Flash`; evidence is in `docs/ai-live-evidence.md`.
