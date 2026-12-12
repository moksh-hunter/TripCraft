# TripCraft master roadmap

Phase 0 established the project. Phase 1 shipped the read-only showcase and CI through PR #2. Phase 1H covers this strategy expansion and is delivered with the Phase 2 persistence review. Subsequent phases require separate authorization. Each major phase is one delivery and review gate. Internal commits keep work recoverable.

| Phase and deliverable | Dependencies | Acceptance and test evidence | Technical learning and main risk |
| --- | --- | --- | --- |
| 0 · Project planning and architecture | — | Product requirements, architecture, ER and design reviewed | Scope control, portable environment |
| 1 · Spring Boot application foundation | 0 | Responsive showcase, themes, INR/USD, packaged JAR and Windows/Linux regression suite | MVC wiring and browser behavior |
| 2 · Database and persistence | 1 and 1H | Flyway V1, Hibernate validation, isolated MySQL tests and database-free showcase | JPA transactions and schema drift |
| 3 · Authentication and Spring Security | 2 | Registration, login and logout. Test CSRF, session rotation, duplicate accounts and safe error responses | Authentication and credentials lifecycle |
| 4 · Real trip management | 3 | Create, edit, duplicate and archive owned trips. Test owner isolation, currency rules and stale edits | DTO validation and optimistic locking |
| 5 · Advanced itinerary management | 4 | Day-wise scheduling, ordering and conflict feedback. Test DST, overlap and concurrent inserts | Time windows and transactional consistency |
| 6 · Accommodation and transportation | 5 | Stays and journeys with accurate dates and estimates. Test multi-zone transport, nights and edit/remove flows | Time models and reconciliation |
| 7 · Budget and expense management | 6 | Estimates and actuals reconcile. Test exact decimal totals, idempotency and negative remaining budget | Ledger semantics and exact arithmetic |
| 8 · Map Explorer | 5–7 | Coordinated map and list with attribution, tests for provider limits and a working provider-off flow | Mapping, data licenses and rate limits |
| 9 · Weather and travel conditions | 8 | Timestamped forecast or clear unavailable state. Test stale data and location/timezone conversion | HTTP caching and forecast uncertainty |
| 10 · Travel DNA personalization | 4, 8 | Editable, deletable preferences and reasoned suggestions. Test consent and deterministic ranking | Preference modeling and sensitive input |
| 11 · TripCraft Intelligence | 5–9 | Explainable readiness score and actionable rules with fixtures for conflicts, incomplete data and unavailable providers | Pure rules, explainability and false certainty |
| 12 · SmartBudget simulator | 7, 11 | Show independent economy, balanced and premium variants with assumptions and reserves. Test bounds and rounding | Scenario modeling and estimate uncertainty |
| 13 · RouteIQ optimization | 8, 11 | Java route proposals respect fixed activities and priorities. Test deterministic results and bounded runtime | Constrained optimization and ETA honesty |
| 14 · Adaptive Plan B | 9, 11–13 | Offer alternatives for disruption and preview each trade-off. Test stale proposals and explicit confirmation | Replanning without unauthorized writes |
| 15 · Group collaboration | 3–5 | Invitations, roles and synchronized edits. Test revoked access and concurrent edits | ACLs, transaction conflicts and audit trails |
| 16 · Group expense settlements | 7, 15 | Equal, unequal and percentage splits, settlement history and simplified repayments. Test conservation and retries | Minor-unit allocation and immutable history |
| 17 · Notifications and reminders | 11, 14, 15 | Opt-in in-app reminders, changes and alerts. Test per-user visibility, deduplication and DST | Scheduling and reliable delivery |
| 18 · Travel analytics and PDF reporting | 7, 16 | Private charts and accessible tabular data plus PDF export. Test reconciliation and access | Projections, streaming and export privacy |
| 19 · Offline companion | 5–7, 15 | Explicit save, offline itinerary and queued expense sync. Test logout purge, conflict recovery and retries | Service workers and local data lifecycle |
| 20 · Grounded AI assistant | 11–14, 18 | Optional local model uses verified read-only tools. Test denial paths, grounding and disabled operation | Tool boundaries, prompt injection and compute |
| 21 · Production quality and security | 3–20 | Cross-user access, accessibility, performance, backup/restore and abuse-case evidence | Threat modeling and operational budgets |
| 22 · Docker, CI/CD and deployment | 21 | Reproducible images, migration gate, rollback procedure and staging smoke tests within budget | Deployment isolation and hosting capacity |
| 23 · Portfolio release and interview preparation | 22 | Versioned release, demo fixtures, diagrams, decision narrative and reproducible walkthroughs | Release engineering and communicating trade-offs |

Release milestones follow Phase 7 (private core planner), Phase 14 (decision support), Phase 19 (collaboration and offline), and Phase 23 (portfolio release). The final roadmap includes optional local AI. Core release acceptance remains valid with all optional providers off under the [₹0 external API policy](API_STRATEGY.md). Public availability requires Phase 22 approval.

Phase 3 and Phase 4 share one review gate. Archive restoration, filtered pagination and current-password verification are part of that gate. Phase 5 starts after separate approval.

Phases 5–7 share the core planner review gate. The checklist covers day ordering, multiple stays and journeys, owner-scoped ledger entries, exact mixed-source totals and scoped deletion behavior. Map Explorer and provider integrations require separate authorization.

## Core and Phase 8–10 gates

TripCraft v1.0 Core is the PR #5 merge commit `a501ca73afbc72e71551f9cec35db3cca79b25b9`. Both post-merge Linux jobs succeeded. Phase 8–10 review covers manual locations, optional routing and forecasts, and Travel DNA. The next implementation milestone after review is Phase 11. [Core CI](https://github.com/moksh-hunter/TripCraft/actions/runs/48322368337)

## Intelligent travel review gate

Phases 11–14 deliver offline-capable readiness, budget simulation, route optimization and adaptive replanning. This is the v2.0 Intelligence feature milestone. Release and later phases have separate gates. [Phase 8–10 merge](https://github.com/moksh-hunter/TripCraft/pull/6)

## Group travel review gate

Phases 15–17 cover registered-account collaboration, local expense obligations and in-app notifications. Phase 18 analytics, Phase 19 offline access, and Phase 20 grounded assistance are separate milestones.

## Advanced workspace milestone

Phases 18–20 add analytics and PDFs, offline trip snapshots and individual expense sync, and a rule-based assistant with optional Spring AI routing. Phases 21–23 cover the separate production milestone.

## Production release review

Phases 21–23 prepare the release candidate, container and portfolio. The final production pull request, hosted staging, and public release approval are separate gates. [Acceptance matrix](PRODUCTION_READINESS.md)
