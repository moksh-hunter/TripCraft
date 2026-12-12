# Changelog

## Unreleased

### Phases 15–17

- Added account-targeted invitations, editor and viewer roles, and shared-trip access.
- Added exact group splits, deterministic repayment suggestions and auditable reimbursements.
- Added in-app notifications, local-time reminders and Flyway V6.


### Phases 11–14

- Added evidence-weighted trip readiness and a dedicated decision-support workspace.
- Added exact SmartBudget forecasts, linked payment credit and an optional emergency reserve.
- Added RouteIQ comparison with fixed activities, bounded nearest-neighbor and 2-opt optimization.
- Added Adaptive Plan B alternatives and transactional, session-bound previews.
- Added Flyway V5 plus four source-linked walkthroughs.


### Phases 8–10

- Added Map Explorer with local Leaflet rendering, manual coordinates, straight-line distances and optional place discovery and road routing.
- Added optional destination weather with a seven-day horizon, freshness labels and planning advisories.
- Added private Travel DNA preferences and explainable recommendations drawn from a traveler's own previous plans.
- Added Flyway V4 and walkthroughs for geographic services, weather and personalization.

## TripCraft v1.0 Core · Phases 5–7 · 2026-12-09

Core baseline `a501ca73afbc72e71551f9cec35db3cca79b25b9` passed both post-merge jobs. [PR #5](https://github.com/moksh-hunter/TripCraft/pull/5) · [CI](https://github.com/moksh-hunter/TripCraft/actions/runs/48322368337)

- Added owner-scoped day-wise activities with priorities, status, reordering and overlap warnings.
- Added stays with calendar-night costing and journeys with explicit endpoint time zones.
- Added an exact budget dashboard and filtered expense ledger, with planned totals separate from recorded payments.
- Added Flyway V3 for the core records, a coordinated trip workspace, and source-linked walkthroughs.

### Phases 3 and 4 · 2026-12-08

- Added Spring Security form login and registration, BCrypt, bounded login throttling, session rotation, CSRF, profile editing and password changes.
- Added private trip creation, updates, duplication, archiving, restoration, search, sorting and pagination with owner scoping and stale-write handling.
- Added V2 with an account version, trip notes and archive timestamp. Added authenticated workspace screens, MySQL browser-facing integration cases and source-linked walkthroughs.

### Phase 1H and Phase 2 · 2026-12-05

- Established the competitive baseline, zero-paid-API policy, 24-phase roadmap, modular boundaries and future workspace specifications.
- Added opt-in MySQL 8.4 persistence with HikariCP, Flyway V1, Hibernate validation, and account and trip mappings. The public showcase still runs without a database.
- Added dedicated MySQL repository, rollback, constraint and restart verification, with a separate CI job and Spring Boot and persistence walkthroughs.

### Phase 1G · 2026-12-05

- Added pull request and development-branch CI on Ubuntu with Java 21, Maven caching and seven-day Surefire and executable JAR artifacts.
- Documented wrapper commands, GitHub checks and the Phase 1 review gate.

### Phase 1F · 2026-12-05

- Added country-based trip currency, consistent INR and USD formatting and an INR-denominated Jaipur demonstration.
- Added shared System, Light and Dark settings with keyboard support and optional local persistence.

### Phase 1E · 2026-12-05

- Added date and money boundary coverage, MVC and local-asset regressions, and assertions for escaped text and minimal error responses.
- Rejected reversed trip and stay dates, pinned embedded Tomcat 11.0.29, and removed unused Mockito dependencies from the test classpath.

### Phase 1D · 2026-12-05

- Built the read-only sample itinerary workspace with a compact cover, day timeline, budget rail, accommodation, transportation, and payment ledger.
- Added a rendering regression test for distinct budget balances, accessible utilization meters, and the core trip details.

### Phase 1C · 2026-12-05

- Built the responsive public landing page, including an editorial Jaipur hero, model-backed planner preview, destination gallery, workflow and sample calls to action.
- Added shared landing-page tokens and components, native mobile navigation with keyboard enhancements, and visible photography credits.

### Phase 1B · 2026-12-05

- Added two server-rendered showcase routes with an immutable three-day Jaipur itinerary and separate planned and actual budget calculations.
- Restored the original showcase QA cases and added coverage for estimated source costs, zero budgets and overruns.

### Phase 1A · 2026-12-05

- Initialized the Java 21 Spring Boot application with Maven Wrapper, an embedded server, Thymeleaf support and a minimal health endpoint.
- Recovered the shared Thymeleaf fragment and frontend assets. Archived the original showcase tests outside the build until the showcase is implemented.

### Phase 0.1 · 2026-12-04

- Specified an original travel-journal identity, accessible theme tokens and responsive acceptance examples for 19 screens. Phase 1 now includes a destination-led landing page with a working sample itinerary.
- Added a portable same-shell Java and Maven preflight and browser review gates. Verified workstation activation and Maven's cache property offline.

### Phase 0 · 2026-12-04

- Defined the core travel-planning workflow, product boundaries and acceptance criteria through release 1.0.
- Documented the modular monolith, conceptual MySQL model, ownership boundaries, scheduling rules and budget calculations.
- Added contributor guidance, learning notes, verification strategy and deployment plan. Extended Git exclusions for developer settings, build outputs and sensitive configuration.

## Phases 18–20

- Added currency-separated travel analytics with configurable dates and per-trip insights.
- Added four authorized PDF exports with selectable text, embedded currency symbols, and owner-only notes and booking details.
- Added opt-in offline snapshots, account-keyed storage, and idempotent synchronization of individual actual expenses.
- Added rule-based assistance and optional Spring AI 2.1 routing for a fixed list of read-only trip tools.

## Production-readiness candidate

- Added the production Spring profile with required environment settings, Secure cookies, proxy handling, minimal health probes, and graceful shutdown.
- Added CSP, frame and referrer protections and offline storage cleanup after password changes.
- Added pinned multi-stage Docker packaging, persistent local Compose, and a verification-only GitHub Actions job.
- Prepared operational, security, performance, and portfolio material for release review.
