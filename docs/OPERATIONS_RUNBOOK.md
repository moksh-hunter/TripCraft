# Operations runbook

## Start and verify

Use `SPRING_PROFILES_ACTIVE=production` at a protected HTTPS origin. Provision a persistent MySQL 8.4 schema. Give the application a schema-scoped DML identity and optionally set a separate Flyway migration identity. Inject secrets via the host secret store. Keep application replicas at one until session handling, rate limits and reminders have shared coordination. [Deployment configuration](DEPLOYMENT.md)

- Check `GET /actuator/health/liveness` for the JVM and `GET /actuator/health/readiness` for readiness and database connectivity. Only aggregate status is public.
- Test secure login, logout, and an authorized write after Flyway and Hibernate validation succeed. Compare the deployed image digest to the reviewed build.
- When forwarding HTTPS, configure the proxy to discard client-supplied forwarding headers. Restrict application ingress to the proxy and configure the proxy peer allowlist.
- On shutdown, stop accepting new traffic, allow the graceful drain, and keep the host termination timeout greater than the configured shutdown window. Health should stop advertising readiness before traffic resumes on the replacement.

## Backup and recovery

Take a consistent encrypted backup before migration and keep it outside the container volume. Include Flyway history. Snapshot and document the database version, migration version, and artifact digest. With MySQL CLI tools, use `mysqldump --single-transaction --no-tablespaces` from a least-privileged backup identity and a protected option file. Validate the dump by restoring into an isolated schema, then compare row counts, ledger totals, schema history and a scoped sign-in. Never run Flyway clean. Reverting a container cannot automatically reverse a schema change. Use a verified compatible previous image or a separately approved database restore.

## Personal development database

Set `TRIPCRAFT_DB_URL`, `TRIPCRAFT_DB_USERNAME` and `TRIPCRAFT_DB_PASSWORD` in a private local environment. Request a read-only connectivity check before running the application against existing data. Review schema history, compatibility and backup coverage before authorizing Flyway. Keep passwords out of command arguments, source and shell history.

## Diagnose failures

- Startup validation names missing settings without echoing values. Fix configuration before cycling the process.
- A DOWN readiness response signals unavailable persistence or application readiness. Inspect application-side startup and Flyway logs, and inspect database grants, TLS trust and connection count.
- A provider warning or stale forecast should leave manual planning usable. Verify the adapter setting and policy before attempting limited live checks.
- If Ollama is absent, expect rule-based answers. Model installation and inference are optional and best kept on a separate development workstation.
- If an expense is already committed after a lost response, retry the same UUID. Conflicts require review, refresh and explicit re-entry.
- A sleeping instance can miss notification windows. Keep reminders visible as a deployment limitation when using a sleep-based hosting tier.
