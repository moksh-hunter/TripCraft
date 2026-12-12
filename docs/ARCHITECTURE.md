# Architecture

## Implemented runtime

The Java 21/Spring Boot modular monolith serves the read-only showcase in every profile. The `mysql` and `mysql-test` profiles load the datasource, Flyway, JPA repositories and Spring Security session authentication. Their private controllers use persisted data separate from the sample fixtures.

```mermaid
flowchart LR
    Browser --> MVC[Spring MVC and Thymeleaf]
    MVC --> Showcase[Immutable sample and currency policy]
    Browser --> Health[Minimal Actuator health]
    Startup[Database-enabled startup] --> Pool[HikariCP]
    Startup --> Flyway
    Flyway --> Pool
    Startup --> Hibernate[Hibernate validation]
    Hibernate --> Pool
    Pool --> MySQL[(MySQL 8.4)]
    TripService[Owner-scoped trip projection] --> TripRepo[Spring Data repository]
    TripRepo --> Hibernate
```

Configuration is read before datasource creation. Flyway applies versioned SQL before Hibernate validates the schema. Runtime repository calls acquire a pooled connection within a transaction. Private controllers derive the owner ID from the authenticated principal. Services use owner-scoped repository predicates and return explicit views. [Security flow](SECURITY_WALKTHROUGH.md) · [Trip flow](TRIP_MANAGEMENT_WALKTHROUGH.md)

## Runtime and boundaries

TripCraft will ship as one Spring Boot application with one MySQL database. The core booking and budgeting workflow fits a single transaction boundary and one deployment. Package by feature so an itinerary change can be reviewed with its forms, rules and queries together. A top-level package per technical layer would split that work across the project. The [decision record](DECISIONS.md) explains the trade-offs.

```mermaid
flowchart LR
    browser["Browser · Thymeleaf HTML and Bootstrap"] -->|HTTPS| app["TripCraft · Spring MVC modular monolith"]
    app -->|JPA and JDBC| database[("MySQL 8.4")]
    app -.->|Phases 8–9 · optional place and weather adapters| weather["Approved data services"]
    browser -.->|Phase 8 · Leaflet tiles| tiles["Approved map tile provider"]
```

| Feature package | Responsibility and public boundary |
| --- | --- |
| `account` | Registers and authenticates users, hashes passwords and manages profile changes. Supplies the signed-in user's stable identifier. |
| `trip` | Owns trip metadata, date window, currency, budget and owner-scoped lookups. Coordinates edits that affect child records. |
| `itinerary` | Manages activities, checks overlap and returns daily summaries in the trip zone. |
| `accommodation`, `transport` | Manage stays and journeys, including reference details. Supply their respective estimates. |
| `budget` | Records extra estimates and actual payments. Combines grouped estimates from the planning features with expense aggregates. |
| Maps and weather | Phase 8/9 adapters provide timestamped views and list/manual fallbacks under the [API policy](API_STRATEGY.md). |
| Personalization, feasibility and simulation | Travel DNA supplies permitted preferences. Intelligence evaluates rule inputs. SmartBudget compares independent scenarios using the budget module's arithmetic. |
| Optimization and replanning | RouteIQ consumes local constraints and optional distances. Plan B consumes weather, readiness and alternatives. Return proposed edits with reasons and expected versions for confirmation. |
| Collaboration and settlements | Collaboration owns invites, roles and revocation. Settlements own allocation and repayment records with auditable exact amounts. |
| Notifications, analytics and offline | Consume authorized projections. Scope reminders and exports to a user. Reapply validation and idempotency to offline mutations. |
| Optional AI | A local adapter uses read-only, authorized tools for finance and feasibility. Tool responses carry provenance. No direct database or mutation access. |
| Security, configuration and error handling | Configure the filter chain, clock, provider clients and MVC exception mapping. Feature-specific failures stay with their feature. |

Itinerary, logistics, and budget own their writes. Each child mutation acquires the owned trip lock and checks the row version. Trip-window, archive and currency edits use the same lock. Ledger links use same-trip foreign keys and are detached transactionally when a planning record is removed. The budget service aggregates each estimate source separately to avoid multiplying rows across joins. [Itinerary request flow](ITINERARY_WALKTHROUGH.md) · [Logistics boundaries](TRAVEL_LOGISTICS_WALKTHROUGH.md) · [Budget calculations](BUDGET_ENGINE_WALKTHROUGH.md)

Future adapter calls stay outside write transactions. A timeout or missing provider result becomes an explicit unavailable input. Cache only approved data. Recommendations remain deterministic and usable with all providers disabled.

## Planned MVC request lifecycle

The public sample's model uses the shared `com.tripcraft.trip.TripCurrency` policy. Its validated ISO country code determines one currency for all estimates and payments. Presentation applies the currency formatter after the model calculates its decimal totals. Future persistence will retain both the destination country and its policy-validated budgeting currency.

```mermaid
sequenceDiagram
    participant Browser
    participant Security
    participant MVC
    participant Itinerary
    participant Database
    Browser->>Security: POST activity form with session and CSRF token
    Security->>MVC: Dispatch authenticated request
    MVC->>Itinerary: Validated form, trip ID and principal ID
    Itinerary->>Database: Lock owned trip and read current intervals
    Itinerary->>Database: Insert activity and commit
    Itinerary-->>MVC: Return saved result
    MVC-->>Browser: Redirect to trip itinerary
    Browser->>Security: GET itinerary
    Security->>MVC: Dispatch authenticated request
    MVC->>Itinerary: Load owned day summaries
    Itinerary-->>MVC: Return view DTO
    MVC-->>Browser: Render escaped Thymeleaf HTML
```

