# Job Search Agent Platform

An AI-agent platform that automates the job-search lifecycle — **discovery → analysis →
resume tailoring → tracking** — built as a production-grade, event-driven, multi-service
system. Agents collaborate over Kafka (choreography); each agent uses an LLM via
[Spring AI](https://docs.spring.io/spring-ai/reference/) for its reasoning work.

Human-in-the-loop by design: agents *draft* resumes, cover letters, and outreach; a human
reviews and sends. Nothing is auto-submitted.

> **Engineering log:** [`docs/DECISIONS.md`](docs/DECISIONS.md) — locked decisions and their
> rationale, per-milestone status + remaining work, reconfigurations to do before deployment,
> and gotchas already hit. Read it first when picking the work back up.

Repo: <https://github.com/nkomalwar/job-search-platform>

## Architecture

```
Greenhouse + Lever ─▶ discovery-agent ──jobs.discovered──▶ analysis-agent ──jobs.analyzed──┐
                                                                                        │
              ┌──────── resume-agent ◀────────┬─────────────────────────────────────── ┘
              │                               │
        resume.drafted              recruiter-agent ──contacts.enriched──▶ networking-agent
              │                               │                                  │
              │                        contacts.enriched                  outreach.drafted
              │                               │                                  │
              └───────────────┬──────────────┴──────────────────────────────────┘
                              │
   jobs.discovered ──▶ market-intel-agent ──market.signal──────────────────┐
                              │                                             │
                              ▼                                             ▼
                  tracker-service  (Postgres CRM · REST + GraphQL · daily digest · market analytics)
                              │
                              ▼
              web/ React SPA  (review cockpit · pipeline board · market · agent activity)
```

Full plan (milestones, north-star 7-agent design, decisions):
`~/.claude/plans/nifty-kindling-sundae.md`.

### Modules

| Module            | Port  | Role |
|-------------------|-------|------|
| `common`          | –     | shared event contracts, canonical `Job` domain, LLM ports (`LlmAnalyst`, `ResumeWriter`, `RecruiterEnricher`, `NetworkingWriter`, `MarketAnalyst`) |
| `discovery-agent` | 8081  | polls Greenhouse + Lever public boards (via a `BoardSource` port), normalizes, publishes `jobs.discovered` |
| `analysis-agent`  | 8082  | Spring AI scoring → `jobs.analyzed` (M2) |
| `resume-agent`    | 8083  | Spring AI resume/cover-letter drafting → `resume.drafted` (M3) |
| `recruiter-agent` | 8085  | Spring AI recruiter/hiring-manager lead suggestions → `contacts.enriched` |
| `networking-agent`| 8086  | Spring AI outreach-message drafting → `outreach.drafted` |
| `market-intel-agent` | 8087 | Spring AI market extraction from `jobs.discovered` → `market.signal` (analytics, candidate-agnostic) |
| `tracker-service` | 8084  | Postgres CRM, REST + GraphQL, daily digest, market analytics |
| `web/`            | 5173  | React + TS SPA (M5) |

## Tech stack

Java 17 · Spring Boot 3.4 · Spring AI 1.0 (provider-abstracted: **Ollama for local dev**,
Anthropic / OpenAI by profile) · Spring Kafka · Spring Data JPA + Flyway · PostgreSQL ·
Redis (discovery dedup, `redis` profile) · Spring for GraphQL · Micrometer + Prometheus ·
Testcontainers.

The AI agents run against a **local Ollama** container by default (no API key, private,
free). Pull a model once after `docker compose up -d`:

```bash
docker exec -it js-ollama ollama pull llama3.1:8b
```

Switching to a hosted model later is a profile + key change, no code:
`--spring.profiles.active=anthropic` with `ANTHROPIC_API_KEY` set.

## Running locally

```bash
# 1. Bring up infra (Kafka + kafka-ui + Postgres + Redis + Prometheus + Grafana + Ollama)
docker compose up -d

# 2. Build everything
mvn clean install

# 3. Run a service (repeat per module, or from your IDE)
mvn -pl tracker-service spring-boot:run
```

Dev endpoints: kafka-ui `http://localhost:8080` · Prometheus `http://localhost:9090` ·
Grafana `http://localhost:3000` (anonymous admin; Agent Observability dashboard) ·
tracker GraphiQL `http://localhost:8084/graphiql` · actuator metrics
`http://localhost:<port>/actuator/prometheus`.

LLM API keys (M2+) are read from the environment — never commit them. See `.gitignore`.

### Candidate profile

The agents that reason *about a candidate* (analysis, resume, recruiter, networking) load a
Markdown profile at startup from `<agent>.profile-location`, which defaults to
`classpath:profile_context.md` — a copy bundled in each module's `src/main/resources` so the
services start with no extra setup. Point it at your own file to override:

```bash
mvn -pl analysis-agent spring-boot:run \
  -Dspring-boot.run.jvmArguments="-Danalysis.profile-location=file:../profiles/profile_context.md"
```

`profiles/` and `career/` are gitignored — they hold real personal data, and this repo doubles
as a public portfolio piece. Keep anything you don't want published out of the bundled
classpath copies, which *are* tracked.

## Status

- **M0 — Scaffold** ✅ monorepo, common contracts, infra compose, Flyway V1 schema
  (verified applying against real Postgres via Testcontainers).
- **M1 — Discovery agent** ✅ Greenhouse + Lever public-board adapters behind a `BoardSource`
  port, canonical normalization, dedup (in-memory default, Redis under the `redis` profile),
  `jobs.discovered` publisher, scheduled poll. Verified with WireMock
  (real HTTP round-trip) + context-boot tests.
- **M2 — Analysis agent** ✅ consumes `jobs.discovered`, scores fit/seniority/relocation via
  the `LlmAnalyst` port, publishes `jobs.analyzed`. Two adapters behind the port:
  `FakeLlmAnalyst` (deterministic, default profile — no key) and `SpringAiLlmAnalyst`
  (Ollama/Anthropic/OpenAI by profile). Verified with fake-analyst service tests + context boot.
- **M3 — Resume agent + Tracker API** ✅ `resume-agent` drafts a tailored resume + cover
  letter (Markdown) above a score threshold via the `ResumeWriter` port (fake + Spring AI
  adapters), publishing `resume.drafted`. `tracker-service` consumes all three topics into
  Postgres (idempotent, at-least-once safe), and exposes the API the M5 SPA consumes:
  - **GraphQL reads** — `jobs(page,size)` ranked by fit, `job(jobKey)`, `pendingDrafts`
    (nested analysis + artifacts + stage), at `/graphql` (`/graphiql` in dev).
  - **REST mutations** — artifact `approve`/`reject`/`edit`, application stage transition
    (`/api/...`); nothing is auto-sent (human-in-the-loop).
  - **Digest** — `GET /digest` renders the daily action list (top jobs + pending drafts) as
    Markdown.
  Verified with Testcontainers Postgres: full ingest→query→review→digest flow, idempotent
  redelivery, GraphQL query resolution, and REST mutation + error-mapping tests (11 tests).
- **M4 — Observability + hardening** ✅ every agent emits per-run telemetry through a shared
  Micrometer helper (auto-configured in `common`): an `agent.run` timer (agent/phase/outcome)
  and an `agent.tokens` counter (agent/model/type), exposed on `/actuator/prometheus`.
  - **Distributed tracing** — Brave bridge + Kafka observation propagate one `jobKey`'s
    `traceId`/`spanId` across all four services over record headers; trace ids appear in
    every log line.
  - **Agent-run read model** — each agent also publishes an `AgentRunEvent` to its own
    `agent.runs` topic (isolated so telemetry can't back-pressure the domain flow); the
    tracker persists it (idempotent on `eventId`) and exposes it over GraphQL —
    `agentRuns(jobKey)` (trace timeline), `recentRuns(limit)` (activity feed), and
    `agentMetrics` (per-agent token/latency/error rollup) — the read model behind the M5
    agent-activity screen.
  - **Dashboards** — Prometheus scrapes 8081–8087; Grafana (`http://localhost:3000`) is
    auto-provisioned with an agent-observability dashboard (throughput, latency, token cost,
    error rate).
  - Verified with a full-chain Testcontainers Postgres + embedded-Kafka test: real events
    published to real topics, tracker persists the whole graph **and** the agent-run
    telemetry (27 tests across the reactor).
- **M5 — React SPA UI** ✅ the `web/` single-page app — React 18 + TypeScript + Vite 6, MUI v6,
  TanStack Query (server state), React Router 6, `graphql-request` for reads + `fetch` for REST
  mutations, `@hello-pangea/dnd` for the Kanban, `react-markdown` for draft rendering. Four
  screens over the M3/M4 API:
  - **Daily Digest / Home** (`/`) — top-scored opportunities (score ≥ 70) + drafts awaiting review.
  - **Pipeline Kanban** (`/pipeline`) — 7 stage columns; drag a card to advance the stage (REST).
  - **Job detail** (`/jobs/:jobKey`) — analysis panel + per-job agent trace timeline + tabbed
    resume/cover-letter with an inline Markdown editor and Approve / Reject / Edit.
  - **Market** (`/market`) — aggregate market analytics: most-demanded technologies, hiring
    velocity by company, seniority/remote mix, and compensation ranges (added with Market Intel).
  - **Agent activity** (`/agents`) — per-agent metric cards + a live recent-runs table
    (auto-refresh 10s), backed by `agentMetrics` / `recentRuns`.

  Vite dev proxy forwards `/graphql`, `/api`, `/digest` → tracker-service (8084), so no CORS.
  Run it standalone:

  ```bash
  cd web && npm install && npm run dev   # http://localhost:5173
  ```

### Growing the agents (post-M5)

- **Recruiter Intel agent** ✅ `recruiter-agent` (8085) consumes `jobs.analyzed` and, for jobs
  above the same fit threshold as the resume agent, suggests recruiter / hiring-manager leads
  via the `RecruiterEnricher` port (fake + Spring AI adapters), publishing `contacts.enriched`.
  Leads are ToS-friendly, human-in-the-loop suggestions — role-based with LinkedIn *search*
  links, never scraped or fabricated. The tracker persists them (`Contact`, Flyway `V3`) and
  exposes `Job.contacts` over GraphQL; the job-detail screen shows a "Recruiter leads" card
  (strongest first). Prometheus scrapes 8085. Verified with service/context tests + the
  full-chain Kafka integration test extended to assert persisted, sorted contacts.
- **Networking agent** ✅ `networking-agent` (8086) consumes `contacts.enriched` and drafts one
  personalized outreach message per lead via the `NetworkingWriter` port (fake + Spring AI
  adapters), publishing `outreach.drafted`. Each draft is a LinkedIn note or an email (with a
  subject), grounded in the candidate profile — a human-in-the-loop suggestion to personalize and
  send yourself, never auto-sent. The tracker persists them (`Outreach`, Flyway `V4`) and exposes
  `Job.outreach` over GraphQL; the job-detail screen shows an "Outreach drafts" card with a Copy
  button. Prometheus scrapes 8086. Verified with service/context tests + the full-chain Kafka
  integration test extended to assert persisted drafts across both channels.
- **Market Intel agent** ✅ `market-intel-agent` (8087) — the 7th and final north-star agent —
  consumes the raw `jobs.discovered` stream (every posting is a market data point, regardless of
  candidate fit) and extracts a `MarketSignal` (demanded technologies, seniority band, remote
  policy, compensation range) via the `MarketAnalyst` port (fake + Spring AI adapters), publishing
  `market.signal`. Unlike the drafters it's **candidate-agnostic analytics**, not per-job work:
  the tracker persists signals into a **standalone** read model (`market_signal`, Flyway `V5`,
  keyed by `jobKey` — not the opportunity graph) and computes the rollup in memory, exposed over
  GraphQL as `marketIntel`. The SPA gains a top-level **Market** screen (top technologies, hiring
  velocity, seniority/remote mix, compensation ranges). Prometheus scrapes 8087. Verified with
  service/context tests + the full-chain Kafka integration test extended to assert the persisted
  signal and the aggregate rollup. **All 7 north-star agents are now shipped.**
- **Redis-backed discovery dedup** ✅ the discovery agent's `SeenJobRegistry` is a
  profile-swappable port: the default in-memory adapter (single instance, resets on restart) or,
  under the `redis` profile, a Redis-backed adapter that survives restarts and is shared across
  scaled-out discovery instances so they don't double-publish. The seen-check is an atomic Redis
  `GETSET` with a TTL (`discovery.dedup.ttl`, default 30d). Dedup stays an optimization — the
  tracker's unique `(source, external_id)` constraint is the real guarantee. Run it with
  `mvn -pl discovery-agent spring-boot:run -Dspring-boot.run.profiles=redis` (Redis is in compose).
  Verified with a Testcontainers real-Redis test.
- **Lever discovery source** ✅ discovery is now multi-source behind a `BoardSource` port
  (`name()` + `discover()`): `DiscoveryService` injects every `BoardSource` bean and iterates
  their normalized jobs, with no provider specifics of its own. Greenhouse is one implementation;
  **Lever** (`api.lever.co/v0/postings/{slug}?mode=json`, a bare JSON array) is the second. Add
  slugs under `discovery.lever.companies`; an absent block is a no-op. Adding a third source
  (Ashby/Workday) is just a new `BoardSource` + client + normalizer — `DiscoveryService` is
  untouched. Verified with normalizer unit tests + a WireMock HTTP round-trip.
