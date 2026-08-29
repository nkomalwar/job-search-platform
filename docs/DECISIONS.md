# Decisions, Rationale & Roadmap

The durable engineering log for the job-search agent platform. Purpose: **no context is
lost between working sessions.** It records *why* things are the way they are, what is done,
what to do next in each stage, and what to revisit/reconfigure later.

> Companion docs: the approved plan at `~/.claude/plans/nifty-kindling-sundae.md` (north-star
> scope + milestones) and `README.md` (user-facing status). This file is the *engineering
> memory* — decisions and forward-looking work items — and should be updated at the end of
> every substantial change.

_Last updated: 2026-07-24 (Lever discovery source via BoardSource port; Redis dedup; all 7 agents shipped)._

---

## 1. Locked decisions (in force unless explicitly revisited)

These were agreed with the user and constrain all future work. Changing one is a deliberate
act, not a drift — note it in §6 (Change log) if you do.

| # | Decision | Rationale | Revisit trigger |
|---|----------|-----------|-----------------|
| D1 | **Walking skeleton first** — thin end-to-end (3 agents + tracker), then grow to 7 agents. | De-risks the architecture; proves the spine before breadth. | After M5 UI proves the loop, start adding agents (Recruiter Intel first). |
| D2 | **Spring AI on the JVM** for the agent layer. | Matches the user's Spring Boot / microservices strength; portfolio coherence. | Only if Spring AI 1.0 GA breaks the M5-era API badly. |
| D3 | **Human-in-the-loop only** — agents *draft*; nothing is auto-sent. No LinkedIn automation, no auto-apply. | Avoids ToS/ban risk; keeps the human in control. | Never relax without explicit user sign-off. |
| D4 | **Provider-abstracted LLM**, local **Ollama in Docker** as the dev default; fake deterministic adapters for tests (no API key). | Private, free, offline-capable dev; provider swap = Spring profile + property. | Swap to Anthropic/OpenAI per-agent when quality demands it (profile only). |
| D5 | **Kafka choreography** between agents; **tool-calling inside** each agent. | The dual pattern is the portfolio differentiator (distributed systems + AI). | — |
| D6 | **PostgreSQL + Flyway** (`ddl-auto: validate`; schema owned by Flyway, never Hibernate). | Production-grade persistence; migrations are the source of truth. | — |
| D7 | **React SPA is M5**, built after the M0–M4 backend spine. Markdown digest is the interim surface. | Backend contract must be proven before the UI consumes it. | — |
| D8 | Resume drafts are **Markdown**, carried **inline** in `resume.drafted` (not cross-service DB writes). | Each service owns its datastore; drafts are small. | If drafts grow large or binary (PDF), move to object storage + reference. |
| D9 | Digest = **REST endpoint returning Markdown** (`GET /digest`). Channel (email/Slack/Telegram) deferred. | Simplest useful surface; pluggable later. | Pick a push channel when the user wants proactive delivery. |
| D10 | **At-least-once delivery** everywhere → every consumer is **idempotent** (dedup on `eventId`, upsert/update-in-place). | Kafka redelivery is a given; correctness must not depend on exactly-once. | — |
| D11 | Java **17** (Corretto), Spring Boot **3.4.2**, Spring AI **1.0.0-M5**, groupId `com.nkomalwar`, base pkg `com.nkomalwar.jobsearch`. | Floor required by Spring AI 1.0; matches installed toolchain. | Java 21 is a no-blocker upgrade; Spring AI GA upgrade — see §5. |

### Security constraints (hard)
- LLM API keys via env / `.envrc` only — **never commit**.
- The secret-protection hook blocks reading `.env`/`.envrc`. **Do NOT** set
  `CLAUDE_HOOKS_DISABLE_SECRET_PROTECTION=1` to override it.

---

## 2. Architecture decisions & their rationale (as-built)

