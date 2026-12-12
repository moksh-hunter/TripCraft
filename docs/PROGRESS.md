# Project progress

## Current milestone · Phases 5–7

- PR #4 merged as a regular two-parent commit and both post-merge CI jobs passed before this feature branch.
- V3 adds activities, stays, journeys, and expenses. The trip workspace exposes day order and conflict warnings, logistics, and an exact budget dashboard. It locks the owned parent for writes and keeps archived trip contents readable.
- Actual payments survive removal of associated travel records. Any dependent record blocks a currency change. Metadata-only duplication leaves the new itinerary and ledger empty.
- Verification uses isolated MySQL 8.4. The existing development database and user application remain outside this task.
- Offline Windows verification passed 74 database-independent cases. The second disposable migration run upgraded populated V2 data to V3 and confirmed the time, positive-expense and same-trip foreign-key constraints. The MySQL suite verifies authenticated flows and durable ledger records on MySQL 8.4.13.
- Chrome exercised the complete two-account core flow and budget recalculation against the packaged application. The final 44 light and dark captures span 390, 768, 1024 and 1440 CSS px and check for overflow and compressed record columns.

## Current milestone · Phases 3 and 4

- Added database-profile registration, BCrypt sign-in, session fixation protection, CSRF, logout, rate limits, profile display name and password change. Email remains read-only.
- Added private trip overview and owner-scoped creation, edit, duplication, archive and restoration. The dashboard provides paginated title or destination search, lifecycle filters and stable sorting.
- Windows offline verification passed the 68 showcase regressions, three security unit cases and nine MySQL integration cases with zero failures, errors or skips. Disposable MySQL 8.4.13 applied V1 and V2 on a clean schema. A separate populated V1 upgrade preserved account ownership, exact amount, currency and trip version, and yielded zero pending migrations on the next run.
- Chrome verified registration, sign-in, trip creation, editing, duplication, archive, restore, sign-out and a second account's 404 against the packaged JAR. Forty-four light and dark captures cover representative mobile, tablet and desktop states. The review checked horizontal reflow, visible labels, keyboard skip focus, theme persistence, asset responses and console errors.
- The personal development schema remains unverified. Test runs use a disposable loopback server and fixture-only identity. The previously running application on port 8080 is outside this task.
- The next implementation milestone is the Phase 5 itinerary workspace after review. Provider integrations and advanced planning remain future phases.

## Phase 1H and Phase 2

- Phase 1H strategy expansion is complete. Public-source research, the ₹0 API policy, the 24-phase roadmap, and architecture, data and experience specifications are linked from the [README](../README.md).
- Phase 2 keeps the showcase independent of MySQL. Opt-in MySQL profiles add Flyway V1, two entities and repositories, a read-only owned-trip projection and isolated integration coverage. The public showcase and archived QA remain separate from persisted data.
- Offline Windows verification on Java 21 and Maven 3.9.11 passed all 68 showcase/regression tests and five MySQL integration tests with zero failures, errors or skips. The integration command also reran the existing showcase startup test. A hash-checked source copy avoided the workstation's existing JAR lock.
- Test evidence used an isolated loopback MySQL 8.4.13 instance and schema-scoped user. Hikari started, Flyway applied V1 once and found zero pending migrations on rerun, Hibernate validated the mappings and the suite confirmed ownership, decimal and currency storage, dates, constraints, rollback and data after an application restart. The existing development server was reachable at its TCP port. Its schema and grants were not inspected because credentials were unavailable.
- Review the combined pull request before opening Phase 3. Registration, authentication and user-owned trip workflows remain later work.

## Phase 1G CI and pull request review

**Review date:** 2026-12-05. Phase 1G started at `6a150b4` on `feat/spring-boot-foundation`, based on `main` at `dc326c0`.

