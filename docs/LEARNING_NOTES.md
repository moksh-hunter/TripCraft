# Learning notes

## Phases 5–7 · Schedules and ledgers

- Follow a child form from its browser fields through ownership, locking, and the repository. Compare trip-row serialization with child-row optimistic versions. [Itinerary walkthrough](ITINERARY_WALKTHROUGH.md)
- Distinguish calendar nights from elapsed travel time, and compare journeys only after resolving their endpoint zones. [Travel logistics walkthrough](TRAVEL_LOGISTICS_WALKTHROUGH.md)
- Compare changing an estimate with editing an actual payment. Follow a linked payment through reference removal and verify that its ledger amount survives. [Budget engine walkthrough](BUDGET_ENGINE_WALKTHROUGH.md)

## Phases 3 and 4 · Private MVC workflows

- Follow the authentication token from the security filter into the provider and back as a saved security context. Observe the cookie rotation and CSRF token changes in an isolated browser session. [Security walkthrough](SECURITY_WALKTHROUGH.md)
- Compare the observed form version with the version in the database. The service rejects old form submissions and Hibernate rejects conflicting transaction commits. Trace when a repository operation flushes and what an unchanged read-only transaction returns. [Trip management walkthrough](TRIP_MANAGEMENT_WALKTHROUGH.md)

## Phase 1H and Phase 2 · From MVC to persistent data

- A modular monolith can keep MVC, deterministic calculations and persistence in one process while giving each feature clear ownership. The [Spring Boot walkthrough](SPRING_BOOT_WALKTHROUGH.md) traces the existing sample route down to the context and packaged JAR.
- A migration establishes the schema, validation detects mapping drift, and a transaction defines what persists together. The [persistence walkthrough](PERSISTENCE_WALKTHROUGH.md) traces each step and shows how the repository proxy and JDBC pool interact.
- A real MySQL CHECK violation can use a different SQLState from a duplicate key or foreign key. Test the invariant and underlying error rather than assuming all database integrity failures map to a single translated exception.
- Explain why one trip currency is derived during construction, why the owner link is lazy, and how a rolled-back database transaction differs from a successful flush. Then compare how the same application starts without a datasource in the default profile.

## Phase 1G · Verify a fresh checkout

The Linux workflow installs Temurin 21 and runs the same Maven lifecycle as local verification. The wrapper selects the pinned Maven release. The cache reuses resolved dependencies, while `clean verify` rebuilds and tests the current checkout. Surefire XML preserves test results for review. The executable JAR is a separate artifact from a successful build.

## Phase 1F · Country rules, display, and themes

- `SampleItinerary` takes an ISO destination country code and delegates to `TripCurrency`. `java.util.Currency` supplies the currency unit and number of decimal places. The product rule chooses INR for India and USD for all other valid countries. A browser's locale can affect date labels but cannot change this choice.
- The formatter rounds only the displayed value to the unit's minor digits. It groups the last three integer digits, then uses pairs for INR and groups of three for USD. A whole value can render as ₹15,000. A decimal such as 125000.50 renders as ₹1,25,000.50 or $125,000.50. Exact arithmetic and signed balances stay in `BigDecimal`.
- The shared header exposes a labeled native select. JavaScript applies an explicit preference early and stores just the theme choice in `localStorage`. CSS `color-scheme` follows the system preference and resolves paired semantic design tokens. Readers retain the full server-rendered content and links with scripts off.
- Browser QA checks reflow, focus, accessible names, contrast and live DOM at multiple viewport widths. First Contentful Paint records the first painted content, Largest Contentful Paint tracks the largest visible content candidate, and Cumulative Layout Shift measures unexpected shifts. Local lab runs use fixed local conditions. Field metrics need real visits and a distribution of devices and networks.

**Why avoid changing the locale to choose the currency?** Locale formats conventions for a reader. The budgeting unit is a trip business rule that must hold for all viewers.

**How can the theme work without JavaScript?** CSS can use the system's preferred color scheme. JavaScript enhances that baseline by remembering a reader's explicit selection.

## Phase 1E · Test behavior at the right layer

