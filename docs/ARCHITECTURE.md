# Planned architecture

## Runtime and boundaries

TripCraft will ship as one Spring Boot application with one MySQL database. The core booking and budgeting workflow fits a single transaction boundary and one deployment. Package by feature so an itinerary change can be reviewed with its forms, rules and queries together. A top-level package per technical layer would split that work across the project. The [decision record](DECISIONS.md) explains the trade-offs.

```mermaid
flowchart LR
    browser["Browser · Thymeleaf HTML and Bootstrap"] -->|HTTPS| app["TripCraft · Spring MVC modular monolith"]
    app -->|JPA and JDBC| database[("MySQL 8.4")]
    app -.->|Phase 8 · geocoding and forecasts| weather["Open-Meteo"]
    browser -.->|Phase 8 · Leaflet tiles| tiles["Approved map tile provider"]
```

| Feature package | Responsibility and public boundary |
| --- | --- |
| `account` | Registers and authenticates users, hashes passwords and manages profile changes. Supplies the signed-in user's stable identifier. |
| `trip` | Owns trip metadata, date window, currency, budget and owner-scoped lookups. Coordinates edits that affect child records. |
| `itinerary` | Manages activities, checks overlap and returns daily summaries in the trip zone. |
| `accommodation`, `transport` | Manage stays and journeys, including reference details. Supply their respective estimates. |
| `budget` | Records extra estimates and actual payments. Combines grouped estimates from the planning features with expense aggregates. |
| `destination` | Adapts geocoding and weather responses to view DTOs and configures map integration in Phase 8. |
| `sharing`, `review`, `reporting` | In Phase 9 expose a limited itinerary projection, a trip-linked review and authorized PDF/dashboard views. |
| Security, configuration and error handling | Configure the filter chain, clock, provider clients and MVC exception mapping. Feature-specific failures stay with their feature. |

Each feature owns its writes. For cross-feature reads use a small service method or projection. Trip owns a shared parent-lock operation. Date-sensitive mutations acquire it first and then validate current child rows. Trip-window edits use a trip-scoped range query while holding the same lock. This avoids mutually dependent services. Add interfaces where there is a replaceable collaborator such as a weather provider. Keep persistence entity types inside the application.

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