- Added GitHub-hosted Ubuntu 24.04 CI with Temurin 21, Maven caching and the repository wrapper. Official actions are pinned by commit SHA. Surefire XML and the executable JAR are retained for seven days. Read the pull request's Checks tab for hosted results. [Workflow](../.github/workflows/ci.yml)
- Verified the Unix wrapper is already executable in Git with LF line endings. The Windows wrapper retains CRLF on checkout. Maven Wrapper 3.3.4 pins Maven 3.9.11 and the distribution SHA-256.
- Ran `mvnw.cmd -B -ntp -o clean verify` with Temurin 21.0.13.1 and the configured local caches. All 68 tests passed with zero failures, errors or skips, and the executable JAR was produced. The source copy was hash-checked and built under the ignored build directory after the initial clean encountered a locked JAR.
- Phase 1 approval requires passing Linux CI and manual pull request review. The showcase remains read-only. Database persistence, authentication, public deployment and real-user performance measurement are later work.

## Phase 1F · Currency, themes and visual QA

**Review date:** 2026-12-05. Continued on `feat/spring-boot-foundation` from `c8a34f8`.

- Trip currency now follows a validated uppercase ISO 3166-1 alpha-2 destination country. India uses INR and other valid countries use USD. The formatter preserves signs and applies Indian or international grouping. Jaipur's illustrative figures are ₹15,000 budgeted, ₹6,000 estimated, ₹4,500 spent, ₹9,000 planned headroom and ₹10,500 actual balance. Both utilization rates remain 40% and 30%.
- The active QA expectations changed only where the approved INR fixture or country field required it. A Tokyo test fixture preserves the prior USD calculations and verifies both views. Archived QA remains byte-identical. The final offline build passed 68 tests, up from the approved 42-test baseline.
- Both routes share a native theme selector, semantic light/dark tokens and CSS system fallback. The selector reserves its position while initializing. Both local fonts are preloaded, and the refined tablet image hint follows the actual gutters so Chrome can select the smaller JPEG.
- Final Chrome review captured all 20 page, theme and viewport combinations across 320, 390, 768, 1024 and 1440 CSS px. Verified reflow, visible focus, skip links, 44 px primary controls, labeled meters, a semantic payment ledger, mobile menu Escape, reduced motion, 200% text resizing at 768 px and no-JavaScript section navigation in the system dark theme. Tested explicit mode across navigation and reload, live system changes and blocked storage. No console errors or failed local requests were reported.
- Sampled light/dark contrast ratios were 17.06:1 and 17.06:1 for body text, 7.24:1 and 12.02:1 for muted text, 5.47:1 and 12.07:1 for the primary action, and 7.56:1 and 9.39:1 for focus against navigation. Estimated meter fill measured 6.74:1 and 4.97:1 against its track. Actual fill measured 4.88:1 and 5.60:1.
- Cache-disabled, unthrottled localhost Chrome at 390 CSS px and 1× recorded four final lab runs. Home light/dark FCP and LCP were 304/404 ms, with 7 requests and 207,330 transferred bytes per load. Workspace light/dark FCP and LCP were 244/300 ms, with 8 requests and 216,242 transferred bytes per load. CLS was 0 in all four runs. The first matrix had observed workspace CLS of 0.160, while a diagnostic repeat was already 0, so the samples cannot isolate the contribution of the font and layout changes. No Lighthouse, field data, or comprehensive WCAG conformance claim.
- Final offline Maven verification used Temurin 21.0.13.1 and Maven 3.9.11 from the configured D: caches, with 68 tests and zero failures, errors or skips. The packaged JAR started without a datasource. The public pages and minimal health returned 200, both POST checks returned 405, the unknown and restricted management routes returned 404, and all eleven local assets checked over HTTP returned 200. The task server was stopped.

## Phase 1E · Regression and security hardening

**Review date:** 2026-12-05. Continued on `feat/spring-boot-foundation` from `bac4360`.

