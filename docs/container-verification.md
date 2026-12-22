# Containerization and PostgreSQL Verification

**Date:** 22 December 2026 (Asia/Shanghai)  
**Code under test:** `main` at commit `954fff8` (PR #16) plus this documentation follow-up  
**Environment:** Windows host, Docker Engine 29.10.2, Docker Compose v2 (Compose project `smartticket-review16`)

## Test setup

A temporary git worktree was checked out at `954fff8`. Its `.env` was copied from `.env.example` and changed only to use a throwaway alphanumeric PostgreSQL password. The AI provider was left at `mock`; no real API key was used in this container test. The Compose project name was distinct from any other local containers.

This network could not reach Docker Hub directly (`registry-1.docker.io` timed out). The base images were therefore pulled through a registry mirror and locally tagged with the Dockerfile/Compose names:

- `docker.m.daocloud.io/library/postgres:16` → `postgres:16`
- `docker.m.daocloud.io/library/maven:3.9-eclipse-temurin-17` → `maven:3.9-eclipse-temurin-17`
- `quay.io/wildfly/wildfly:31.0.1.Final-jdk17` was pulled from Quay directly.

The application image was built from the PR's Dockerfile using BuildKit:

```text
docker buildx build --progress=plain --load -t smart-ticket:local .
```

The build completed through all stages, including the Maven build, PostgreSQL JDBC driver download and WildFly module registration. The Compose stack was then started with the locally built image:

```text
docker compose -p smartticket-review16 up -d --no-build
```

## Results

| Check | Result |
| --- | --- |
| Compose configuration validation | Passed (`docker compose config --quiet`, with a temporary `.env`; values not printed) |
| Entrypoint shell syntax | Passed (`bash -n docker/entrypoint.sh`) |
| PostgreSQL container health | `healthy` (`pg_isready`) |
| Application health | `healthy`; `GET /api/health` returned `{"service":"smart-ticket","status":"UP"}` |
| Boot sequence | Entrypoint waited for WildFly, registered `SmartTicketDS` from the Postgres template, copied the WAR; deployment log showed `WFLYSRV0010: Deployed "smart-ticket.war"` |
| Application/PostgreSQL state | `tickets=1`, `approvals=1`, `audit_logs=3`, `notifications=2` |

### API flow on the Compose stack

Using the demo accounts against `http://127.0.0.1:8080/`:

1. Employee login succeeded; a fictional ticket was submitted and returned `status=PENDING_APPROVAL`, `aiMode=MOCK`, `aiModel=mock-v1`, category `IT_SUPPORT`, priority `MEDIUM`, risk `LOW`.
2. Reading the same ticket as another employee returned `404`.
3. An employee approval attempt returned `403`.
4. Administrator approval succeeded: `status=APPROVED`, approval decision `APPROVE`, reviewer `Demo Admin`; repeating the decision returned `409`.
5. The employee audit timeline contained three entries in order: `TICKET_SUBMITTED → AI_ASSESSED → APPROVED`.
6. The employee notification for this ticket was present and unread; marking it read returned `204` and a subsequent list showed `read=true`.
7. Another employee querying the audit returned `404`.

### Persistence checks

- **`down` / `up` with the named volume kept:** `docker compose -p smartticket-review16 down` removed only the containers and network; the `smartticket-review16_pgdata` volume remained. `docker compose -p smartticket-review16 up -d --no-build` brought both services back to healthy. Re-login showed the ticket still `APPROVED`, the same approval comment, all three audit entries and the employee notification still marked read. The new app container registered the datasource again as expected on its fresh writable layer.
- **Application restart in the same container:** `docker compose -p smartticket-review16 restart app` brought the app back to healthy. The entrypoint logged `SmartTicketDS already configured; reusing it.` and ticket 1 was still `APPROVED` with its approval.
- The test project was removed with `docker compose -p smartticket-review16 down -v`; no containers, networks or volumes from the test project remained. The cached images were left locally for reuse.

## Notes

- The datasource script bug found during review (`test-connection-in-datasource` is not a valid WildFly 31 operation) was fixed in the reviewed commit to `test-connection-in-pool`; the H2 script was separately re-run successfully on a local WildFly 31.0.1.Final instance (`data-source add` and connection test both succeeded).
- A fresh machine with a different network may need a Docker registry mirror or HTTP(S) proxy for Docker Hub, as Docker Hub was unreachable directly in this verification environment.
