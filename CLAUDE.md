# CLAUDE.md — project context

**Resuming work? Read [`docs/DECISIONS.md`](docs/DECISIONS.md) first.** It is the engineering
source of truth: locked decisions + rationale, per-milestone status and remaining work,
reconfigurations to do before deployment, and gotchas already hit (so they aren't
rediscovered). [`docs/ROADMAP.md`](docs/ROADMAP.md) is the forward-looking companion (what we
intend to build next). `README.md` has user-facing status; the approved plan is at
`~/.claude/plans/nifty-kindling-sundae.md`.

## Next up (see docs/ROADMAP.md for detail)
- **Workstream B — Career Knowledge Base ("Career OS") — CURRENT PRIORITY.** A structured
  `career/` YAML knowledge base (single source of truth for 11+ yrs of experience) from which
  role-targeted resumes, LinkedIn/GitHub content, STAR stories, and cover letters are *generated*.
  It becomes the structured source the `analysis`/`resume` agents draw from — today they read a
  flat `profiles/profile_context.md` blob via the `common` `CandidateProfile` record (whose
  Javadoc already anticipates adding a structured type). Built in 4 phases; **never fabricate**
  career facts, leave unknowns as explicit TODOs. Privacy: `career/**` is personal data — decide
  gitignore/split before any public portfolio publish.
- **Workstream A — LLM performance & cost.** Ollama is slow; before paid API we sized the budget
  (~$10–45/mo on Haiku for a personal search). Tasks: Ollama keep-alive + parallelism, smaller
  local model, cap output tokens, wire the Anthropic profile (`LLM_MODE=anthropic`), prompt
  caching, hybrid local-triage/cloud-drafts. NOTE: free claude.ai plan ≠ API access (needs an
  Anthropic API key). Sources stay ATS-only (Greenhouse/Lever/Ashby/Workday) — no LinkedIn/Naukri
  scraping (ToS/ban risk, excluded by plan).

## What this is
Production-grade, agentic job-search platform (personal tool + Principal/EM portfolio
showcase). Maven multi-module monorepo, Kafka choreography, Spring AI on the JVM.

Modules & ports: `common` (library) · `discovery-agent` 8081 · `analysis-agent` 8082 ·
`resume-agent` 8083 · `tracker-service` 8084 · `recruiter-agent` 8085 · `networking-agent` 8086 ·
`market-intel-agent` 8087 · `web` (M5) 5173.

Status: **M0–M5 complete** (walking skeleton + observability + React SPA) + **all 7 north-star
agents shipped**: Recruiter Intel (`jobs.analyzed → contacts.enriched`) + Networking
(`contacts.enriched → outreach.drafted`), both on the job-detail screen; and Market Intel
(`jobs.discovered → market.signal`), a candidate-agnostic analytics agent with its own standalone
`market_signal` read model and a top-level "Market" screen. Discovery dedup is now a
profile-swappable port: in-memory default, **Redis** under the `redis` profile (durable,
multi-instance). Discovery is also **multi-source** behind a `BoardSource` port: Greenhouse +
**Lever** adapters shipped. Remaining grow items: further sources (Ashby/Workday) if wanted; then
pre-deployment hardening (see docs/DECISIONS.md §5).

## Non-negotiables (full list + rationale in docs/DECISIONS.md §1)
- **Human-in-the-loop:** agents only *draft* — nothing is auto-sent.
- **Provider-abstracted LLM:** local Ollama is the dev default; deterministic fake adapters
  for tests (no API key, no network).
- **At-least-once Kafka → every consumer is idempotent** (dedup on `eventId`).
- **Flyway owns the schema** (`ddl-auto: validate`); GraphQL for reads, REST for mutations.
- **Secrets:** keys via env/`.envrc`, never commit. The secret-protection hook blocks reading
  `.env`/`.envrc` — do **not** set `CLAUDE_HOOKS_DISABLE_SECRET_PROTECTION=1`.

## Working conventions
- Match the surrounding code's style, comment density, and idioms.
- Build: `mvn install` (full reactor). Tests use JUnit 5 + Mockito + WireMock + Testcontainers
  (Postgres) + `@EmbeddedKafka`; GraphQL via `@AutoConfigureGraphQlTester` (mock-based).
- **At the end of each substantial change:** append a line to `docs/DECISIONS.md` §6 (change
  log) and update the affected milestone's "Revisit"/"left undone" lists. Keep the doc current.