- Verified the unchanged baseline offline. All 15 tests passed, and the Mockito inline-mock-maker warning first appeared during `ShowcaseWebTests`.
- Added seven domain cases and twenty MVC or rendering cases. The new cases cover same-day and calendar boundaries, reversed dates, defensive copying, exact-budget arithmetic, percentage ties, unavailable routes, write-method rejection, omission of error details, escaped view text and ten local assets.
- Reversed date ranges could previously yield zero or negative trip duration or negative stay estimates. The immutable sample now rejects an end date before the start, while preserving one-day trips and zero-night stays. The existing Jaipur figures and both budget balances are unchanged.
- Kept Spring Boot 4.2.0, Spring MVC 7.1.0 and Thymeleaf 3.1.7, and patched embedded Tomcat from 11.0.27 to 11.0.29. The managed JUnit Jupiter is 6.1.3. The resolved Maven tree contained 61 compile/runtime and 29 test coordinates with no Mockito, JPA, database connector, Flyway or Spring Security. The wrapper checksum and Maven Central repository configuration remain in place.
- Queried Google OSV for all 90 resolved Maven coordinates. It returned zero matches. The separate Apache advisory review identified the Tomcat patch and the cluster-only TLS-PSK issue whose prerequisite is absent in this app. The scan covers Maven coordinates. It did not scan bundled fonts, images or CSS. [Advisory decision](DECISIONS.md)
- Final `mvnw.cmd -B -ntp -o clean verify` passed with **42 tests, zero failures, errors or skips**, and produced the executable JAR. The Java 21 build reported no compiler warnings or Mockito self-attachment warning. Maven 3.9.11 ran from the D: wrapper cache, and the resolved Tomcat JARs were present in the D: dependency cache.
- Embedded Tomcat 11.0.29 started on port 8080 without a datasource. Both pages and minimal health returned 200, POST on the two showcase pages returned 405, the unknown route returned sanitized 404 JSON, and the checked management routes returned 404. All ten local static resources returned 200 with expected media types. Chrome smoke checks at 390 px passed on both pages with no console errors or failed requests. The local process was stopped.
- Coverage was reviewed through test cases. No line or branch coverage report was generated. Phase 1F owns broader visual, accessibility and performance review. Phase 3 owns authentication, authorization and CSRF.

## Phase 1D · Sample travel workspace

**Review date:** 2026-12-05. Continued on `feat/spring-boot-foundation` from `ee9e8ea`.

- Replaced the sample scaffold with a compact model-backed cover, accessible section navigation, day timeline, accommodation, transportation and a payment ledger. The trip budget separates the 180 USD plan headroom from the 210 USD actual balance.
- Reused the landing-page head, navigation, footer, icons, typography and licensed Jaipur assets. Workspace CSS positions the budget beside the timeline on desktop and above it on smaller screens. The controller, service, model, landing-page layout and build dependencies match the Phase 1C baseline.
- The first screenshot review identified a gap under the wide cover and a third navigation row at 320 px. A full-height cover and a two-row mobile link grid address those issues. The date label also omits the repeated year for a trip within one calendar year.
- The offline Maven Wrapper build on Java 21 passed 15 tests with zero failures, errors or skips. The fourteen Phase 1C cases remain intact. The new MockMvc case checks workspace navigation, accessible meter labels, both balances, travel costs and payment content.
- The packaged app returned HTTP 200 for the landing page, workspace and Actuator health. The browser smoke check verified the landing title and sample link. The workspace served its cover, styles, icons and fonts locally. Chrome selected the 99,614-byte Jaipur image at 390 px and device pixel ratio 1.
- Captured and reviewed Chrome screenshots at 390, 768, 1024 and 1440 CSS px, plus 320 px and a desktop first viewport. The final layout checks found no horizontal overflow, clipped labels or missing anchor targets. Chrome verified visible focus, skip navigation, mobile-menu Escape, reduced motion, section navigation and return to the landing page with JavaScript disabled. No console errors or failed local resource requests were reported. The local server was stopped.
- This milestone uses the existing light theme. Independent human visual review, dark-theme verification, field performance and full accessibility conformance remain open for later milestones.

## Phase 1C · Public landing page

**Review date:** 2026-12-05. Continued on `feat/spring-boot-foundation` from the Phase 1B commit `a3539af`.

