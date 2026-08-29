# ROADMAP — what's next

_Forward-looking work, captured 2026-07-28. For **shipped** decisions & per-milestone status
see [`DECISIONS.md`](DECISIONS.md); this doc is the "what we intend to build next" companion._

There are two active workstreams. **Workstream B (Career Knowledge Base) is the current
priority** — we start there.

---

## Workstream A — LLM performance & cost

**Problem:** running the 5 LLM agents against local Ollama (`llama3.1:8b`) is slow — a single
job traverses ~5 sequential generations on the laptop GPU. We paused before turning on any paid
API to size the budget first.

### A0. Source reality-check (constraint, not a task)
The pipeline ingests **company ATS boards only** — Greenhouse + Lever (shipped), Ashby/Workday
(easy future adapters). **LinkedIn, Naukri, NaukriGulf have no public jobs API**; scraping them
violates ToS and risks account bans, and is explicitly excluded by the locked plan
(human-in-the-loop, ToS-friendly sources only). This naturally caps ingest volume to the
companies we target — which is also what keeps LLM cost bounded. Do **not** add aggregator
scrapers.

### A1. Cost model (Claude Haiku 4.5 @ ~$1/M in, ~$5/M out)
Cost scales with **new jobs/day** (dedup means we pay once per posting, not per poll).
- Below score threshold (~80% of jobs): analysis + market-intel only → ~$0.008/job
- Above threshold (~20%): + resume + cover-letter + recruiter + outreach → ~$0.036/job
- **Blended ≈ 1.5¢/job.**

| New jobs/day | Jobs/mo | Haiku 4.5 | Sonnet 5 (~3×) |
|---|---|---|---|
| 25  | 750    | ~$11  | ~$34  |
| 50  | 1,500  | ~$23  | ~$68  |
| 100 | 3,000  | ~$45  | ~$135 |
| 250 | 7,500  | ~$113 | ~$338 |

For a **personal, targeted** search (a few dozen curated companies, ~25–100 new jobs/day):
**budget ~$10–45/month on Haiku**, less with prompt caching. Anthropic Console starter credits
cover weeks of testing. NOTE: the **free claude.ai plan does NOT grant API access** — the app
needs an **Anthropic API key** (`sk-ant-…`, prepaid credits), which is a separate product from
any claude.ai chat subscription.

### A2. Tasks (ordered by impact-for-effort)
- [ ] **Free/local wins in `scripts/dev.sh` `ensure_ollama`:** export `OLLAMA_KEEP_ALIVE=30m`
  (avoid model reload) + `OLLAMA_NUM_PARALLEL=4` (let concurrent agents overlap instead of
  queueing).
- [ ] **Smaller local model option:** try `OLLAMA_MODEL=llama3.2:3b` / `qwen2.5:3b` — ~2–3×
  faster, still fine for structured extraction. A/B the scores.
- [ ] **Cap output tokens** (`num-predict`) + **truncate long JDs** before sending — extraction
  doesn't need long generations or the full JD.
- [ ] **Wire the Anthropic provider path** so `LLM_MODE=anthropic ./scripts/dev.sh up` just works
  (key from `.envrc`, never committed). Profile+property swap only — no code change to agents.
- [ ] **Prompt caching** (Anthropic): the candidate profile + system prompts repeat on nearly
  every call — caching cuts repeated input ~90%, ≈30–40% off the totals above. Biggest
  structural saving.
- [ ] **Hybrid mode (lowest bill):** local Ollama for analysis/market triage, Anthropic only for
  the above-threshold drafts (resume/recruiter/networking). Quality where it matters, $0 on bulk.

---

## Workstream B — Career Knowledge Base ("Career OS")  ← START HERE

**Vision:** stop treating the resume as a document; treat 11+ years of career as a **structured
knowledge base** (single source of truth). Everything downstream — role-targeted resumes,
LinkedIn About, GitHub READMEs, STAR interview stories, cover letters, recruiter replies,
promotion packets — is **generated** from it, never hand-maintained separately.

**Why structured (YAML) over prose:** the AI agents already in this repo reason far better over
structured facts (`impact: {scale: 48 microservices}`, `leadership: {people: 7, regions: […]}`)
than over a paragraph. It queries and ranks cleanly: *"generate a Principal Engineer resume for
Careem from this JD, 2 pages"* → the agent selects relevant experience, ranks achievements,
drops the irrelevant, optimizes ATS keywords, rewrites bullets, renders PDF/DOCX.

### Integration with the existing platform (this is the key architectural point)
Today the profile is a **flat `profiles/profile_context.md`** loaded as an opaque Markdown blob
into the `common` `CandidateProfile` record (`CandidateProfile(String markdown)`), consumed by
`analysis-agent` and `resume-agent`. That record's Javadoc *already* anticipates this work:
_"If a later milestone needs structured resume data (for deterministic templating), add a
separate type."_

