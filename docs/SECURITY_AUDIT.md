# Release security review

The review follows the relevant OWASP application risks and focuses on the authenticated workspace, public browser surface, and production configuration. It combines source review, unit tests, disposable MySQL HTTP tests, and browser workflows.

| Risk | Controls and review |
| --- | --- |
| Authentication and sessions | BCrypt cost 12, bounded login throttle, session fixation rotation, server-side expiration, HttpOnly and SameSite=Lax cookies. Production requires Secure cookies. Password changes expire account sessions and clear supported local browser storage. |
| CSRF and mass assignment | Session-backed CSRF on writes, validated form DTOs, and account identity from Spring Security. Offline sync obtains a current token in memory. |
| Access control and IDOR | TripScope resolves owner or active membership, locks parent trips for mutations, and checks nested IDs inside the parent scope. Trip, report, snapshot, notification and assistant routes repeat authorization at their boundaries. |
| Private fields | Owner-only notes and bookings are selected or masked on the server. Offline snapshots omit both, assistant inference receives only the question and tool descriptors, and inbox payloads contain only event details required for navigation. |
| XSS and framing | Thymeleaf escapes content and offline views set textContent. CSP restricts scripts, workers and browser requests to same origin. Leaflet needs inline style support and may load images from the explicit public tile host. Frames, plugins and base URL overrides are blocked. |
| Injection and redirects | JDBC binds user values. Table or section selection uses closed enums. PDF filenames derive from numeric ID and report type. Optional provider hosts are operator settings, HTTPS-only, and redirects are disabled. |
| Invitation and approval tokens | Invitation fragments contain a random token whose digest is stored and recipient-scoped. Proposal tickets are session-bound and short-lived, and application rechecks trip and ledger versions. |
| Offline replay and model safety | Sync receipt compares actor and payload digest under the trip lock. The model can select one allowlisted tool with empty arguments. Java resolves the account and trip and formats financial evidence independently. |
| Resource limits and observability | Bounded report rows and concurrency, capped saved snapshots and queue, bounded model inference, request-log details disabled, minimal health groups. |

Operational residual risks include single-process login limits, shared browser profile access to downloaded snapshots, local inference operator trust, and the need for an edge abuse policy before public signup. The production proxy must remove client-supplied forwarding headers and send its own. Client IP attribution assumes the explicit peer allowlist is correct.

## Dependency review

The Maven Dependency Plugin resolved the complete graph. OSV querybatch received 152 exact-version Maven and npm entries, including vendored Leaflet 1.9.4. The endpoint returned zero matches for that inventory. The check covers advisory data available at query time. Container OS, JDK, Maven plugins, and native components require separate vendor and image review. The runtime stays on Java 21 and the reviewed Spring Boot 4.2.0 parent. [OWASP Top 10](https://owasp.org/www-project-top-ten/) · [OSV API](https://google.github.io/osv.dev/api/)

The Tomcat vendor advisory lists CVE-2026-133325 for clustered TLS-PSK on 11.0.28–11.0.29. TripCraft uses embedded single-node Tomcat and does not configure clustering or TLS-PSK. The selected amd64 Temurin image uses the vendor's Java 21.0.13.1 security update for CVE-2026-114938. [Tomcat advisories](https://tomcat.apache.org/security-11.html) · [Temurin security update](https://adoptium.net/news/2026/11/eclipse-temurin-8u514-110331-170211-210131-25051-27011-available/)