- Built an editorial Jaipur hero, trip-planning features, a live budget and first-day activity preview, a three-city photography gallery, planned workflow, and calls to view the sample. Shared fragments supply navigation, metadata, icons and photo credits.
- Reframed the Jaipur image after reading the first desktop and mobile renders. Aligned the desktop gallery crops, added the compass favicon and kept both budget meters on the same 0–100 scale. Text displays the full percentage even when a bar fills.
- The final offline Maven Wrapper build passed all 14 existing tests on Java 21. HTTP checks returned 200 for both pages and health, including the expected model-backed values and links. The local verification server was stopped.
- Captured and reviewed full-page Chrome PNGs at 390, 768, 1024 and 1440 CSS px. Each viewport had equal document and viewport widths, and the hero CTA fit in the first viewport. No text clipping or overlap was found in the screenshots. At 390 px and device pixel ratio 1, the hero selected and loaded the 99,614-byte Jaipur image. The desktop capture at 1440 px selected the 371,369-byte source.
- Verified visible keyboard focus, skip-link focus, native mobile-menu activation, Escape and section-link focus in Chrome. Reopened the menu and followed the sample link with JavaScript disabled. Reduced-motion mode disabled smooth scrolling. The final interaction run reported successful local resource requests and no browser console errors.
- Premium styling of the full sample itinerary is the next Phase 1 milestone. The landing page uses the light palette. Dark theme and field performance measurements remain future work.

## Phase 1B · MVC showcase

**Review date:** 2026-12-05. Continued on `feat/spring-boot-foundation` from Phase 1A commit `60aeaf8`.

- Introduced `com.tripcraft.showcase` with a constructor-injected controller, sample service and immutable itinerary records. Both routes expose `trip`. `/` renders `showcase/home`, and `/sample-itinerary` renders `showcase/sample`.
- The demo covers Jaipur on 12–14 February 2027. Two nights at 50 USD and a fare of 20 USD produce 120 USD in estimates. A separate 90 USD payment leaves 210 USD of the 300 USD budget. Planned headroom is 180 USD. Estimated and actual utilization are 40% and 30%.
- Restored all ten original QA cases with their assertions intact. Added three budget cases for cost aggregation, rounding, zero budgets and overruns. The context case also remains active.
- The first offline build identified the missing Boot MVC test starter. The online retry populated the D: cache and passed all 14 tests. Mockito issued a Java 21 dynamic-agent warning from the Boot test infrastructure. The build retained the managed test configuration and the warning remains visible.
- The final offline `clean verify` also passed all 14 tests with zero failures, errors or skips. Maven Wrapper ran Maven 3.9.11 from the D: distribution cache on Temurin 21.0.13.1 and compiled with release 21.
- Ran the executable JAR locally on port 8080 without datasource configuration. Both showcase routes returned HTTP 200 with verified branding, sample data, budget values and navigation. The health route returned HTTP 200 with `{"status":"UP"}`. The smoke-test process was stopped.
- Premium styling and screenshot-based browser review await the next Phase 1 subphases.

## Phase 1A · Spring Boot foundation

**Review date:** 2026-12-05. Work resumed on `feat/spring-boot-foundation` from merged foundation commit `dc326c0`.