- Pure JUnit Jupiter tests arrange inputs, act by creating or reading the sample model, and assert dates, sums and immutability. `@CsvSource` supplies several boundary examples to one parameterized method. A one-day trip has one calendar day and a same-day stay has zero nights. Money assertions use decimal comparison so `0.7` and `0.70` are the same value. A rounding tie checks that 3.125% becomes 3.13% while the payment remains exact.
- The Maven build resolves the test classpath, compiles it and runs Surefire in the `test` phase. `verify` also checks packaging. Failsafe can bind integration tests to `integration-test` and `verify` when a separate lifecycle is useful. TripCraft currently runs its context and MVC tests with Surefire. Test counts describe executed cases. Line and branch coverage require instrumentation and a separate report.
- MockMvc verifies routing, response codes, HTML and model contracts with the Spring context but without a listening port. The escaping regression renders the real Thymeleaf view with a test model. The separate packaged-app smoke check exercises embedded Tomcat, real HTTP error dispatch and static resource MIME types.
- Mockito helps isolate collaborators that are slow, nondeterministic or hard to set up. The TripCraft sample service builds the same in-memory data each time, so the real bean keeps tests simple. Removing the unused Mockito dependency also removes its dynamic Java 21 agent attachment.
- The Boot BOM selects coordinated library versions, with a targeted Tomcat patch override in Phase 1E. Actuator's web allowlist exposes only health. The error policy keeps diagnostic details out of HTTP bodies. Public read-only behavior remains the scope of this milestone.

**Why test literal angle brackets in a rendered trip title?** The response should contain escaped text a visitor can read. That catches a template regression without adding any public input route.

**What does a 405 protect here?** It confirms the public showcase only accepts its mapped read methods. Authorization and ownership checks for future write routes require their own tests.

## Phase 1D · Compose a read-only trip workspace

- `showcase/sample.html` receives the same `trip` model as the landing page. `th:each` walks days, activities, journeys, and payments. The day iteration status supplies the visible day number. Dates retain machine-readable `datetime` values while Thymeleaf formats the visible labels.
- `fragments/showcase.html` formats money and renders utilization meters. `th:if` omits a meter when the model reports an undefined percentage for a zero budget. A bounded meter takes a display value from 0 to 100, while its visible percentage can show a genuine overrun. The balance text keeps its sign.
- `th:text` escapes trip data before it enters the page. The view chooses labels, number formatting, and layout. The model still calculates estimates, payments, balances, and percentages.
- CSS Grid places the budget beside the timeline on wide screens and above the itinerary on narrow screens. Ordinary section links reach focusable landmarks without scripts. The ledger uses column headers and a totals footer, and the meters have text labels and percentages.

**Why render these sections on the server?** Each request returns complete, readable HTML. The browser applies CSS and optional menu enhancements after the content is available.

## Phase 1C · Build a reusable server-rendered landing page

- The home template receives the existing `trip` model. Thymeleaf reads the dates, activities and budget values and emits escaped HTML with `th:text`. The CSS only presents the values. The itinerary model still calculates totals, balances and percentages.
- `fragments/site.html` owns the document head, wordmark, icon symbols, navigation, footer and credits. A `th:replace` expression inserts the selected fragment on the server. Spring Boot serves the CSS, script, fonts and images from `src/main/resources/static` under their public URLs.
- `tripcraft.css` defines type, color, radius and spacing tokens as CSS custom properties. Grid and media queries change the layout while keeping the same DOM reading order. The Jaipur hero advertises both image widths with `srcset` and `sizes`. Below-fold photos have explicit dimensions and load lazily.
- The mobile menu uses native `details` and `summary`. The JavaScript adds Escape dismissal, focus restoration and section focus. Standard links and disclosure remain available without scripts. Native meters and visible percentage labels communicate budget utilization without relying on color.

**What runs on the server?** Spring selects the view and Thymeleaf resolves fragments and dynamic data before sending HTML. The browser then fetches static resources and applies layout and optional behavior.

**Why set intrinsic dimensions on responsive images?** The browser can reserve the aspect ratio before bytes arrive, while CSS controls the display size and crop. This reduces layout shifts.

## Phase 1B · Render a trip from a Spring MVC model

`TripCraftApplication` scans the `com.tripcraft` package tree. `@Component` is Spring's general marker for a class found by scanning. `@Service` and `@Controller` specialize it by expressing each class's role. The IoC container creates both the `SampleItineraryService` and `ShowcaseController` beans and passes the service to the controller's single constructor. That dependency is explicit when reading the class or testing it.