Plan:
1. Build the `career/` knowledge base (below).
2. Add a **build step** that compiles `career/**` into artifacts the platform consumes —
   minimally a generated `profiles/profile_context.md` (so nothing breaks today), and later a
   structured `CandidateKnowledgeBase` type in `common` alongside `CandidateProfile`.
3. The **resume-agent** graduates from "tailor the blob" to "query the KB + JD → ranked, tailored
   draft." This is the natural home for the DOCX/PDF generation the vision describes.

### Repository layout (`career/` at repo root)
```
career/
├── README.md                  how the Career OS works + how it feeds the agents
├── profile/
│   ├── personal.yaml          name, contact, links, location, work authorization
│   ├── summary.md             multiple summaries (EM / Principal / Lead Backend)
│   ├── skills.yaml            skills with proficiency / years / last-used
│   ├── technologies.yaml      detailed tech inventory
│   ├── certifications.yaml
│   └── career_goals.md
├── experience/                one file per company (learningmate.yaml, …)
├── projects/                  major initiatives as reusable case studies (otk-v2.yaml, …)
├── achievements/              leadership / architecture / performance / mentoring
├── stories/                   STAR: star/ failures/ conflicts/ architecture/ management/
├── resumes/                   generated role variants (engineering-manager.md, …)
└── prompts/                   generation prompts (resume, LinkedIn, cover letter, STAR)
```

### Master KB — 12 sections to capture
1. Personal profile · 2. Career summary (multi-version) · 3. Skills inventory (proficiency /
years / last-used) · 4. Work experience (every company, nothing omitted) · 5. Projects · 6.
Leadership (mentoring, hiring, roadmap, conflict, stakeholders, distributed teams) · 7.
Architecture (designs, trade-offs, scale, lessons) · 8. **Metrics** (users, RPS, latency, cost,
deploy time, availability, team size, revenue/productivity impact — critical) · 9. Interview
stories (STAR) · 10. Technical decisions (why / alternatives / trade-offs) · 11. Awards · 12.
Publications (GitHub, blogs, talks, OSS).

### AI-native model (schema-driven knowledge graph)
The KB is not a folder of notes — it is a **queryable knowledge graph**. Locked conventions
(see `career/AGENTS.md` + `career/career.schema.json`):
- **Stable ids** per entity (`profile_`, `company_`, `exp_`, `project_`, `skill_`, `ach_`,
  `story_`, …) that never change once assigned.
- **Explicit relationships** via `related_*` id arrays — traversal answers *"every project using
  OpenSearch"* / *"all leadership examples with a migration"* without re-reading prose.
- **Provenance on every fact:** `verified` | `placeholder` (never invented) | `inferred`.
  Generators use only verified/inferred; placeholders never surface as real claims.
- **JSON-Schema validation** (`career.schema.json`) is the contract; each file declares its `kind`.
- **Templates** in `career/_templates/` make adding an entity copy-fill-done.

### Build phases
- **Phase 1 — Career Foundation:** personal profile, career summaries, skills inventory,
  complete employment timeline. _Framework (schema/agent-rules/templates/ids) DONE; content
  seeded from the vetted source; gaps (contact, dates, team, prior companies, metrics) await
  user input — paste ChatGPT export or interview._
- **Phase 2 — Experience Deep Dive:** company by company — responsibilities, projects,
  achievements, metrics, technologies, leadership examples.
- **Phase 3 — Project Library:** major initiatives (OTK v2 migration, framework modernization,
  platform tooling, OpenSearch work) as reusable case studies.
- **Phase 4 — Interview & Resume Assets:** derive STAR stories, resume variants, LinkedIn
  content, GitHub case studies, cover-letter snippets, recruiter messaging + the generation
  pipeline.

### Guardrails
- **Never fabricate** achievements, metrics, dates, or scope. Unknown fields are left as explicit
  `TODO`/empty with a comment prompting input — this is the user's real career.
- **Privacy — decided 2026-08-29, repo is now public.** `career/**` and
  `profiles/profile_context.md` are gitignored, so the knowledge base and family context stay
  local. But the *bundled classpath copies* (`{analysis,resume,recruiter,networking}-agent/
  src/main/resources/profile_context.md`) are byte-identical to `profiles/profile_context.md`
  and **are tracked** — so the real profile (name, employer, relocation targets) is public by
  the user's explicit choice. Only the child's name was stripped. Anything added to
  `profiles/profile_context.md` that must stay private has to be kept out of those four copies,
  or the whole thing swapped for a sanitized sample (offered and declined).