- Preserved 16 files in a timestamped out-of-repository backup with a SHA-256 manifest. The backup includes all original photo downloads formerly under `target/photo-sources`. Recovered the UI fragment, ten frontend assets and notices, and two QA test classes. The original agent worktrees remain available.
- Added Spring Boot 4.2.0, Maven Wrapper 3.3.4 pinned to Maven 3.9.11, the root application under `com.tripcraft`, and web, Thymeleaf, validation and Actuator dependencies. Application configuration exposes minimal health on port 8080. [Asset provenance](ASSETS.md)
- Verified Temurin Java and javac 21.0.13.1 and Maven 3.9.11 using the local PowerShell activation. Wrapper distribution and actual Boot starter JARs were observed in their D: cache locations. The Maven distribution matched the publisher checksum, and its SHA-256 is pinned in the wrapper.
- `mvnw.cmd -B -ntp clean verify` resolved dependencies and passed. `mvnw.cmd --offline -B -ntp clean verify` compiled with release 21 and repackaged the application using the populated cache. One test passed with zero failures, errors or skips.
- Ran the executable JAR with the default configuration and no datasource settings. Embedded Tomcat started on port 8080. `GET /actuator/health` returned HTTP 200 with `{"status":"UP"}`. The discovery index, environment, configuration properties, metrics, liveness and readiness paths each returned 404. The verified application process was stopped after the check.
- The two [recovered test classes](recovered-phase1-tests/README.md) cover ten pending showcase cases. Their original sources are preserved outside active test compilation. The Mockito agent warning in the active context test did not affect the Java 21 result.
- The next authorized milestone can use the recovered fragment and photography to implement the landing and showcase pages. Those pages and their browser review remain pending.

## Phase 0.1 · Foundation hardening and premium UI planning

**Review date:** 2026-12-04. Continued on `chore/project-foundation` from published Phase 0 commit `67c57d8`. The delivery covers local environment setup and repository documentation. Phase 1 requires approval.

- **Environment verified.** Created the workstation-only setup script outside the checkout. Dot-sourced it in the same PowerShell process as Java, javac and Maven. Both Java tools reported 21.0.13.1, Maven 3.9.11 reported Java 21, and the selected MySQL client reported 8.4.13. Verified the requested MYSQL_HOME and tool and cache paths.
- **Cache evidence.** Maven's JVM printed the selected D: repository property during offline version mode. Running the setup twice kept PATH and MAVEN_OPTS stable, replaced an old cache setting and preserved a quoted unrelated JVM property. No dependencies were resolved. No application build, database connection or installation was involved.
- **Design delivered.** The [guidelines](UI_UX_GUIDELINES.md), [tokens and components](DESIGN_SYSTEM.md) and [19-screen inventory](SCREEN_INVENTORY.md) specify a destination-led landing page, travel-day timeline, explicit budget figures and accessible themes. Read-only UI, frontend/accessibility and environment reviewers contributed independent recommendations. The lead reconciled their findings and made the edits.
- **Limitations.** Fresh shells still need activation. The workstation required RemoteSigned at process scope for its locally authored script. Token contrast and textual layouts can be reviewed now. Rendered accessibility, browser screenshots, asset sizes and real performance await implemented screens.
- **Documentation checks.** Validated 44 relative links across 15 Markdown files, table structure and code fences, 19 distinct screen IDs and 14 roadmap rows including Phase 0.1. Independently recalculated all 13 stated contrast ratios. The MIT license blob matches the Phase 0 baseline.
- **Next gate.** Review Phase 0.1, then authorize Phase 1. Implement a responsive public landing page with a working sample link and real browser evidence. Keep upcoming account, trip and provider workflows in their existing phases.

## Phase 0 · Foundation and planning

**Review date:** 2026-12-04. **Branch:** `chore/project-foundation`. **Baseline:** `a57597d` on `main`. The authorized deliverable is a repository foundation for review. Application implementation starts after Phase 1 approval.

### Completed

- Defined the MVP through Phase 7 and the acceptance gates for Phases 0–12.
- Designed the feature boundaries, MVC request flow, normalized relational model, owner checks and money calculations. See [decisions](DECISIONS.md) for the selected alternatives.
- Established coding, security, testing and Git conventions, the isolated MySQL strategy, deployment planning and phase-specific teaching notes.
- Integrated independent, read-only architecture, database and security/QA reviews. The lead coordinated all repository edits on the feature branch.

### Verification record

