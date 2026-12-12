# TripCraft

**Plan the itinerary, reconcile the expenses, and carry the trip offline.**

TripCraft gives solo travelers and groups one workspace for planned activities, bookings, budgets, and shared payments. The public sample works without a database. The private workspace adds authenticated trips, collaboration, reports, offline downloads, and a grounded assistant.

![Sample analytics dashboard showing trips and spending](docs/images/analytics.jpg)

![Grounded budget assistant in dark theme](docs/images/assistant.jpg)

## What you can do

- Organize timed activities, stays, transport, and destination coordinates. Compare readiness, budget assumptions, route order, and disruption alternatives before applying a change.
- Invite editors and viewers, split expenses exactly in INR or USD, record reimbursements, and receive trip notices.
- Review spending with currency-separated analytics. Download itinerary, budget, settlement, or complete summary PDFs.
- Save an authorized trip on your device and queue a new individual expense while offline. Sync safely when connected.
- Ask the assistant about saved costs, readiness and plans. It uses verified Java calculations, with optional Spring AI routing through local Ollama.

## Stack and architecture

Java 21 · Spring Boot 4.2 · Spring MVC and Thymeleaf · Spring Security · JPA/Hibernate and JDBC · MySQL 8.4 and Flyway · PDFBox · Leaflet · Spring AI · Service Worker and IndexedDB · Maven Wrapper · GitHub Actions.

```mermaid
flowchart LR
    Browser[Browser and offline shell] --> Edge[HTTPS reverse proxy]
    Edge --> Web[Spring Security and Spring MVC]
    Web --> Services[Scoped trip and account services]
    Services --> Database[(MySQL and Flyway)]
    Services --> Optional[Optional maps, weather and loopback Ollama]
```

Spring Security resolves the account and checks request protections. Feature services resolve trip membership, validate changes and own transaction boundaries. Flyway V1–V7 evolves the schema from the account and trip records to activities, lodging, transportation, expenses, memberships, settlements, notifications and offline receipts. [System design and request flows](docs/ARCHITECTURE.md) · [Database relationship diagram](docs/DATABASE_DESIGN.md)

## Run locally

Use Java 21 and the checked-in Maven Wrapper. On Windows, use `mvnw.cmd` with the same arguments.

```shell
./mvnw -B -ntp clean verify
java -jar target/tripcraft-0.1.0-SNAPSHOT.jar
```

Open `http://localhost:8080` for the public sample. For the full workspace, create a dedicated MySQL 8.4 database and a schema-scoped user, then set the following in your local environment or secret store before starting the JAR.

| Variable | Purpose |
| --- | --- |
| `SPRING_PROFILES_ACTIVE=mysql` | Enable accounts, trips and Flyway |
| `TRIPCRAFT_DB_URL` | MySQL JDBC URL for the app schema |
| `TRIPCRAFT_DB_USERNAME` | Schema-scoped user |
| `TRIPCRAFT_DB_PASSWORD` | Secret from your local environment |
| `PORT` | Application listener port, default 8080 |

Use a disposable database and the separate `TRIPCRAFT_DB_TEST_*` variables for MySQL verification.

```shell
./mvnw -B -ntp -Pmysql-it -Dtest=TripCraftApplicationTests clean verify
```

To start a local MySQL workspace with Compose, set `TRIPCRAFT_COMPOSE_DB_PASSWORD` to a fresh local secret and run `docker compose up --build --wait`. MySQL has a named volume and no host port. [Verification setup](docs/TESTING.md) · [Production profile and hosting](docs/DEPLOYMENT.md)

## Optional providers and release status

The workspace operates with providers disabled. Tile and weather adapters require opt-in. Geocoding, discovery and road routing require approved endpoints. Local Ollama is optional and rule-based assistance is available by default. External API expenditure is capped at ₹0 by policy. [Provider settings and terms](docs/API_STRATEGY.md) · [Local assistant](docs/SPRING_AI_WALKTHROUGH.md)

Deployment is pending. Offline downloads remain readable to a person with access to the browser profile. Road-free route estimates use straight-line distances. The application uses a single-node session and scheduler design, and PDF reports have bounded detail sections. [Acceptance matrix](docs/PRODUCTION_READINESS.md) · [Security review](docs/SECURITY_AUDIT.md) · [Operations runbook](docs/OPERATIONS_RUNBOOK.md) · [Portfolio guide](docs/PORTFOLIO_GUIDE.md)

[MIT license](LICENSE)
