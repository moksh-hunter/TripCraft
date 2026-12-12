# Verification strategy

## Phases 5–7

Use an isolated MySQL 8.4 schema for V3. Exercise both a clean migration and a populated V2 upgrade. The HTTP integration suite checks day order, moves, overlaps, occupied nights, endpoint zones, estimates and payments, nested ownership, stale updates, and archive restrictions. Unit cases cover zero and negative balances, exact decimal validation, display rounding, and daylight-saving gaps and ambiguities. [Core integration cases](../src/test/java/com/tripcraft/trip/TripWorkspaceIT.java) · [Budget calculation cases](../src/test/java/com/tripcraft/budget/BudgetTotalsTests.java)

## Phases 3 and 4

The database-independent path retains all showcase regressions and exercises the login limiter and BCrypt input rules. The MySQL path runs the existing persistence tests and the private workspace integration suite through an embedded server and real HTTP cookies and forms. It covers registration, generic login errors, ID rotation, CSRF, session revocation, cross-owner access, stale edits and trip lifecycle. [Workspace suite](../src/test/java/com/tripcraft/trip/TripWorkspaceIT.java)

Use disposable accounts and databases only. For visual review, start the packaged JAR with the isolated datasource on a free loopback port. Exercise register, sign in, create, edit, duplicate, archive, restore and sign out. Repeat an ownership check with a second account, then inspect important screens at mobile, tablet and desktop widths in both themes.

## Phase 2 MySQL integration

Run `./mvnw -B -ntp clean verify` for the database-independent showcase, or `mvnw.cmd -B -ntp -o clean verify` on an activated Windows shell after warming dependencies. All 68 Phase 1 tests remain active.

For development, use a pre-existing empty `tripcraft_db` schema on MySQL 8.4. Export `TRIPCRAFT_DB_URL`, `TRIPCRAFT_DB_USERNAME` and `TRIPCRAFT_DB_PASSWORD` in the application process. The usual local URL is `jdbc:mysql://127.0.0.1:3306/tripcraft_db`. Set `SPRING_PROFILES_ACTIVE=mysql` and run the same JAR. The scoped development identity needs schema-local `CREATE`, `ALTER`, `INDEX`, `REFERENCES`, `SELECT`, `INSERT`, `UPDATE` and `DELETE`. Confirm existing objects and history before starting. Keep baseline and clean disabled.

For integration tests, provision an empty loopback schema and matching test user named `tripcraft_test`. A lowercase suffix is allowed for either. Set `TRIPCRAFT_DB_TEST_URL` to the loopback JDBC URL without query parameters and supply `TRIPCRAFT_DB_TEST_USERNAME` and `TRIPCRAFT_DB_TEST_PASSWORD` privately. Run `mvnw.cmd -B -ntp -o -Pmysql-it clean verify` on Windows or `./mvnw -B -ntp -Pmysql-it clean verify` on Linux. Failsafe activates `mysql-test`, checks the server's catalog, scoped identity and version, and rejects remote hosts before migration. Tests roll back or remove only their own fixtures.

CI runs the full showcase suite in one job and the isolated MySQL suite plus one showcase startup test in a second job. Check the independent Linux jobs and their XML artifacts. The MySQL job's credentials are fixtures limited to its disposable service. The local command requires no Docker installation.

## GitHub Actions verification

`ci.yml` runs `./mvnw -B -ntp clean verify` on GitHub-hosted Ubuntu 24.04 with Temurin 21. The same test suite runs on Windows with `.\mvnw.cmd -B -ntp -o clean verify` after the local cache is populated. Run `./mvnw -B -ntp clean verify` from a Linux checkout with Java 21. The wrapper selects Maven 3.9.11, and the build produces `target/tripcraft-0.1.0-SNAPSHOT.jar`.

Expect 68 tests in the Phase 1 suite. In the workflow run, open **Artifacts** for `surefire-reports` and `tripcraft-jar`. Reports are uploaded when available even if verification fails. The JAR uploads after a successful build. Artifacts expire after seven days. [CI workflow](../.github/workflows/ci.yml)