### Modules & topology
- Maven multi-module monorepo. Each `*-agent`/service is its own `@SpringBootApplication`,
  own port, own `application.yml` (mirrors the user's `event-driven-saga` repo).
- Ports: `discovery-agent` 8081 · `analysis-agent` 8082 · `resume-agent` 8083 ·
  `tracker-service` 8084 · `recruiter-agent` 8085 · `networking-agent` 8086 ·
  `market-intel-agent` 8087 · `web` (M5) 5173.
- `common` is a **non-runnable library**: shared event contracts, canonical domain, hexagonal
  LLM ports, and the shared telemetry helper.

### Events & topics
- Domain events are a **sealed** `JobSearchEvent` hierarchy with Jackson
  `@JsonTypeInfo`/`@JsonSubTypes` polymorphism; every event carries `eventId`, `occurredAt`,
  and the correlation key `jobKey`.
- Topics (centralized in `Topics.java`): `jobs.discovered` → `jobs.analyzed` →
  `resume.drafted`, plus the standalone `agent.runs` telemetry topic.
- **`AgentRunEvent` is deliberately NOT part of the sealed domain hierarchy** — it's
  cross-cutting observability, standalone, on its own topic, so a slow/failed telemetry
  consumer can never back-pressure the business flow.

### Hexagonal LLM abstraction
- Ports `LlmAnalyst` / `ResumeWriter` live in `common`; agents depend on *our* interface, not
  Spring AI. Adapters wrap `ChatClient`.
- **`UsageAware` is a separate capability interface** (also in `common`) so token-usage
  capture doesn't pollute the pure ports. Spring AI adapters implement it via a
  **ThreadLocal** the service reads immediately after the call. Fake adapters don't implement
  it → they simply produce plain OK telemetry with no token counts.
- Structured output uses Spring AI's `.call().responseEntity(Type.class)`, which returns both
  the parsed entity **and** the `ChatResponse` (needed for token usage).

### Telemetry (M4)
- One shared helper, **auto-configured in `common`** (chosen over per-agent boilerplate):
  `AgentTelemetry.record(...)` and `.recordLlm(...)` time the work, emit metrics, and publish
  an `AgentRunEvent`. Registered via
  `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` with
  `@AutoConfigureAfter(KafkaAutoConfiguration.class)`.
- `common` carries Spring deps (`spring-kafka`, `spring-context`, `spring-boot-autoconfigure`,
  `micrometer-core`) at **`provided` scope** so it stays a library, not a runnable app.
- Metrics: `agent.run` **timer** (tags `agent`/`phase`/`outcome`) →
  `agent_run_seconds_{count,sum,max}`; `agent.tokens` **counter** (tags `agent`/`model`/`type`
  where type ∈ {prompt, completion}) → `agent_tokens_total`. Exposed on
  `/actuator/prometheus`.
- Telemetry publishing is **best-effort** (swallows exceptions) so it can never fail agent
  work.

### Tracing (M4)
- `micrometer-tracing-bridge-brave` in all four services; Kafka `template`/`listener`
  `observation-enabled: true`, `management.tracing.sampling.probability: 1.0` (dev), and a log
  pattern that prints `traceId`/`spanId`. One `jobKey`'s flow is a single trace across
  services (ids propagate over Kafka record headers).
- **No trace *backend* yet** (no Tempo/Zipkin/Jaeger) — ids are in logs only. See §5.

### Tracker read/write split
- `TrackerService` = write side (idempotent ingests, advance-only stage transitions).
- `JobQueryService` = read side (assembles `JobView` read-models). `AgentRunService` holds
  both the idempotent `ingest` and the agent-run read queries (small, cohesive).
- **GraphQL for reads** (`/graphql`, `/graphiql` in dev), **REST for mutations** (`/api/...`).
  GraphQL `Instant` is a hand-rolled scalar (`GraphQlConfig`).
- Agent-run GraphQL surface: `agentRuns(jobKey)`, `recentRuns(limit)`, `agentMetrics`.

### Persistence idempotency patterns (learned the hard way — see §7)
- Re-analysis **updates the analysis row in place** (`AnalysisEntity.update(...)`) rather than
  replacing it — orphan-removal would insert-before-delete and violate `uq_analysis_job`.
- `agent_run` dedups on a `uq_agent_run_event` unique constraint over `event_id`.
- `job` dedups on `uq_job_natural_key` (source + external id).

---

## 3. Milestone status & the work that remains

### ✅ M0 — Scaffold
Parent pom, `common`, `docker-compose.yml` (Kafka + Zookeeper + kafka-ui + Postgres +
Prometheus + Ollama; Grafana added in M4), Flyway V1 schema, shared event base + canonical
`Job`, health endpoints. Verified: Flyway V1 applies against real Postgres (Testcontainers).

### ✅ M1 — Discovery agent
Greenhouse **and Lever** public-board adapters (config-driven company slugs) behind a
`BoardSource` port, canonical normalization, dedup (in-memory default / Redis profile),
`jobs.discovered` publisher, scheduled poll. Verified with WireMock + context boot.
- **Revisit:** ~~dedup is in-memory~~ ✅ Redis profile shipped. ~~Add Lever as a second
  source~~ ✅ shipped (see §6). Still: more sources (Ashby/Workday) and a per-source
  `poll-cron` (all sources share one cron today).

### ✅ M2 — Analysis agent
Consumes `jobs.discovered`, scores fit/seniority/relocation via the `LlmAnalyst` port,
publishes `jobs.analyzed`. `FakeLlmAnalyst` (default, no key) + `SpringAiLlmAnalyst`
(Ollama/Anthropic/OpenAI by profile). Verified with fake-analyst service tests + context boot.
- **Revisit:** `overallScore()` is a **fixed weighted blend** (0.45 resume / 0.35 seniority /
  0.20 relocation) in `AnalysisResult` — make weights configurable if the ranking feels off.
  Profile context is loaded from `classpath:profile_context.md`; wire the real profile for live
  runs. No prompt-injection hardening on JD text yet.

### ✅ M3 — Resume agent + Tracker API
`resume-agent` drafts Markdown resume + cover letter above threshold via `ResumeWriter` port
(fake + Spring AI). `tracker-service` persists all topics into Postgres (idempotent), exposes
GraphQL reads + REST mutations + `GET /digest`. Verified with Testcontainers (11 tests).
- **Revisit:** artifact versioning **appends** a new version on every redraft — no pruning.
  Digest thresholds (`tracker.digest.score-threshold: 70`, `max-jobs: 20`) are static. No
  auth on any endpoint yet.

### ✅ M4 — Observability + hardening (just completed)
Per-agent Micrometer telemetry via the shared `common` helper; Brave tracing + Kafka
observation across all four services; `agent.runs` topic + tracker persistence + GraphQL read
model (`agentRuns`/`recentRuns`/`agentMetrics`); Grafana auto-provisioned with an
agent-observability dashboard; full-chain Testcontainers + embedded-Kafka integration test.
**27 tests green across the reactor.**
- **Left undone in M4 (do when needed):**
  - No trace **backend** — add Tempo (or Zipkin) to compose + `management.otlp.tracing` /
    zipkin endpoint so traces are viewable, not just log-correlated.
  - Sampling is **1.0** (dev). Dial down + make env-driven before any real deployment.
  - No **DLQ / error-handling policy** on Kafka listeners — a poison message retries with the
    default handler. Add a `DefaultErrorHandler` + dead-letter topic and decide retry/backoff.
  - `agent.tokens` has **no cost ($) dimension** — only raw token counts. Add a
    price-per-model mapping if cost reporting is wanted (currently free via Ollama, so low
    priority).
  - Grafana dashboard is **not screenshotted/exported to portfolio assets** yet.
  - No **alerting** (Prometheus alert rules / Alertmanager).

### ✅ M5 — React SPA UI (just completed)
`web/` module: React 18 + TypeScript + Vite 6, TanStack Query (server state), React Router 6,
**MUI v6** (component kit — chosen by the user over shadcn), `graphql-request` for reads +
`fetch` for REST mutations, `@hello-pangea/dnd` for the Kanban drag, `react-markdown` for draft
rendering. Vite dev proxy forwards `/graphql`, `/api`, `/digest` → tracker-service (8084), so
**no CORS**. Builds clean (`tsc -b && vite build`); dev server serves on 5173.

**Decisions taken during M5:**
- **MUI v6** uses `Grid2` (import `Grid2 as Grid`) for the `size={{xs,md}}` prop — the legacy
  `Grid` rejects it. If MUI 7 lands, `Grid2` becomes `Grid`.
- `web/` is **npm-only, outside the Maven reactor** (not added to the parent pom) — the JVM
  build stays pure; the SPA is built/served with npm.
- **No auth** (dev-only, localhost) — deferred, consistent with the backend.
- API types are **hand-written** in `src/api/types.ts` to mirror the GraphQL schema + REST DTOs
  — no codegen, so **schema drift is a manual hazard** (noted in the file header).
- Query keys + mutation invalidation: artifact actions invalidate `['job', jobKey]` + `['jobs']`;
  stage transition invalidates the same. Agent-activity queries `refetchInterval: 10s`.

**Screens built (all four the user prioritized):**
1. **Daily Digest / Home** (`/`) — top opportunities (score ≥ 70, mirrors the digest threshold)
   + drafts awaiting review. Backed by GraphQL `jobs`.
2. **Pipeline Kanban** (`/pipeline`) — 7 stage columns, drag a card → REST stage transition;
   click opens detail.
3. **Job detail / review cockpit** (`/jobs/:jobKey`) — analysis panel + agent trace timeline +
   tabbed resume/cover-letter with inline Markdown editor and Approve/Reject/Edit (REST).
4. **Agent activity** (`/agents`) — per-agent metric cards + recent-runs table, backed by
   `agentMetrics`/`recentRuns`; per-job timeline reused on the detail page via `agentRuns`.

**Left undone in M5 (do when needed):**
- **Settings screen** not built (target slugs, threshold, provider per agent, digest channel) —
  needs backend config-write endpoints first (none exist yet).
- **Follow-ups due** on the digest home is not implemented — no follow-up/next-action data in
  the model yet.
- **`pendingDrafts` GraphQL query is unused** — Home derives drafts from `jobs[].artifacts`
  instead (one query feeds the whole page). Switch if the job list grows large.
- Single **760 kB JS bundle** — no code-splitting/lazy routes yet (Vite warns at 500 kB).
- **No frontend tests** (no Vitest/RTL/Playwright) and no CI for `web`.
- Recruiter/outreach tabs are **not stubbed** — add when those agents land.
- Not wired into `docker compose` (no Node service) — run with `npm run dev`.

### Then grow (post-M5, per the plan)
~~Recruiter Intel~~ ✅ → ~~Networking~~ ✅ → ~~Market Intel~~ ✅ → ~~Redis (dedup)~~ ✅ →
~~more sources (Lever)~~ ✅. Each new agent adds a topic, a tab/column in the UI, and (for free) telemetry via the
shared helper. **Recruiter Intel** (`recruiter-agent` :8085, `contacts.enriched`, job-detail leads card),
**Networking** (`networking-agent` :8086, `outreach.drafted`, job-detail outreach card), and
**Market Intel** (`market-intel-agent` :8087, `jobs.discovered` stream → `market.signal` →
salary/hiring-velocity analytics, top-level "Market" screen) all shipped — see §6. **All 7
north-star agents are now built.** Unlike the drafters, Market Intel is an analytics/aggregation
agent (candidate-agnostic) and owns its own standalone read model (`market_signal`, keyed by
`jobKey`, not a FK to `job`). **Redis-backed discovery dedup shipped** (see §6) — the
`SeenJobRegistry` is now a profile-swappable port (in-memory default, Redis under the `redis`
profile). **A second discovery source (Lever) shipped** (see §6) behind a `BoardSource` port —
discovery is now genuinely multi-source, not Greenhouse-shaped. Remaining grow items are the
pre-deployment hardening list (§5) plus optional further sources (Ashby/Workday).

---

## 4. Testing conventions (keep consistent)
- Unit: JUnit 5 + Mockito; deterministic fake LLM adapters (no key, no network).
- HTTP adapter: WireMock (real HTTP round-trip).
- Integration: Testcontainers Postgres; `@EmbeddedKafka` for the full-chain test.
- GraphQL: `@AutoConfigureGraphQlTester` (mock-based — **no WebFlux/WebClient on the
  classpath**, so `HttpGraphQlTester` fails; use the mock tester).
- Integration test classes are `@Transactional` for per-method rollback (prevents stage/state
  leaking across methods).
- Cross-topic tests must respect **causal ordering** — stage sends and `await()` each stage;
  don't fire all topics at once (independent listener containers race and can double-insert).
- The tracker's non-Kafka tests point `spring.kafka.bootstrap-servers` at a dead port
  (`localhost:59092`) so listener beans init but never connect.

---

## 5. Reconfigurations to do before any real/unattended deployment
- **Spring AI GA upgrade** (from 1.0.0-M5): the `Usage` API and structured-output methods have
  churned across milestones — expect `getGenerationTokens()` and `responseEntity(...)` to move.
  Re-verify the adapters (`SpringAiLlmAnalyst`, `SpringAiResumeWriter`).
- **Tracing backend** (Tempo/Zipkin) + lower sampling + env-driven config.
- **Kafka hardening:** DLQ + `DefaultErrorHandler` with backoff; explicit consumer
  `max.poll` / concurrency tuning; topic partition counts (currently dev defaults).
- ~~**Persistent discovery dedup** (Redis/Postgres) replacing the in-memory set.~~ ✅ Done — the
  `SeenJobRegistry` is a profile-swappable port; the `redis` profile backs it with Redis (durable,
  multi-instance, TTL'd). In-memory remains the default. See §6.
- **Secrets management** for real provider keys (env today; vault/secret-store later).
- **AuthN/Z** on tracker endpoints before exposing beyond localhost.
- **Compose → real infra**: compose is dev-only (infra + Ollama; services run from IDE/CLI).
  Containerizing the services + a deploy target is a separate, later effort.

---

## 6. Change log (append at each substantial change)
- **2026-08-29 — Published to GitHub as a public repo.**
  <https://github.com/nkomalwar/job-search-platform> (`main`). The working tree had **no git
  history at all** until now, so this is `git init` + one initial commit of 191 files, pushed
  with `gh`. Notes for future work:
  - **Two GitHub identities exist** — `gh` CLI is logged in as `niteshkomalwar`, but this repo
    lives under **`nkomalwar`**. Push with the `GH_TOKEN` from `/Users/e24271/Personal/.envrc`
    (that token is `nkomalwar`'s); the repo-local `user.email` is set to `n7komalwar@gmail.com`
    from `/Users/e24271/Personal/.gitconfig-personal` so the work email never lands in a commit.
  - **Privacy decision (user's call, after the alternative was offered):** the four bundled
    `*/src/main/resources/profile_context.md` copies are byte-identical to the gitignored
    `profiles/profile_context.md` and are **tracked**, so the real profile is public. Offered to
    swap them for a sanitized sample; declined — keep the real info. Only the child's name was
    removed (from all five copies, source included, so a re-copy can't reintroduce it). This was
    done by amending the initial commit + force-push, since the repo was one commit old with no
    forks. See ROADMAP §Guardrails/Privacy. Final state: the four **tracked** copies drop the
    `One son…` line entirely (matching the user's own web-UI edit); the **gitignored**
    `profiles/profile_context.md` keeps the line minus the name, so the agents still see the
    relocation-relevant context.
  - **Gotcha — the repo can now be edited from two places.** Mid-push the user hand-edited the
    four files in the GitHub web UI (`5f1abb6`), which a force-push then clobbered. `git fetch`
    before any force-push here, and prefer `--force-with-lease` (it caught the stale ref).
  - **Gotcha — `git push` picks the wrong identity.** The global `credential.helper osxkeychain`
    answers before any URL-scoped helper and returns `niteshkomalwar` → `403 Permission to
    nkomalwar/… denied`. Push with the helper chain reset:
    `git -c credential.helper= -c credential.https://github.com.helper='!gh auth git-credential'
    push`, with `GH_TOKEN` sourced from `/Users/e24271/Personal/.envrc`.
  - `web/tsconfig.tsbuildinfo` was staged by the initial `git add -A` → added `*.tsbuildinfo`
    to `web/.gitignore`.
  - README gained a **Candidate profile** section documenting the
    `<agent>.profile-location` override (the classpath copy is only the zero-setup default).
- **2026-07-29 — Track A (get interviews) + verified career timeline.** User split work into
  Track A (resumes/LinkedIn — high priority, next 2–3 wks) and Track B (Career OS — long-term),
  and shared the authoritative LinkedIn export (`~/Downloads/Profile.pdf`). Read it and **captured
  the full 11-yr timeline as verified entities** in `career/experience/timeline.yaml` (Cumulus
  2015–20 → Synechron 2020 → Morgan Stanley 2020–22 → upGrad 2022–23 → Walker Digital 2023–24 →
  LearningMate 2024–present) + `career/achievements/metrics.yaml` (the quantified "gold": 65→42
  microservices, ~40% API latency, 1000 concurrent users, 8→140+ deploys/mo, ~20% cloud cost, ~45%
  recon time, 200 recons/hr @ 50GB, 2GB/min @ <100ms). Updated `profile/personal.yaml` with
  verified contact/education/LinkedIn (superseded the old placeholder `learningmate.yaml` +
  `learningmate.company.yaml` — deleted). **Generated resumes** in `career/resumes/`: `master.md`
  (4–5pg source of truth, `[CONFIRM: …]` markers on gaps) → three 2-page ATS variants
  (`engineering-manager.md`, `principal-engineer.md`, `lead-backend-engineer.md`), each re-weighted
  for its target. Rendered all three to **`.docx`** via pandoc (ATS-preferred) in
  `career/resumes/docx/`. Added `career/linkedin/about.md` (headline + About + optimization
  checklist). Title note: LinkedIn role = "Senior Software Engineer Team Lead", headline = "Senior
  Technology Lead" — resumes use leadership-framed titles per target; flagged for user. Validated:
  40 entities, no dup ids, no dangling refs (only expected forward `project_*` refs for Phase 3),
  schema valid. Everything traces to the LinkedIn source — nothing fabricated; gaps left as
  `[CONFIRM]`/placeholder.
- **2026-07-28 — Career OS framework (Workstream B, Phase 1 framework).** Upgraded `career/` from
  a flat folder of notes into a **schema-driven, AI-native knowledge graph** (per an expanded
  vision the user brought from ChatGPT). Added: `career.schema.json` (JSON-Schema contract for
  `profile`/`company`/`experience`/`project`/`skill`/`achievement`/`story` entities, each with a
  stable typed `id`, a `provenance` enum — `verified`/`placeholder`/`inferred` — and explicit
  `related_*` id arrays so the KB is queryable as a graph, not prose); `AGENTS.md` (the
  never-invent rules + id/relationship/ATS conventions any agent — Claude/Codex/Gemini or the
  platform's own resume-agent — must follow); `_templates/` (paste-ready entity files with ids +
  provenance pre-set); a `prompts/resume.md` generation prompt. Migrated the existing seeded files
  (`profile/personal.yaml`, `experience/learningmate.yaml` + new `learningmate.company.yaml`,
  `profile/skills.yaml`) into the schema — added `kind`, stable ids, provenance flags, and
  relationship links. **No fabrication:** content still comes only from the vetted
  `profiles/profile_context.md`; everything unconfirmed is an explicit `placeholder`. Verified all
  YAML parses, schema is valid JSON, and every `related_*` link resolves (no dangling refs). The
  rich career *content* (150+ facts ChatGPT claims) must come from the user — this session built
  the fabrication-free framework so dropping that content in is trivial. Deliberately did NOT
  record OTK-v2/Careem/team-of-7/regions specifics — those appeared inside an illustrative example
  in the user's message, not as stated facts.
- **2026-07-24 — Lever discovery source (grow step: more sources).** Introduced a `BoardSource`
  port (`name()` + `List<Job> discover()`) so `DiscoveryService` is provider-agnostic: it injects
  `List<BoardSource>` and iterates each source's normalized `Job`s → dedup → publish, with no
  Greenhouse specifics left in it. Wrapped the existing Greenhouse fetch+normalize as
  `GreenhouseBoardSource`, then added `LeverBoardSource` as the trivial second source. Lever's
  public postings API (`GET api.lever.co/v0/postings/{slug}?mode=json`) returns a **bare JSON
  array** (unlike Greenhouse's `{jobs:[…]}` object), so `LeverClient` decodes into a
  `List<LeverPosting>` via `ParameterizedTypeReference`; `LeverNormalizer` maps title from `text`,
  prefers `descriptionPlain` over HTML `description`, reads location from `categories.location`,
  and treats `createdAt` as epoch millis. The shared RestClient bean was renamed
  `greenhouseRestClient` → `boardRestClient` (reused by both clients). Config: `discovery.lever.*`
  (base-url + companies); an absent block yields an empty company list (no-op source) via a
  null-safe accessor on `DiscoveryProperties`. Tests: `LeverNormalizerTest` (5 mapping cases),
  `LeverBoardSourceWireMockTest` (real HTTP round-trip against a `lever-postings.json` fixture,
  proving the bare-array decode + skip-malformed), and the refactored `DiscoveryServiceWireMockTest`
  now constructs the service with a `GreenhouseBoardSource`. Discovery module: 16 tests green; full
  reactor green. Adding a third source (Ashby/Workday) is now a new `BoardSource` bean + client +
  normalizer — `DiscoveryService` doesn't change.
- **2026-07-24 — Redis-backed discovery dedup (grow step: Redis).** Turned the discovery agent's
  `SeenJobRegistry` from a concrete in-memory class into a **profile-swappable port** — the same
  fake-vs-real pattern the LLM adapters use. `InMemorySeenJobRegistry` (`@Profile("!redis")`) is
  the unchanged default (single-instance, resets on restart); `RedisSeenJobRegistry`
  (`@Profile("redis")`) backs dedup with Redis so it survives restarts and is shared across
  horizontally-scaled discovery instances (the §5 "persistent discovery dedup" hardening item).
  The Redis seen-check is a single atomic `GETSET` (store new change-signature, return the old),
  exactly mirroring the in-memory `Map.put` — no read-then-write race between concurrent pollers;
  keys carry a TTL (`discovery.dedup.ttl`, default `P30D`) so dormant slugs don't accumulate
  (re-publishing after expiry is harmless — idempotent downstream). Added `spring-boot-starter-
  data-redis` (dormant unless the profile is on), `spring.data.redis.*` config (env-overridable,
  default localhost:6379), a `redis:7-alpine` service in compose (appendonly persistence, its own
  volume). Tests: `RedisSeenJobRegistryTest` (Testcontainers real Redis — asserts the wired bean is
  the Redis adapter, the new/unchanged/changed semantics, and that a second adapter over the same
  Redis still sees a posting as published — the durable-dedup guarantee). Chose Redis over Postgres
  for the dedup set (ephemeral, high-churn, TTL-friendly key-value — not relational read-model
  data, which stays in the tracker's Postgres). **Dedup is still an optimization, not the source of
  truth** — the tracker's unique `(source, external_id)` constraint remains the real guarantee.
- **2026-07-24 — Market Intel agent (third "grow agents" step — the 7th and final north-star
  agent).** New `market-intel-agent` service (:8087) consumes `jobs.discovered` — the *raw*
  stream, not `jobs.analyzed` — because every posting is a market data point regardless of
  candidate fit. It's an **analytics/aggregation** agent, not a per-job drafter, and is
  **candidate-agnostic** (the LLM port `MarketAnalyst.analyze(Job)` takes no `CandidateProfile`;
  no score gate — every posting is analyzed). It extracts a `MarketSignal` (demanded
  technologies, `Seniority` band, `RemotePolicy`, compensation min/max/currency, summary) and
  publishes the new `MarketSignalEvent` on the `market.signal` topic (added to the sealed
  hierarchy + `Topics`). Fake adapter (default profile) extracts via a tech-vocab map + seniority
  /remote/compensation regex heuristics; Spring AI adapter (temp 0.2 — extraction, not creative
  writing) is hard-constrained to **extract, never invent** (null/UNKNOWN for anything unstated).
  Unlike the recruiter/networking drafters (which hang off `JobEntity`), Market Intel **owns its
  own standalone read model**: the tracker's `market_signal` table (Flyway `V5`) is keyed by
  `jobKey`, **not** a FK to `job` — mirroring the `AgentRunEntity` precedent — so market analytics
  stay decoupled from the opportunity graph. `MarketIntelService.ingest` is idempotent
  (update-in-place on the unique `jobKey`, same lesson as `AnalysisEntity`); `aggregate()`
  computes the rollup (top technologies, hiring velocity by company, seniority/remote
  distributions, compensation stats) **in memory** over all rows — at portfolio scale simpler and
  clearer than SQL group-bys, and it tallies the JSON tech array without a join table. GraphQL
  `marketIntel` query + `MarketIntel`/`TechDemand`/`Count`/`CompensationStats` types expose it; M5
  UI gains a top-level **"Market"** screen (summary stat cards + tech chips + horizontal-bar
  distributions). Tests: `MarketServiceTest`, `MarketIntelAgentContextTest`, serde round-trip, and
  `FullChainKafkaIntegrationTest` extended to publish/assert the signal + rollup + the
  `market-intel` agent run. Prometheus scrapes :8087. **All 7 north-star agents now shipped.**
- **2026-07-24 — Networking agent (second "grow agents" step).** New `networking-agent` service
  (:8086) consumes `contacts.enriched` and drafts one personalized outreach message per lead
  (`OutreachMessage` domain record with a `LINKEDIN`/`EMAIL` channel, `NetworkingWriter` LLM port,
  new `OutreachDraftedEvent` + `outreach.drafted` topic). No score gate — the recruiter already
  only enriches promising roles, so any `contacts.enriched` is worth drafting for; an empty lead
  set is skipped. To give the agent company/role context, `ContactsEnrichedEvent` now carries the
  `Job` inline (like `JobAnalyzedEvent`) — its `of(...)` factory takes a `Job` now. Fake adapter
  writes template-y placeholder drafts (LinkedIn note vs email-with-subject by whether the lead
  has an address); Spring AI adapter is grounded in the profile and constrained to never claim a
  message was/will be sent (human-in-the-loop, decision D3). Tracker persists drafts
  (`OutreachEntity`, Flyway `V4` `outreach` table; `JobEntity.outreach` one-to-many) via a new
  listener; `ingestOutreach` is idempotent (clear-and-reinsert) and does **not** advance the
  stage — outreach is supplementary, the networking agent fans out on its own consumer group one
  hop downstream of the recruiter. GraphQL `Job.outreach` + `Outreach` type expose them; M5 UI
  gains an "Outreach drafts" card (with a Copy button) on the job-detail page. Tests:
  `NetworkingServiceTest`, `NetworkingAgentContextTest`, serde round-trip, and
  `FullChainKafkaIntegrationTest` extended to publish/assert outreach + the `networking` agent
  run. Prometheus scrapes :8086.
- **2026-07-24 — Recruiter Intel agent (first "grow agents" step).** New `recruiter-agent`
  service (:8085) consumes `jobs.analyzed` and, for jobs at/above the same 70 score gate as the
  resume agent, publishes `contacts.enriched` (new topic + `ContactsEnrichedEvent`, `Contact`
  domain record, `RecruiterEnricher` LLM port). Fake adapter (default profile) suggests
  role-based leads with LinkedIn *search* URLs; Spring AI adapter is hard-constrained to never
  fabricate people/emails/URLs (ToS-friendly, human-in-the-loop, decision D3). Tracker persists
  leads (`ContactEntity`, Flyway `V3` adds `confidence`/`source`; `JobEntity.contacts`
  one-to-many) via a new `tracker-service` listener; `ingestContacts` is idempotent
  (clear-and-reinsert) and does **not** advance the pipeline stage — contacts are supplementary,
  the recruiter agent fans out in parallel with the resume agent on its own consumer group.
  GraphQL `Job.contacts` + `Contact` type expose them strongest-first; M5 UI gains a "Recruiter
  leads" card on the job detail page. Tests: `RecruiterServiceTest`, `RecruiterAgentContextTest`,
  serde round-trip, and `FullChainKafkaIntegrationTest` extended to publish/assert contacts.
  Prometheus scrapes :8085.
- **2026-07-24 — M5 complete.** Built the `web/` React 18 + TS + Vite 6 SPA: MUI v6 (user's
  choice over shadcn), TanStack Query, React Router 6, `graphql-request` for reads + `fetch`
  for REST mutations, `@hello-pangea/dnd` Kanban drag, `react-markdown`. Four screens — Daily
  Digest home, Pipeline Kanban, Job detail review cockpit, Agent activity — over the M3/M4 API.
  Vite dev proxy → tracker-service (8084), no CORS. Hand-written API types (drift hazard).
  Builds clean (`tsc -b && vite build`); dev server serves on 5173. `web/` is npm-only, outside
  the Maven reactor.
- **2026-07-24 — Decision:** MUI (Material UI) as the component kit — chosen by the user over
  shadcn/ui.
- **2026-07-24 — M4 complete.** Added shared telemetry auto-config in `common` (provided-scope
  Spring deps); `AgentRunEvent` + `agent.runs` topic; tracker persistence (`AgentRunEntity`,
  Flyway `V2`, `AgentRunService`) + GraphQL read model; Brave tracing + Kafka observation
  across 4 services; Grafana auto-provisioned dashboard; full-chain embedded-Kafka test. 27
  tests green. README + this doc updated.
- **2026-07-24 — Decision:** shared telemetry lives in `common` as a Spring auto-config helper
  (vs. per-agent copy) — chosen by the user.

---

## 7. Gotchas already hit (don't rediscover these)
- **Spring AI 1.0.0-M5 `Usage`** uses `getGenerationTokens()` (returns `Long`), **not**
  `getCompletionTokens()`. Null-guard and `.intValue()`.
- **`@ConditionalOnBean(KafkaTemplate.class)`** in the telemetry auto-config must run *after*
  Kafka autoconfig → `@AutoConfigureAfter(KafkaAutoConfiguration.class)`, else the bean
  isn't found in an agent context.
- **`HttpGraphQlTester`** needs WebFlux/WebClient (not on the classpath) → use
  `@AutoConfigureGraphQlTester` (mock-based).
- **`uq_analysis_job` violation** on re-analysis: orphan-removal inserts the new analysis
  before deleting the old. Fix = update in place (`AnalysisEntity.update`).
- **Full-chain test double-insert:** firing all domain topics at once races the independent
  listener containers (two inserts of the same job → `uq_job_natural_key`). Fix = stage the
  sends + `await()` each stage to mirror the pipeline's real causal ordering.
- **`AnalysisResult.overallScore()` is derived**, not stored — assert against
  `analysis().overallScore()`, not the raw component scores.
- **Provisioned Grafana dashboards** can't use `${DS_PROMETHEUS}` import inputs — pin a fixed
  datasource `uid` (`prometheus`) and reference it directly; strip `__inputs`.
- **MUI v6 `size={{xs,md}}` prop** lives on `Grid2`, not the legacy `Grid` (TS2769 if you use
  the old one) — import `Grid2 as Grid`. And `LinearProgress` rejects `color="default"`; map it
  to `'inherit'`.
