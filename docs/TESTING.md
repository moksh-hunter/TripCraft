# Verification strategy

## Phase 0 checks

Inspect the branch diff and staged names, check relative documentation links, validate the intended file inventory and verify the original license blob. Use `git diff --cached --check` and representative `git check-ignore` cases for build output, local configuration, private keys and a future Flyway migration and wrapper. Review the actual staged contents for credentials and workstation paths. Application test results begin with Phase 1.

## Windows build preflight from Phase 1

In the current PowerShell session set `TRIPCRAFT_JDK_HOME` to the installed JDK 21 directory and `TRIPCRAFT_MAVEN_REPO` to the existing D: dependency repository. These two names are local command inputs. The following commands ensure that this shell and Maven select those locations. Set `MAVEN_USER_HOME` locally to a D: directory for wrapper distribution storage before its first download.

```powershell
$env:JAVA_HOME = (Resolve-Path -LiteralPath $env:TRIPCRAFT_JDK_HOME).Path
$env:Path = (Join-Path $env:JAVA_HOME 'bin') + [IO.Path]::PathSeparator + $env:Path
$dependencyRepo = (Resolve-Path -LiteralPath $env:TRIPCRAFT_MAVEN_REPO).Path
java -version
.\mvnw.cmd --version
.\mvnw.cmd "-Dmaven.repo.local=$dependencyRepo" -X validate | Select-String -SimpleMatch 'Using local repository at'
if ($LASTEXITCODE -ne 0) { throw 'Maven repository preflight failed' }
.\mvnw.cmd "-Dmaven.repo.local=$dependencyRepo" clean verify
```

Confirm that Maven reports Java 21 and that its repository line shows the selected D: cache before starting the build. Report the command, profile, outcome, test counts and any unavailable suite. A passing slice suite provides evidence for that slice only.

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

Start with an empty isolated schema for migration tests. Seed synthetic users and trips. Use rolled-back transactions where appropriate and independent committed transactions for concurrency tests. Allocate a separate disposable schema per concurrent suite or serialize suites sharing one. Limit cleanup to the verified test schema. Later CI can supply a fresh MySQL 8.4 service per job. Record DB checks as pending whenever the isolated target is unavailable.
