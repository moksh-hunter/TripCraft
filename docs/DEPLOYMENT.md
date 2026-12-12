# Deployment guide

Deployment status is **pending authorization and hosted staging verification**. The container and production profile target a single application process behind an HTTPS endpoint with persistent MySQL 8.4.

## Runtime configuration

| Variable | Production use |
| --- | --- |
| `SPRING_PROFILES_ACTIVE=production` | Enable the MySQL-backed production profile |
| `PORT` | Application port, defaults to 8080 |
| `TRIPCRAFT_PUBLIC_URL` | Required canonical HTTPS origin with no path prefix |
| `TRIPCRAFT_TRUSTED_PROXY_PATTERN` | Explicit Tomcat peer IP regex. The default trusts loopback only |
| `TRIPCRAFT_DB_URL` | MySQL JDBC URL without username or password. Use `sslMode=VERIFY_IDENTITY` with the provider CA for hosted database traffic |
| `TRIPCRAFT_DB_USERNAME`, `TRIPCRAFT_DB_PASSWORD` | Required database login values from a secret store |
| `TRIPCRAFT_MIGRATION_USERNAME`, `TRIPCRAFT_MIGRATION_PASSWORD` | Optional dedicated Flyway identity. Set both, or use the datasource identity |
| `TRIPCRAFT_DB_POOL_SIZE`, `TRIPCRAFT_DB_ACQUIRE_TIMEOUT_MS` | Defaults 5 connections and 5000 ms |
| `TRIPCRAFT_LOG_LEVEL` | Default INFO. Preserve request-detail masking |
| `TRIPCRAFT_NOTIFICATIONS_REMINDER_DELAY_MS` | Defaults to 300000 ms |
| Provider and model settings | See provider and Ollama walkthroughs. Core features run with both disabled |

Production requires Secure cookies and enables HSTS on HTTPS requests. Strip forwarded headers from clients at the edge and inject verified protocol information. Keep the application port and the database inaccessible from untrusted networks. Readiness includes MySQL. The application drains on SIGTERM. A single instance preserves process-local login throttles, sessions, and scheduler assumptions.

The pinned Temurin multi-stage Dockerfile builds from source with the Maven Wrapper by default and executes as UID 10001. GitHub Actions verifies the runtime image using the executable JAR from the same run's Linux test job, with artifact digest enforcement. This avoids a second distribution download and tests the artifact that passed the build. Local Compose starts isolated MySQL 8.4 and a loopback-only application port. Supply a generated `TRIPCRAFT_COMPOSE_DB_PASSWORD` and run `docker compose up --build --wait`. `docker compose down` preserves the database volume. Before deploying, verify the database CA, grants and migration identity against staging. Review migrations and take a consistent backup.

## Free hosting feasibility

Official offerings reviewed 2026-12-12. Verify the plan and region again before granting access or provisioning resources.

| Option | Application and database | Cost caveats and fit |
| --- | --- | --- |
| Render Free + Aiven for MySQL Free | Render can build the Java 21 Dockerfile from an authorized private GitHub repository, offers HTTPS and a provider subdomain, and accepts environment variables. Aiven provides persistent single-node MySQL, 1 GB disk, 1 GB RAM, 76 connections and backups. | Candidate for a small portfolio demo, subject to verifying the actual MySQL server version, privileges, TLS, 512 MB app limits, and reliable egress. Render has 750 free instance hours per workspace, spins down after 15 minutes, and limits bandwidth/build minutes. Aiven can pause inactive services. Keep both on free plans without payment methods. [Render limits](https://render.com/docs/free) · [Render Git access](https://render.com/docs/git-provider) · [Aiven Free MySQL](https://aiven.io/docs/products/mysql/concepts/mysql-free-tier) |
| OCI Always Free | ARM VM capacity and home-region Always Free HeatWave where available. A VM can also host the app and a private MySQL container on persistent storage. | Capacity and region restrictions apply. OCI requests a payment card for verification, so provisioning is outside this milestone. A public hostname and TLS still need setup. [OCI Free Tier](https://www.oracle.com/cloud/free/) · [HeatWave Always Free](https://docs.oracle.com/en-us/iaas/mysql-database/doc/creating-always-free-db-system.html) |
| Already-owned server + HTTPS reverse proxy | Java 21 app and private MySQL on persistent local storage. An approved tunnel can give external HTTPS reachability without opening MySQL. | No new infrastructure bill if the host and domain already exist. Operator owns uptime, backups, DNS and patching. Cloudflare requires an account and domain for a stable published application. [Cloudflare Tunnel requirements](https://developers.cloudflare.com/tunnel/get-started/) |

Prefer an existing secured host for control of storage and reminder uptime. If one is unavailable, try Render plus Aiven only as an approved demo after measuring its app memory and TLS-connected database behavior. Neither option has been provisioned or verified as a public deployment. Sleep-based plans may miss reminder windows. Keep Ollama off on constrained hosting.

## Authorized deployment sequence

After approval, create or select the database on the chosen free plan, verify MySQL compatibility, and configure secrets in the provider dashboard. Link only this private repository if the selected host requires GitHub access. Disable automatic deployment and paid upgrades. Deploy a reviewed image or commit manually. Verify HTTPS redirects, Secure cookies, readiness, database persistence after restart, and one full staging journey before recording a live URL. [Operations runbook](OPERATIONS_RUNBOOK.md)
