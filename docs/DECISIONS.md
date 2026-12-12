# Architecture decision record

## Phases 5–7

- Derive itinerary days from trip dates and activity dates. Reordering changes display positions under the trip lock. Basic overlaps warn without running a future feasibility engine.
- Count lodging costs by occupied calendar nights and compare journeys as UTC instants with explicit endpoint zones.
- Keep separate estimate sources and one actual payment ledger. Same-trip references protect links, source removal detaches them, and ledger removal voids the entry. Preserve exact signed balances and round percentages only for presentation.

## Phases 3 and 4

- Use server-side Spring Security sessions with BCrypt, CSRF, session fixation protection and an in-memory login throttle. Only MySQL profiles expose authenticated workflows.
- Treat archiving as a reversible flag independent of lifecycle. Scope each query by the authenticated owner and preserve Trip's existing optimistic version on mutable operations.
- Require confirmation before accepting a budget in a different currency. Store the explicitly submitted exact amount and keep exchange rates outside the write path.

## Phase 1H and Phase 2

| Decision | Rationale |
| --- | --- |
| Use optional provider adapters and a ₹0 external API ceiling | Planning remains available on local rules when quota, terms or availability change. Costs and access must be rechecked before enabling each adapter. |
| Keep a database-free default profile | Existing readers and tests can run the showcase without infrastructure. Explicit MySQL profiles activate persistence. |
| Migrate only the account and trip tables | The next two phases need stable identity, trip ownership and currency. Defer groups, preferences, offline and analytics schemas until their use cases need them. |
| Use Boot dependency management and run MySQL 8.4 through Maven Failsafe | Confidence comes from real constraints, schema validation and transactions under the actual dialect. CI uses an isolated service and Windows can use a dedicated schema without Docker. |
| Store an exact decimal budget with a country-derived currency | Preserve INR for India and USD elsewhere consistently across showcase and persistence. Validate minor units in both code and V1. |

## Phase 1G CI

Use one Ubuntu 24.04 verification job with Temurin Java 21 and the repository Maven Wrapper. Pin official actions by commit SHA and grant the token contents read access. Reuse Maven's dependency cache and cancel superseded jobs for the same ref. Keep reports and the executable JAR for seven days. The workflow verifies the existing showcase without a database or deployment credentials. [GitHub workflow syntax](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax)

## Phase 1F currency and theme

- Derive a single budgeting currency from the destination country. Require an uppercase ISO 3166-1 alpha-2 code. Use INR for India and USD for all other valid countries. The model rejects invalid and missing country codes at construction. Replacing the historical Jaipur USD amounts with plausible INR figures is a demo fixture change. Archived QA remains historical, and an international test fixture preserves the USD arithmetic.
- Keep amounts as `BigDecimal` and the selected unit as `Currency` inside `TripCurrency`. Group decimal strings by the product's INR and USD conventions. Display non-whole values to two decimal places and preserve negative balances. Persist country and validated currency together in future trips. Exchange rates and a multi-country policy require separate design.
- Both pages use one native theme selector and one semantic palette. The System option leaves browser color-scheme negotiation active. Explicit choices override it and store only a theme string. A failed storage operation still allows a choice for the current page.

## Phase 1E dependency and validation decisions

