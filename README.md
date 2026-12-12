# Garuda — AI-assisted software delivery platform

**From business need to reviewed, working code.** A client submits a requirement; Garuda's AI agents take it through a
business requirements document (BRD), technical design, estimate and delivery plan, then an **AI developer agent writes
the code as GitHub pull requests**. People review and approve every stage, and **Garuda never merges** — a human does.

![Garuda sign-in](docs/images/garuda-sign-in.png)

Built with **Java 21, Spring Boot, Spring Security, PostgreSQL (row-level security), React + TypeScript**, deployed with
Docker Compose (local and Google Cloud). Personal project by [Tataji Gulamajji](https://github.com/tony079).

## How it works

```mermaid
flowchart LR
    R[Requirement<br/>+ documents] --> B[BRD<br/>BA agent]
    B --> D[Technical design<br/>Architect agent]
    D --> E[Estimate<br/>Estimation agent]
    E --> P[Delivery plan<br/>Planning agent]
    P --> I[GitHub Issues]
    I --> C[Development<br/>Developer agent]
    C --> PR[Pull request]
    PR -->|human review & merge| M[(Delivery branch)]
```

| Stage | AI does | People do |
|---|---|---|
| **Requirement** | — | Write it, attach documents (virus-scanned), pick the environment |
| **BRD** | Analyses documents and existing code, asks clarifying questions, drafts the BRD; every claim is checked against evidence (file and line) | Answer questions, review, approve |
| **Technical design** | Proposes components, APIs, data changes, migration and test plan | Technical Approver reviews and approves |
| **Estimate** | Breaks the design into work items with low/likely/high effort; flags gaps and implausible figures | Estimator adjusts, BRD Approver approves |
| **Delivery plan** | Epics and user stories with acceptance criteria, in dependency order; pushed to **GitHub Issues** | Review, approve, push |
| **Development** | Codes each story in an isolated sandbox (read, edit, build, test), then opens a **pull request** | Review and **merge** in GitHub; the next story starts from the merged code |

## Engineering highlights

- **Multi-tenant by construction.** Every tenant table has `tenant_id` and **forced PostgreSQL row-level security**. The
  tenant comes only from the server-side session and is set per transaction (`set_config(..., true)`), so a pooled
  connection can never leak it; project-level access is enforced by RLS policies too.
- **Security.** Server-side sessions (HttpOnly, SameSite=Strict cookies, absolute timeout), CSRF tokens, **Argon2id**
  passwords, **TOTP two-factor** for admins and staff, login throttling, append-only audit history, two-person approval
  for sensitive staff actions.
- **Reliable background work.** Transactional outbox plus a PostgreSQL job queue with leases, heartbeats, fencing,
  bounded retries with backoff and dead-lettering; long AI jobs run in a separate worker process.
- **Model gateway.** One place for every LLM call: prompt registry with versions, JSON-schema-validated outputs,
  **tool calling** (Azure OpenAI Responses API / Anthropic), cost tracking and budgets per organisation and requirement.
- **Safe AI developer agent.** Code runs in a sandbox container with no credentials and egress limited to package
  registries; the agent cannot touch CI configuration; work is committed only to `garuda/...` branches; unfinished work is
  kept on a draft pull request and resumed on retry; stories run one at a time so pull requests do not conflict.
- **Modular monolith.** Modules (`identity`, `tenancy`, `requirement`, `businessanalysis`, `modelgateway`, `queue`,
  `sourcerepo`, `sandbox`, …) talk only through their `api` packages, enforced by **ArchUnit** tests. Schema changes
  are Liquibase migrations run by a separate, privileged process; the API runs as a restricted database role.

## Run it locally

Requirements: Docker with Compose v2.

```bash
cp .env.example .env
```

Replace every placeholder in `.env` (passwords: `openssl rand -hex 24`; `SDLC_STORAGE_KEY` and `SDLC_MFA_KEY`:
`openssl rand -base64 32`). Then:

```bash
docker compose up --build
```

Open <http://localhost:8080/o/acme/login> and sign in as `alice@acme.test` with the `SDLC_DEV_SEED_PASSWORD` from
`.env` (the development seed creates the organisations `acme` and `globex`). The AI stages need a model provider
(`SDLC_MODEL_*` in `.env`) and the GitHub integration a GitHub App (`SDLC_GITHUB_*`); without them the app runs and the
AI work waits.

Deploying to a Google Cloud VM with HTTPS: [`deploy/gcp/README.md`](deploy/gcp/README.md).

## Develop and test

Backend (needs PostgreSQL 16 — Testcontainers when Docker is available, or a superuser URL):

```bash
cd backend && ./mvnw verify
```

```bash
cd backend && SDLC_TEST_ADMIN_JDBC_URL=jdbc:postgresql://localhost:5432/postgres SDLC_TEST_ADMIN_USER=postgres SDLC_TEST_ADMIN_PASSWORD=... ./mvnw verify
```

Frontend:

```bash
cd frontend && npm ci && npm run lint && npm run typecheck && npm test && npm run build
```

Frontend against a local API (proxied, single origin):

```bash
cd frontend && SDLC_API_URL=http://localhost:8080 npm run dev
```

## Repository layout

| Path | Contents |
|---|---|
| `backend/` | Java 21, Spring Boot, Maven — the API and the worker (same image, different profiles) |
| `backend/src/main/resources/db/changelog/` | Liquibase schema, applied only by the `migrate` process |
| `backend/src/main/resources/prompts/` | Versioned prompts for the AI agents |
| `frontend/` | React 19, TypeScript, Vite |
| `devbox/`, `devbox-proxy/` | The AI developer agent's sandbox and its registry-only egress proxy |
| `db/bootstrap/` | Database roles and schemas, run once by the PostgreSQL superuser |
| `deploy/gcp/` | Google Cloud pilot deployment (Compose override, Caddy HTTPS, backups) |
| `docs/` | Product requirements, architecture, decisions, operations runbooks |

## Documentation

- Architecture: [`docs/architecture/`](docs/architecture/) — start with
  [`system-overview.md`](docs/architecture/system-overview.md) and the
  [developer agent](docs/architecture/garuda-developer-agent.md)
- Decisions: [`docs/decisions/decision-register.md`](docs/decisions/decision-register.md)
- Operations: [`docs/operations/`](docs/operations/)

## Status

A working pilot: the full flow from requirement to merged pull requests runs end to end (a real project has been
delivered through it wave by wave). Not yet production-hardened: production mode needs a managed key service and secrets
store (Cloud KMS / Secret Manager adapters are the next step) — see
[`docs/operations/production-deployment.md`](docs/operations/production-deployment.md).