1. Tomcat receives `GET /sample-itinerary` and passes it to Spring MVC's `DispatcherServlet`.
2. Handler mapping matches `@GetMapping("/sample-itinerary")` to `ShowcaseController.sample(Model)`. Spring MVC supplies the `Model`.
3. The controller asks `SampleItineraryService.getItinerary()` for its immutable demonstration and adds it under `trip`. It returns the logical view name `showcase/sample`.
4. The view resolver finds `templates/showcase/sample.html`. Thymeleaf iterates over the trip's days and activities, includes a budget fragment, and escapes dynamic text before sending HTML. `GET /` follows the same sequence through `home(Model)`.

The service owns the sample data. The nested records describe trip days, activities, a stay, journeys, and payments. Records fix their field references. `List.copyOf` also prevents callers from editing the collection contents. These values are ordinary Java objects, while Spring manages the service and controller.

`BigDecimal` represents decimal money exactly when constructed from decimal strings. The estimated total adds activity costs, fare and nightly rate multiplied by nights. Actual expenditure sums recorded sample payments. The balances subtract their respective totals from the budget. Percentage calculations round to two decimal places with `HALF_UP`. A zero budget displays a dash, and overruns keep negative balances and percentages greater than 100.

**Why use `@Controller` here?** Its returned string is resolved as a view. A `@RestController` normally treats the return value as the HTTP response body.

**Why test both the service and MVC?** JUnit can check the immutable sample and budget arithmetic without starting Spring. MockMvc dispatches requests through Spring MVC with the application configuration, then checks the selected view, model, rendered HTML and HTTP status. The separate live smoke check drives the packaged server.

## Phase 1A · Start the application

- **Spring Framework and Spring Boot.** The framework supplies dependency injection and MVC. Boot assembles those pieces using starters, conventions and auto-configuration so TripCraft can launch from one Java entry point.
- **Maven.** The POM declares project coordinates, Java 21, dependencies and packaging. The Boot parent manages compatible dependency and plugin versions. The MVC starter brings the servlet stack and embedded Tomcat. Thymeleaf supplies the view engine, Validation supplies the Jakarta Bean Validation implementation, and Actuator supplies health. The test starter provides JUnit and Spring's test support. The wrapper pins Maven 3.9.11 for the project.
- **Application entry point.** `TripCraftApplication.main` calls `SpringApplication.run`. Its `@SpringBootApplication` combines configuration, component scanning and auto-configuration. New feature packages below `com.tripcraft` are in scan scope.
- **IoC and ApplicationContext.** The container creates and wires Spring-managed objects called beans. The ApplicationContext holds the bean definitions and instances and handles lifecycle and configuration. Boot inspects the classpath and application properties to configure the servlet server, view engine and endpoint infrastructure.
- **Live request.** Embedded Tomcat accepts the browser or HTTP client's request on port 8080. Spring MVC dispatches the health request to Actuator, which aggregates health and serializes the public status to JSON. The properties expose health only, hide component and detail fields, and disable the endpoint discovery index.
- **Context test.** `TripCraftApplicationTests` uses JUnit and `@SpringBootTest(webEnvironment = RANDOM_PORT)`. The test starts the real application configuration and an embedded server on a free port. Context initialization failures fail the test before the test method runs.

### Interview questions

**Why declare starters without individual versions?** The Boot parent manages compatible versions together. The wrapper pins the build tool separately from application dependencies.

**What decides whether a web server starts?** Boot sees the servlet stack supplied by the MVC starter and creates a servlet application context, which starts embedded Tomcat.

**Does context startup verify an HTTP contract?** Startup covers wiring and server creation. An HTTP smoke check separately verifies the configured port, route and response.

## Phase 0 · From a form to a business rule

Phase 0 delivered a design and repository conventions. The following walkthrough describes future code. There are no implemented Java classes, endpoints or annotations in this milestone.

**Example.** A traveler adds a museum visit from 10:00 to 11:00. A second activity starting exactly at 11:00 fits. One starting at 10:45 conflicts. The form can check whether its end follows its start. Only a service with access to the current schedule can decide whether the visit fits.