| Check | Phase 0 observation |
| --- | --- |
| Initial Git inspection | Clean main branch, tracking origin/main. The initial commit tracks README, MIT license and .gitignore. The configured fetch and push remote targets moksh-hunter/TripCraft on GitHub. |
| Remote reachability | Git HTTPS ref lookup confirmed the main baseline. Restricted network access required an approved Git invocation. |
| Java and Maven | Default shell Java and Maven runtime reported 17.0.20.1. Process-scoped JAVA_HOME selected Temurin Java and javac 21.0.13.1 and Maven 3.9.11 on that JDK. Git reported 2.52.0.windows.1. |
| Storage | Confirmed designated JDK, Maven installation, D: Maven repository, MySQL installation, my.ini and data directory exist. Local VS Code settings reference the D: repository. Shell Maven options and active settings files did not select it. Pass the cache explicitly for builds. |
| MySQL | Client and server binaries reported 8.4.13 via version flags. No database connection, query, migration or service change was needed. |
| Repository checks | Verified 12 Markdown documents, 25 relative links, three Mermaid block types and all 13 roadmap rows. Ten sensitive/local/generated path samples were ignored and six intended source/wrapper samples were trackable. The MIT license blob matched the baseline. |
| Application build and tests | No POM, wrapper or application sources in Phase 0. No application build or tests ran. Dependency downloads and database connectivity remain untested. |

### Phase 0 handoff (historical)

The shell defaults to JDK 17 and the explicit dependency-cache selection matters outside VS Code. Follow the [build preflight](TESTING.md) in Phase 1. The supplied cache had no top-level package directories during inspection. Plan for the first dependency download on D:.

Next task, pending approval, is **Phase 1 · Spring Boot skeleton and foundational MVC**. Verify the selected stable Boot dependency set, pin the wrapper, render the landing page and run the first context and MVC tests. Database initialization belongs to Phase 2.

## TripCraft v1.0 Core and Phases 8–10

PR #5 merged into `main` via two-parent commit `a501ca73afbc72e71551f9cec35db3cca79b25b9`. Local `main` fast-forwarded to match the remote and both post-merge jobs passed. The branch adds a provider-off map, optional provider connections, forecasts and private explainable recommendations. The existing development database remains untouched and its connectivity is outside this milestone. [PR #5](https://github.com/moksh-hunter/TripCraft/pull/5) · [Core CI](https://github.com/moksh-hunter/TripCraft/actions/runs/48322368337)

## TripCraft v2.0 Intelligence milestone

PR #6 merged via the two-parent commit `29fecd28787e1adc7231f401a9a0eca2582b9167`. Local and remote main were synchronized, and post-merge CI passed. This milestone introduces Phase 11 assessment, Phase 12 SmartBudget, Phase 13 RouteIQ and Phase 14 Adaptive Plan B. [PR #6](https://github.com/moksh-hunter/TripCraft/pull/6) · [Post-merge CI](https://github.com/moksh-hunter/TripCraft/actions/runs/48334713837)

## v2.0 Intelligence baseline and Phases 15–17

PR #7 merged into main with the two-parent commit `d478dba2b173f1923f49f1627b6b75a849e3f006`. Both post-merge jobs passed. The group milestone adds collaboration, exact shared allocations and self-reported reimbursements, plus an in-app notification center and trip-start reminders. [PR #7](https://github.com/moksh-hunter/TripCraft/pull/7) · [Post-merge CI](https://github.com/moksh-hunter/TripCraft/actions/runs/48346260542)

## Phases 18–20

PR #8 merged into main as the two-parent commit `5aaf91cac87041a0089f460804678fc288a815d5`. Both post-merge jobs passed. The advanced branch introduces scoped analytics and reports, explicit offline snapshots and expense synchronization, and optional local Spring AI routing backed by deterministic trip evidence. [PR #8](https://github.com/moksh-hunter/TripCraft/pull/8) · [Post-merge CI](https://github.com/moksh-hunter/TripCraft/actions/runs/48743403639)

## v3.0 Advanced Platform and production-readiness candidate

The advanced milestone merged in PR #9 at `ee49da94da6e8330e1834fac244545826771d705`. Post-merge workflows passed. Production preparation is tracked separately from hosted deployment and formal publication. [Acceptance matrix](PRODUCTION_READINESS.md) · [Post-merge CI](https://github.com/moksh-hunter/TripCraft/actions/runs/48751786826)