The controller binds an allow-listed form and returns the form with field errors on invalid input. A transactional service determines the actor from server-authenticated identity and checks every parent/child relationship. Missing and foreign private resources share a 404 response. A stale version or scheduling conflict produces recoverable feedback. The service maps data needed by the view within its transaction. Disable open-session-in-view. Use read projections and stable paginated queries to bound query counts.

## Security and external boundaries

### HTML delivery and enhancement

Thymeleaf renders complete pages and reusable fragments. Bootstrap 5 provides layout utilities, with a token-based TripCraft stylesheet for components. Use native links and forms for full-page flows, small vanilla JavaScript for local behavior and Lucide icons with text alternatives. Introduce HTMX only where replacing a fragment improves a task, such as filtering My trips or changing itinerary day. A regular GET returns the full page, while the enhanced request may return the matching fragment. Vary cacheable representations by request type and keep private pages out of shared caches. Every path uses the same ownership, validation and CSRF rules. Preserve the URL, focus and screen-reader feedback when replacing content. Pin and serve only the assets each page needs through the normal Spring static resource pipeline. [HTMX documentation](https://htmx.org/docs/) · [Component contract](DESIGN_SYSTEM.md)

### Application and provider controls

Use Spring Security's session authentication, BCrypt via a password encoder, CSRF tokens on mutations, session ID rotation at login and invalidation at logout. Permit public routes explicitly. Roles can grant capabilities when a role-specific workflow exists. Ownership still applies to private objects. Parameterize queries and allow-list sortable columns. Escape user text with Thymeleaf, including map popup content. Handle validation, access errors and provider timeouts without exposing traces or secrets.

Render HTML with shared navigation, form and feedback fragments. Load Chart.js for budget charts and provide equivalent tabular values. Introduce JSON endpoints only for a concrete client, with explicit DTOs, ownership rules and a Boot-compatible OpenAPI library when appropriate. Phase 8 uses Spring RestClient with configured HTTPS origins, encoded parameters and bounded timeouts. Label stale or unavailable weather. Honor attribution, caching and usage terms for the selected map service.

Only the authenticated owner can create or revoke a share. Generate its opaque token with a cryptographically secure random source, store only the digest and check expiry and revocation on every read. The shared view contains the destination, dates and selected activity titles, times and locations. Omit email, profile data, costs, expenses and ticket or booking references. Redact share URLs from access logs, suppress referrers and avoid third-party resources on that page. Configure production session cookies with Secure, HttpOnly and an explicit SameSite policy appropriate to the login flow.

## Geographic integrations and personalization

The `map`, `weather` and `personalization` modules run only in persistence profiles. Map coordinates use owner-scoped JDBC projections and update the same optimistic version as JPA edits. The map and weather controllers complete database reads before optional remote calls. `integration` provides fixed-origin RestClient transport, bounded payloads, rate limiting and short-lived caching. Leaflet assets are served locally. Travel DNA is an account-owned entity, and recommendation application uses the existing itinerary transaction and mutation rules.

[Map](MAP_EXPLORER_WALKTHROUGH.md) · [Weather](WEATHER_INTEGRATION_WALKTHROUGH.md) · [Personalization](PERSONALIZATION_WALKTHROUGH.md)

## Intelligent travel engines

Owner-scoped JDBC projections and the existing budget aggregate produce an immutable trip snapshot. Intelligence runs independently of mutation, SmartBudget uses BigDecimal and source-linked payment credits, and RouteIQ uses a bounded local distance matrix. Plan B coordinates their results and Travel DNA. The planning coordinator holds no database transaction while rendering or waiting for external services. Authenticated previews use short-lived server-side proposals. Applying one locks the trip and checks scope, snapshot, and individual activity versions before committing. [Adaptive Plan B](ADAPTIVE_PLAN_B_WALKTHROUGH.md)

## Group workspace authorization and finance

TripScope resolves the immutable trip owner or active membership. Mutations serialize on the parent trip and recheck current role. Nested services use the authorized trip ID for child lookups. Read projections omit private notes and references for other members. Membership versions and trip version increments invalidate stale forms and planning snapshots. The budget package attaches group shares to the existing expense row. The settlement package computes balances independently of travel spending. Spring application events project into durable inbox rows in the same transaction. [Group collaboration](GROUP_COLLABORATION_WALKTHROUGH.md) · [Events](NOTIFICATIONS_WALKTHROUGH.md)

## Analytics, offline data and grounded assistance

Analytics uses bounded, authorized JDBC projections over the existing schema. PDF rendering reads one authorized snapshot and starts after the read-only transaction closes. The offline service worker serves a public shell, while explicitly selected DTOs and drafts live in account-keyed IndexedDB stores. A transactional server receipt makes additive expense sync safe to retry. The assistant can use a single bounded Spring AI request to select a tool. Authorized Java services handle the read and render the evidence.

## Production layout

The production profile adds a trusted HTTPS edge boundary, a minimal database-aware readiness check and graceful application shutdown. The application remains a modular monolith. [Request sequence and ER diagram](RELEASE_SYSTEM_DESIGN.md)