| Future participant | Spring or Java concept | Responsibility in this example |
| --- | --- | --- |
| Security filter chain | Session, authentication and CSRF | Authenticate the traveler and check the form token before dispatch. |
| MVC controller | DispatcherServlet, @Controller, @PostMapping, @Valid and BindingResult | Convert submitted fields into a form object and report invalid input. Pass the authenticated actor to the service. |
| Itinerary service | Constructor injection, @Service and @Transactional | Spring supplies the repository through the constructor. A proxy starts a transaction on a call into the service and commits or rolls back the unit of work. |
| Repository and domain | Spring Data, JPA persistence context, Java Time | Lock the owned trip, compare scheduled intervals, then persist the activity. The domain rule uses instants for comparisons and the trip zone for the day label. |
| Response | DTO, view resolver, Thymeleaf and Post/Redirect/Get | Redirect after a successful write. A separate GET reads a projection and renders a fresh timeline. |

A transaction makes a change atomic. Overlap protection also requires the competing writers to coordinate on the same trip. A unique expense submission ID handles a different failure, where the same user retries a successful payment. The [database design](DATABASE_DESIGN.md) gives both rules and the [test strategy](TESTING.md) describes how to observe them.

**Money exercise.** A two-night stay at 50 is a 100 estimate. A 90 payment is evidence of spending. Store each in its own authoritative place. BigDecimal and a currency-specific scale preserve decimal values. Reading both back into a single combined total would answer neither the estimate nor spending question.

### Practice and interview questions

1. Trace a form submission on the [request diagram](ARCHITECTURE.md). Where does an invalid CSRF token stop the request, and where does an overlap stop it?
2. Why does constructor injection help test the service? Identify which rule can be tested without Spring and which concurrency test needs MySQL.
3. How can an authenticated user still be unauthorized? Try the same trip ID with two synthetic accounts once the feature exists.
4. If two stays and three fares are joined directly, how many result rows can appear? Explain why estimates are aggregated independently.
5. Review the ER diagram and identify which constraints a single database row can enforce. Trace which service coordinates a trip date edit.

### Notes for subsequent phases

For each completed feature add its user-visible behavior and purpose, concrete classes and methods, annotations and lifecycle, transaction and SQL behavior, patterns and trade-offs, access controls, automated evidence, manual reproduction and interview questions. Record real commands and outcomes in [progress](PROGRESS.md).

## Geography, forecasts and preferences

Read the source through the request, validation, binding and persistence boundaries. The new walkthroughs cover geospatial estimates, Java HTTP clients, JSON and GeoJSON, caching, provider failures, timezone handling and deterministic ranking. [Map Explorer](MAP_EXPLORER_WALKTHROUGH.md) · [Weather integration](WEATHER_INTEGRATION_WALKTHROUGH.md) · [Travel DNA](PERSONALIZATION_WALKTHROUGH.md)

## Intelligent travel engines

Follow the dependency order from the immutable trip snapshot to the four calculations, then review the transactional approval path. [Intelligence and scoring](INTELLIGENCE_ENGINE_WALKTHROUGH.md) · [SmartBudget](SMART_BUDGET_WALKTHROUGH.md) · [RouteIQ](ROUTE_OPTIMIZATION_WALKTHROUGH.md) · [Adaptive Plan B](ADAPTIVE_PLAN_B_WALKTHROUGH.md)

## Collaboration and transactional data

Study the role matrix, exact allocations and inbox write boundary in the source-linked walkthroughs. [Group collaboration](GROUP_COLLABORATION_WALKTHROUGH.md) · [Expense settlement](EXPENSE_SETTLEMENT_WALKTHROUGH.md) · [Notifications](NOTIFICATIONS_WALKTHROUGH.md)

## Phases 18–20 walkthroughs

[Analytics and reporting](ANALYTICS_AND_REPORTING_WALKTHROUGH.md) explains JDBC projections, exact aggregation, and PDF layout. [Offline companion](OFFLINE_COMPANION_WALKTHROUGH.md) covers Service Worker, IndexedDB, authoritative validation, and receipt replay. [Spring AI](SPRING_AI_WALKTHROUGH.md) covers the provider boundary, structured tool validation, deterministic grounding, and response time limits.

## Release walkthroughs

Use the [system design](RELEASE_SYSTEM_DESIGN.md), [operations runbook](OPERATIONS_RUNBOOK.md), [portfolio guide](PORTFOLIO_GUIDE.md), and [interview scenarios](INTERVIEW_PREPARATION.md) after reviewing the feature walkthroughs.
