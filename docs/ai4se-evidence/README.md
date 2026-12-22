# AI4SE Evidence Files

This folder contains the machine-readable raw evidence referenced by Section 6 of `docs/report/SmartTicket_Final_Report.md`.

## Contents

- `stage-exchanges.md` — condensed key prompts, AI contributions, follow-ups, decisions and evidence, organised by stage. It complements the chronological working record in `docs/ai-usage-log.md`.
- `mvn-verify-output.txt` — output of `mvn -B -ntp clean verify` on the rebased documentation branch (77 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS).
- `live-ai-recheck-2026-12-22.txt` — post-redaction real-provider re-check results (no key or raw response content).
- `git-show/git-show-<commit>.txt` — saved `git show` output for the commits cited in the report:
  - `8f4a4f0` — repository baseline, MVP scope and initial documentation
  - `621d3dc` — OpenAPI/Swagger and architecture updates
  - `919d00a` — merge of PR #1 (diff shown against its first parent)
  - `956b241` — authentication, ticket and approval backend (PR #9)
  - `cc98f4a` — same-origin SPA (PR #10)
  - `4ae8100` — OpenAI-compatible AI integration, redaction and fallback (PR #11)
  - `cb65ce4` — asynchronous audit and notifications, removal of frontend automatic mocks (PR #12)
  - `e1db11a` — frontend copy polish and unread-badge fix (PR #13)
  - `93717fd` — REST Assured API tests and Maven `api-it` profile (PR #15)
  - `954fff8` — Docker Compose/PostgreSQL containerization (PR #16)
  - `0c65b0d` — first delivery-stage draft of this report after rebasing onto `954fff8` (figures, stage log and build output)
  - `efb8ab4` — Pang Leming's Trae AI-usage records for the SPA and containerization work

The `git show` outputs were generated with an explicit format that prints the commit hash, author name, date and subject, omitting author e-mail addresses. They include full diffs for the cited non-merge commits. The OpenAPI commits include the bundled Swagger UI assets, so those two evidence files are comparatively large. The merge commit `919d00a` is shown against its first parent.

Related evidence outside this folder:

- `docs/testing.md` — test matrix, reproduction steps and coverage limits (77 unit tests and six REST Assured API tests in both MOCK and missing-key FALLBACK setups).
- `docs/container-verification.md` — the 22 December 2026 Docker Compose + PostgreSQL verification (build, healthy services, API flow, persistence and restart).
- `docs/ai-live-evidence.md` — first live call and the 22 December 2026 post-redaction re-check.
- `docs/ai-usage-log.md` — chronological project-wide working record.

## Final delivery record

- **Final report:** `docs/report/SmartTicket_Final_Report.pdf` (with the Markdown source and figures in the same directory) and the English presentation `docs/report/SmartTicket_Final_Presentation.pdf` / `.pptx`. Release tag: `v1.0.0`.
- **Delivery-stage commits:** `0c65b0d` is the first rebased report/evidence draft; later documentation commits record the reconciled test counts, container verification and final report. The report's evidence index cites the commits behind every stage.
- **Frontend/deployment AI usage:** `docs/ai-usage-log.md` includes Pang Leming's Trae entries for the SPA (`2026-12-21`) and Docker/Compose work (`2026-12-22`), with the adoption, verification and review-revision notes. They were committed in `efb8ab4` and merged into the reconciled report branch.

## Generation

```text
git show --no-color --no-notes --format='commit %H%nAuthor: %an%nDate: %ad%nSubject: %s%n%n' --date=iso-strict <commit>
```

The merge commit was generated with `-m --first-parent` so that its diff is shown rather than only the commit header. The current working record is `docs/ai-usage-log.md`; this folder is its stage-oriented evidence companion.
