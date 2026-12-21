# AI4SE Evidence Files

This folder contains the machine-readable raw evidence referenced by Section 6 of `docs/report/SmartTicket_Final_Report.md`.

## Contents

- `stage-exchanges.md` — condensed key prompts, AI contributions, follow-ups, decisions and evidence, organised by stage. It complements the chronological working record in `docs/ai-usage-log.md`.
- `mvn-verify-output.txt` — output of `mvn -B -ntp clean verify` on the documentation branch (75 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS).
- `live-ai-recheck-2026-12-22.txt` — post-redaction real-provider re-check results (no key or raw response content).
- `git-show/git-show-<commit>.txt` — saved `git show` output for the commits cited in the report:
  - `8f4a4f0` — repository baseline, MVP scope and initial documentation
  - `621d3dc` — OpenAPI/Swagger and architecture updates
  - `919d00a` — merge of PR #1 (diff shown against its first parent)
  - `956b241` — authentication, ticket and approval backend (PR #9)
  - `cc98f4a` — same-origin SPA (PR #10)
  - `4ae8100` — OpenAI-compatible AI integration, redaction and fallback (PR #11)
  - `cb65ce4` — asynchronous audit and notifications, removal of frontend automatic mocks (PR #12)
  - `1eb6b7e` — frontend copy polish and unread-badge fix on the PR #13 branch (pending merge at the time of writing)
  - `ac6b3d1` — delivery-stage draft of this report, figures, stage log and build output

The `git show` outputs were generated with an explicit format that prints the commit hash, author name, date and subject, omitting author e-mail addresses. They include full diffs for the cited non-merge commits. The OpenAPI commits include the bundled Swagger UI assets, so those two evidence files are comparatively large. The merge commit `919d00a` is shown against its first parent.

## Pending evidence

- **Final packaging commit:** the first delivery-stage draft is `ac6b3d1`; the final documentation/packaging commit and its `git show` output will be added after team review.
- **Containerization/PostgreSQL:** deployment evidence will be added after issue #7 is verified. No container result is claimed in the current report draft.
- **Frontend/deployment AI usage:** `docs/ai-usage-log.md` does not yet contain entries from the frontend/deployment owner; the owner should confirm whether AI was used and add honest entries if so.
- **Frontend polish AI record:** the row added in PR #13 exists on the `fix/web-copy-and-unread-badge` branch but has not yet been merged into `main` at the time of writing.

## Generation

```text
git show --no-color --no-notes --format='commit %H%nAuthor: %an%nDate: %ad%nSubject: %s%n%n' --date=iso-strict <commit>
```

The merge commit was generated with `-m --first-parent` so that its diff is shown rather than only the commit header. The current working record is `docs/ai-usage-log.md`; this folder is its stage-oriented evidence companion.
