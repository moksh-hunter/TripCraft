# Deployment plan

Phase 22 owns public deployment. CI retains the executable JAR for seven days. The default runtime serves the read-only showcase. To run the extracted CI JAR locally with Java 21, use `java -jar tripcraft-0.1.0-SNAPSHOT.jar`. [Local startup](../README.md#run-locally)

## Configuration by environment

Apply V3 through Flyway before serving core-planner requests. Use the established migration identity, preserve backups, and verify schema validation and existing ledger rows after upgrade. No provider keys are required for itinerary, logistics, or budget functions.

The default profile serves the public sample. `mysql` enables accounts and trips with environment-backed datasource properties. `mysql-test` accepts dedicated test database credentials. For a future HTTPS deployment set `TRIPCRAFT_SECURE_COOKIE=true`, limit trusted proxy addresses, use a shared policy for rate limits and session revocation if scaling beyond one app process, and provision account recovery separately. [Security walkthrough](SECURITY_WALKTHROUGH.md)

| Environment | Planned configuration |
| --- | --- |
| Development | For persistence, activate `mysql` with MySQL 8.4, schema `tripcraft_db` and dedicated `tripcraft_user`. Supply credentials privately in the process environment. The default showcase needs no database. |
| Test | Require a disposable MySQL schema, test-only credentials and explicit target validation before migrations. See [database isolation](TESTING.md). |
| Production | Build a versioned container image. Use an external MySQL service, a runtime account with required data privileges only and a separately scoped identity for migrations. Inject secrets from the host. Enforce HTTPS and secure cookies. |

The `mysql` profile reads `TRIPCRAFT_DB_URL`, `TRIPCRAFT_DB_USERNAME` and `TRIPCRAFT_DB_PASSWORD`. The `mysql-test` profile reads separate variables. Hikari allows at most five connections, zero minimum idle and a five-second acquisition timeout. Future deployment must tune the pool per instance, use verified TLS, and separate Flyway DDL privileges from runtime DML. Keep values out of command history, logs and source control. [Database verification](TESTING.md)

## Release procedure to implement

1. At deployment time compare actual free quotas for Java memory, MySQL storage, backups, egress, sleeping instances, domains, TLS and payment requirements. Record the chosen option and its limits. Obtain approval before creating paid resources or publishing the service.
2. Have GitHub Actions verify the Maven build and migrations on isolated MySQL. Build the image once from the reviewed commit and identify it by digest. Exercise the same image locally with Docker Compose when Docker is authorized.
3. Back up the database, restore it to an isolated target and verify row counts and representative itinerary and budget reads. Protect backups with encryption, restricted access and a documented retention window.
4. Apply reviewed migrations, start the application with production credentials and verify readiness before routing traffic. Expose minimal Actuator health status, restrict detailed management endpoints and trust forwarded headers only from the configured proxy.
5. Smoke-test login, ownership isolation, CSRF, secure cookies, itinerary reads and budget totals with synthetic data. Record image digest, migration version, health result and deployment URL after verification.
6. On failure stop rollout. Reuse the previous image if it supports the migrated schema. Otherwise apply a reviewed forward fix or restore the verified backup under a recovery plan that accounts for writes since backup. Re-run health and data checks before resuming traffic.

## Optional geographic configuration

The authenticated workspace runs with every external service off. Review attribution, permitted retention, charging and privacy before enabling an optional service. Configure trusted private HTTPS origins and optional secrets through server environment settings and leave the hosted weather adapter disabled unless eligibility is confirmed. Plan quotas across all processes before increasing replica count. [Provider settings and limits](API_STRATEGY.md#phase-810-provider-configuration)

## Decision-support operation

Intelligence features require the existing persistence profile. Their local calculations need neither API credentials nor a provider. Proposal tokens follow the existing single-instance authenticated session requirement. A restart or expired session requires a fresh preview. Validate the V5 migration against a backed-up staging copy in future launch reviews.

## In-app reminders

Set `TRIPCRAFT_NOTIFICATIONS_REMINDER_DELAY_MS` to change the default five-minute scheduler delay. Each sweep is bounded and uses a persistent deduplication key. A deployment that is down throughout a trip's reminder day can miss that reminder. Deliveries, invitations and repayments require no external service. [Notification architecture](NOTIFICATIONS_WALKTHROUGH.md)

## Offline and optional local AI configuration

Serve the offline shell from the same origin as the workspace over HTTPS. Keep the manifest, service worker and local static assets available at the root. The worker caches its allowlisted shell and uses manual expense synchronization. Apply Flyway V7 before accepting sync traffic. Keep Ollama disabled unless an operator has provisioned a local model and loopback server. The production deployment milestone is separate. [Offline configuration](OFFLINE_COMPANION_WALKTHROUGH.md) · [Local assistant](SPRING_AI_WALKTHROUGH.md)