## Phase 0 checks

Inspect the branch diff and staged names, check relative documentation links, validate the intended file inventory and verify the original license blob. Use `git diff --cached --check` and representative `git check-ignore` cases for build output, local configuration, private keys and a future Flyway migration and wrapper. Review the actual staged contents for credentials and workstation paths. Application test results begin with Phase 1.

## Phase 1E regression and security checks

Activate the local toolchain and run `mvnw.cmd -B -ntp -o clean verify` after dependencies are cached. Review the Surefire totals and run the executable JAR locally. Check HTTP 200 on both pages and minimal health, 405 on unsupported write requests, and 404 on absent pages and sensitive Actuator paths. Inspect error JSON for omitted diagnostic fields and verify the stylesheet, JavaScript, favicon, fonts and photo responses. Run a lightweight browser smoke check across both pages. [PowerShell toolchain activation](#powershell-toolchain-activation)

Use Maven's managed `dependency:tree` goal to review resolved coordinates and scopes. Compare the embedded server and framework versions with their vendor advisories. A batch query against Google OSV can check known advisories for the resolved Maven artifacts. Treat that as a point-in-time inventory check. Keep generated reports and browser files outside the tracked sources.

## PowerShell toolchain activation

Keep a developer-owned `TripCraft-Environment.ps1` outside the checkout. Set `TRIPCRAFT_ENV_SCRIPT` in the invoking shell to that file's location. On the project workstation, fresh shells can locate it from the project root using the snippet below. For a different workstation, configure the local script with the following values.

| Value | How to set it in the local script |
| --- | --- |
| JDK and MySQL homes | Point `$env:JAVA_HOME` and `$env:MYSQL_HOME` at the installed roots that contain their respective bin directories. Verify java, javac and mysql executables exist before changing the process environment. |
| Executable search path | Prepend those two bin directories to `$env:Path`. Preserve other entries and omit any duplicate copies of the two selected bins. Run the existing Maven launcher from PATH. |
| Dependency storage | Choose an existing developer-owned cache directory. Set the JVM argument `-Dmaven.repo.local=<dependency-cache>` in `$env:MAVEN_OPTS`. Quote the whole argument for paths with spaces. Preserve unrelated JVM options and replace any earlier definition of this property. |
| Wrapper distribution | Before the first wrapper download, set `MAVEN_USER_HOME` locally to the preferred development-volume directory for the wrapper distribution. It serves a separate purpose from the dependency cache. |

The workstation's default Windows PowerShell policy was Restricted with all policy scopes undefined. When that default applies to the locally authored script, select RemoteSigned for the current process as shown. Follow organization-managed policies where applicable. Each new Codex shell invocation must load the script and execute the requested tool in that same invocation.

```powershell
if (-not $env:TRIPCRAFT_ENV_SCRIPT) {
    $devRoot = (Get-Item -LiteralPath .).Parent.Parent.FullName
    $env:TRIPCRAFT_ENV_SCRIPT = Join-Path $devRoot 'Scripts/TripCraft-Environment.ps1'
}
# For the workstation's unconfigured, Restricted default only:
if ((Get-ExecutionPolicy) -eq 'Restricted' -and
    -not (Get-ExecutionPolicy -List | Where-Object { $_.ExecutionPolicy -ne 'Undefined' })) {
    Set-ExecutionPolicy -Scope Process -ExecutionPolicy RemoteSigned -Force
}
$ErrorActionPreference = 'Stop'
. $env:TRIPCRAFT_ENV_SCRIPT
java -version
javac -version
mvn -version
$env:MYSQL_HOME
```

For a version-only cache check, temporarily append `-XshowSettings:properties` to MAVEN_OPTS in the activated process, run `mvn --offline --version`, and filter the combined output to the `maven.repo.local =` line. Restore MAVEN_OPTS afterwards or exit the disposable process. Confirm Maven selected Java 21. This checks the running Maven JVM's property without resolving plugins or application dependencies.

From Phase 1, append `.\mvnw.cmd --version` and `.\mvnw.cmd clean verify` to the activation block in the same command session. Record the selected repository and first resolved artifacts separately from version-mode evidence. Report the command, profile, outcome, test counts and unavailable suites.

## Browser and visual acceptance from Phase 1

For Phase 1F, exercise both pages at 320, 390, 768, 1024 and 1440 CSS px in both themes. Verify all three theme choices, explicit preference across routes and a reload, live System updates, storage failure and the CSS fallback with JavaScript disabled. Check focus, readable monetary labels and meter contrast. Capture resource timing and paint/layout events on localhost with the browser cache disabled and record the conditions. [Currency policy](PRD.md)

For Phase 1D, compare the sample itinerary's two budget balances, both utilization meters, activity rows, accommodation total, train fare and payment ledger with the model. Check the workspace anchors, keyboard focus and return path with JavaScript disabled. Review the landing page after shared template changes. The workspace's screenshot gate covers the four review widths, with an additional 320 px reflow check when supported.

Phase 1C uses the packaged application on port 8080. For a landing-page review, check the hero and CTA above the fold, open the sample from the hero and mobile menu, follow every section anchor, and compare both meter labels with the numeric values. Check the native menu with JavaScript disabled, and with JavaScript enabled check Escape and focus return. Verify reduced-motion mode disables smooth scrolling. Store captures in a development artifact directory outside Git.

For Phase 1B, use the wrapper's `clean verify` to run the context, service and MockMvc tests. The original showcase tests cover both view names, the `trip` attribute, rendered content and links, health JSON and unavailable management routes. The budget cases cover exact cost inputs, separately summed payments, percentage rounding and boundary budgets. Use the executable JAR for a separate HTTP smoke check of both showcase pages and health. Compare the HTML with the worked example in the [product requirements](PRD.md). The four-width visual review applies to the premium frontend milestones.

Render each new or changed screen. Review screenshots at 390, 768, 1024 and 1440 CSS px with the same synthetic data. Capture browser, viewport, theme, state and any deviations in the review. Inspect default and relevant empty, error, success and loading states. Include dark mode once implemented. When browser or screenshot tooling is unavailable, record the gap and leave that visual gate pending.

| Gate | Pass condition |
| --- | --- |
| Layout | Document scroll width fits the viewport. No clipped text, overlapping controls or hidden actions at the four widths. Repeat with long destination names, 200% text enlargement and 320 CSS px reflow. Inspect content order, token spacing and type sizes against the design system. |
| Semantics and controls | Inspect landmarks, heading order, label associations, accessible names, current navigation and chart/map equivalents. Follow every visible link and execute every action. Test core links and forms with JS off. |
| Keyboard and feedback | Tab through in reading order with visible, unobscured focus. Test Enter, Space and Escape where appropriate, focus return, linked form errors and status announcements. Verify labels and feedback using the accessibility tree and a screen reader where available. |
| Appearance and motion | Verify 4.5:1 for normal text, 3:1 for large text (at least 18 pt regular or 14 pt bold) and 3:1 for essential non-text controls and graphics against adjacent colors. Check hover, focus, validation, both themes when present, forced colors and reduced motion. Target at least 24 × 24 CSS px or qualifying spacing for pointer targets, with 44 px primary controls. |
| Media and stability | Inspect responsive photo selection, intrinsic dimensions, fallback and attribution. Record cold-load image transfer, LCP and CLS under stated conditions. Check layout while images, fonts and fragments arrive. Compare with the targets in the [UI guidelines](UI_UX_GUIDELINES.md). |

## Coverage by failure mode

| Level | Planned cases and evidence |
| --- | --- |
| Java domain and service (JUnit, Mockito for collaborators) | Calendar-night rate, boundary times, adjacency, partial payments, zero budget, currency scale, rounding, negative inputs, rollback on domain failure. Use a fixed Clock for expiry. |
| MVC and validation | MockMvc exercises binding errors, allowed fields, success redirect, session login/logout, missing or invalid CSRF, anonymous/owner/other-owner access to list, read, edit, delete, nested forms and export. Verify generic missing-resource responses. |
| MySQL repository and migration | Apply all Flyway migrations to empty test schema and from the previous milestone, run validate, exercise uniqueness/FKs/checks and verify paginated projections. Use multiple rows per source when testing totals. |
| Transaction and concurrency | Synchronize two independent transactions writing overlapping intervals, editing trip dates or submitting the same expense. Check response, persisted rows and totals after both complete. Test stale versions and rollback after partial work. |
| Integration and UI | Exercise registration through expense summary with synthetic data. Inspect keyboard navigation, labels, mobile layout, chart table, empty/error states and form resubmission. Stub external services for success, malformed data, timeout and quota responses. |
| Release | Review resolved dependencies against vendor advisories, test cookie attributes through HTTPS, confirm redaction and health endpoint visibility. Record query counts, data size and latency under a reproducible workload. |

## Database isolation

Provision a disposable schema on MySQL 8.4 and distinct test-only credentials in the database phase. Grant privileges solely on that schema. Require an explicit test profile and complete test connection settings, with no fallback to development or production credentials. Before enabling Flyway or any initialization, check the configured target against a test-only allow-list and verify the selected catalog and identity via a read-only preflight. Fail closed on a mismatch.

Start with an empty isolated schema for migration tests. Seed synthetic users and trips. Use rolled-back transactions where appropriate and independent committed transactions for concurrency tests. Allocate a separate disposable schema per concurrent suite or serialize suites sharing one. Limit cleanup to verified fixture rows. CI supplies a fresh MySQL 8.4 service per integration job. Record DB checks as pending whenever the isolated target is unavailable.

## Phases 8–10 verification

The database-free suite uses deterministic RestClient stubs for search and forecasts. It checks response parsing, timeout and 429 handling, stale snapshots, disabled behavior, coordinate validation, fallback distances and preference evidence. `mysql-it` verifies the clean V4 schema and exercises account-scoped coordinate writes, versions, CSRF, personalization and explicit application. Use an isolated populated V3 schema to verify the V4 upgrade independently. Browser capture uses an isolated packaged app and fixture trip coordinates. Live provider validation is separate from required builds and consumes no quota in CI.

## Intelligence verification

The database-independent suite covers scoring and coverage, exact monetary projections, fixed-stop routing, tie-breaking, missing coordinates and bounded alternatives. The MySQL profile verifies owner scope, CSRF, application and replay, stale snapshots, route ordering and preservation of actual payments. A separate disposable populated V4 upgrade verifies the V5 defaults and financial and ownership preservation. Browser fixtures exercise provider-disabled workflows across the four supported widths and two themes.

## Phases 15–17 verification

The database-free suite tests split arithmetic and greedy settlement conservation. The MySQL profile verifies invitation state, recipient matching, session-based CSRF, role boundaries, stale approvals, concurrent reimbursements, historical obligations, recipient-only notification actions, rollback and idempotent local-time reminders. Test V6 clean and with populated V5 fixtures. Use the packaged app and disposable accounts for the four-width browser matrix.

## Phases 18–20 verification

The regression cases check INR and USD reports, PDF content, page breaks and private-field redaction, offline authorization, concurrent receipt replay, stale version, changed currency, and assistant fallback and tool syntax. The Java suite uses a deterministic chat-model stub. Chrome verification uses a disposable test JAR and an isolated profile to disconnect the tab, reopen a saved snapshot from the service-worker shell, queue an expense, reconnect, and verify the ledger. CI does not require Ollama or provider connectivity.

## Production verification

The release test matrix includes the public service, scoped MySQL workflows, browser protections, startup settings and container health. See [release acceptance](PRODUCTION_READINESS.md) for coverage and [controlled performance measurements](PERFORMANCE_REPORT.md) for results and limitations.