- Keep Spring Boot 4.2.0 and override its managed embedded Tomcat family from 11.0.27 to 11.0.29. Apache rates CVE-2026-116830 Important and lists the HTTP/2 denial-of-service fix in 11.0.29. The local starter has no HTTP/2 configuration. Apache also lists a Critical TLS-PSK cluster issue in 11.0.28–11.0.29 (CVE-2026-133325). TripCraft uses a standalone embedded server with no cluster, so that issue's prerequisite is absent. Revisit the override when the Boot BOM includes a newer patched Tomcat. [Apache Tomcat 11 advisories](https://tomcat.apache.org/security-11.html)
- Keep the MVC test starter, which supplies the general test starter transitively, and exclude unused Mockito artifacts. The original tests use a real deterministic service. This removes the source of the inline-mock-maker self-attachment warning without JVM flags. If future tests need inline mocking, use the documented explicit test JVM agent setup. [Mockito documentation](https://javadoc.io/doc/org.mockito/mockito-core/latest/org/mockito/Mockito.html#0.3)
- Reject end dates before the start date and check-out before check-in in the immutable sample model. Same-day travel remains valid, and a same-day stay represents zero nights in this demonstration. Currency precision and write-side input validation for real trips belong to the future persistence and CRUD work.

Accepted for Phase 0 design, 2026-12-04. Revisit a decision when a use case changes its assumptions. Record the new evidence and migration impact here.

| Decision | Alternative considered | Reason and consequence |
| --- | --- | --- |
| One Spring MVC deployable, packaged by business feature | Separate services or global controller/service/repository packages | A single team can change a trip and its schedule in one transaction. Feature packages group related rules. Cross-feature access needs explicit service or query boundaries. |
| Server-rendered Thymeleaf with session authentication | SPA with a separate token-based backend | Forms, redirects and HTML support the MVP in one build. CSRF tokens, session expiry and owner checks become part of every private workflow. |
| Java 21, Boot-managed dependency set and Maven Wrapper | Independently pin the Spring, Hibernate and test stacks | The Boot compatibility table covers Java 21 and Maven 3.9.11. Boot 4.2.0 was listed as stable during planning. Recheck the release, advisories and managed versions when adding the first POM. Pin the exact release and wrapper distribution at that point. |
| Flyway owns schema history, Hibernate validates mappings | Hibernate automatic updates | Reviewed migrations reproduce the schema and capture constraints and indexes. Test migration and application compatibility together. |
| One currency per trip, estimates on source items, actual payments in expenses | Mixed currencies, copied booking estimates or a balance stored on the trip | Derived totals remain traceable when a booking changes or a payment is retried. Independent aggregates avoid join multiplication. FX rates and settlement are outside the MVP. |
| Ordered trip-local schedule with explicit instants and a parent lock | Local timestamps without zones or an unlocked check before insert | Use the trip zone for calendar days and instants for ordering. A short transaction serializes conflicting writes to a single trip. Other trips can proceed independently. |
| Test against a disposable MySQL 8.4 schema and restricted test identity | Substitute an in-memory SQL dialect or share development data | Exercise actual Flyway DDL, decimal behavior, constraints and locks. Local tests require a separately provisioned target. Containers become an option when Docker is approved. |
| Implement core features before provider calls and sharing | Make weather, maps or an external API a prerequisite for trip creation | Manual destination entry keeps the core planner usable through provider outages. Share only the intended DTO fields when public access is introduced. |

Spring publishes the toolchain requirements and the managed coordinates for each Boot release. Use the official Maven Wrapper distribution and verify its checksum when adopting it. Review unmanaged client and OpenAPI compatibility when their phases begin. [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html) · [Managed coordinates](https://docs.spring.io/spring-boot/appendix/dependency-versions/coordinates.html) · [Apache Maven Wrapper](https://maven.apache.org/tools/wrapper/)

## Phase 0.1 decisions

- Keep toolchain activation in a local PowerShell script. It makes process selection explicit for both VS Code and fresh automation shells while preserving the developer's other Java installation and global settings. Check the JVM cache property offline now, then verify artifact resolution with the first build.
- Use a destination photograph, day timeline and budget summary as the recurring TripCraft identity. Customize semantic CSS tokens over Bootstrap layout utilities. Native HTML keeps core tasks available on a slow connection or with JavaScript disabled. Load HTMX, Lucide, Chart.js and Leaflet selectively as the relevant features arrive.
- Use the deeper #0F766E for white-labeled primary actions in light mode. The suggested #0D9488 remains a brand accent. The design system records the measured contrast pairs and describes future rendered-state checks. [Design system](DESIGN_SYSTEM.md)

## Use optional bounded external adapters

Leaflet renders local locations independently of raster tiles. The shared public Nominatim, Overpass and OpenRouteService endpoints are excluded from the intended configuration. Weather is separately opt-in for permitted noncommercial use. Provider-off workflows require no remote credentials. Rate limits are process-local. Weather can serve bounded stale data visibly. No provider causes background retries or changes a user's itinerary. [Provider policy](API_STRATEGY.md#phase-810-provider-configuration)

## Use immutable previews and explicit approval

The trip lock is the shared serialization boundary for planning writes. Forecasts and comparison results are calculated from bounded immutable snapshots. A single session offer carries server-generated actions, expires after 15 minutes and is consumed before a write starts. Revalidation protects against another session's concurrent change. Keep proposals transient and persist only the fixed-stop flag and budget reserve.

## Keep one expense ledger and commit inbox entries atomically

An actual travel expense has one authoritative row whether it is individual or allocated. Allocations conserve currency minor units and reimbursements are separate. Parent locks and optimistic versions coordinate collaborator mutations without distributed locking. Notifications join the triggering transaction. Persistent uniqueness makes reminder sweeps safe to repeat. [Settlements](EXPENSE_SETTLEMENT_WALKTHROUGH.md) · [Notifications](NOTIFICATIONS_WALKTHROUGH.md)

## Bounded exports, offline writes and assistant tools

Phases 18–20 keep financial aggregation in MySQL projections and existing ledger services, use PDFBox for bounded authenticated downloads, and limit offline writes to new owner-recorded actual expenses. Durable receipts remain separate from editable expense rows. The assistant uses Spring AI 2.1 with the existing Boot 4.2 parent. A local model can select a strictly validated tool, and the app presents deterministic evidence.

## Production release boundary

Keep the single-application topology. Pin container inputs and verify runtime behavior in CI. Keep deployment manual and require operator approval before provisioning, changing visibility or publishing a release.
