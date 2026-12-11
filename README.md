# TripCraft

[![CI](https://github.com/moksh-hunter/TripCraft/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/moksh-hunter/TripCraft/actions/workflows/ci.yml)

**Intelligent Travel Planning, Budget Optimization & Adaptive Itinerary Management System**

TripCraft is designed for a traveler who wants to answer two questions in one place. What is planned for each day, and how much of the trip budget is left? Its core workflow connects a private itinerary, accommodation and transportation estimates, and a record of actual payments.

**Project status — TripCraft v1.0 Core and the v2.0 Intelligence milestone.** The public Jaipur showcase runs without MySQL by default. The authenticated workspace supports private itineraries, accommodation, transportation, expenses, Map Explorer, optional forecasts and Travel DNA. The intelligent workspace adds readiness, scenario forecasting, route optimization and adaptive alternatives. Authenticated groups can share trips, allocate expenses, track reimbursements and receive in-app notifications. Both modes preserve INR for India, USD for other destinations, and system, light and dark themes. [Core milestone](https://github.com/moksh-hunter/TripCraft/pull/5)

## Run locally

Use Java 21. Windows developers should activate the local environment in the same PowerShell session as the wrapper. See the [toolchain preflight](docs/TESTING.md).

```powershell
.\mvnw.cmd -B -ntp clean verify
java -jar target/tripcraft-0.1.0-SNAPSHOT.jar
```

On Linux and macOS, run `./mvnw -B -ntp clean verify` and the same JAR command. Maven Wrapper selects Maven 3.9.11. Add `-o` after the required artifacts have been cached. Open `http://localhost:8080/` and follow **View sample itinerary**. The health endpoint at `http://localhost:8080/actuator/health` returns `{"status":"UP"}`. Stop the local server with Ctrl+C.

## Continuous integration

GitHub Actions runs the database-independent suite and packages the JAR with Temurin Java 21 on Ubuntu. A separate job verifies migrations and authenticated workflows against disposable MySQL 8.4. Check `surefire-reports`, `tripcraft-jar` and `mysql-failsafe-reports` for seven days. The badge tracks `main`. [CI workflow](.github/workflows/ci.yml)

To run against a development database, activate the `mysql` Spring profile and supply the scoped connection settings privately. To exercise the isolated database suite, use the Maven profile `mysql-it`. [Profile setup](docs/TESTING.md#phase-2-mysql-integration)

## A trip through the planned application

1. Register, create a trip, choose dates and set a budget in one currency.
2. Arrange daily activities, see scheduling conflicts, and record stays and journeys.
3. Compare estimated costs with actual spending by category. A hotel estimate contributes to the plan once, and each payment contributes to spending once.
4. Map saved locations, review local distances, check optional weather forecasts and use Travel DNA to bring back relevant activities.

## Engineering guide

| Start here | What you will find |
| --- | --- |
| [Product requirements](docs/PRD.md) | MVP, user journeys, acceptance examples and scope |
| [UI and UX guidelines](docs/UI_UX_GUIDELINES.md) · [Design system](docs/DESIGN_SYSTEM.md) · [Screen inventory](docs/SCREEN_INVENTORY.md) | Navigation, accessible color and type, responsive components and acceptance examples |
| [Architecture](docs/ARCHITECTURE.md) · [Decisions](docs/DECISIONS.md) | Module responsibilities, request flow and trade-offs |
| [Database design](docs/DATABASE_DESIGN.md) | ER diagram, money calculations and scheduling invariants |
| [Roadmap](docs/ROADMAP.md) · [Progress](docs/PROGRESS.md) | Phase gates, verification evidence and next task |
| [Competitive analysis](docs/COMPETITIVE_ANALYSIS.md) · [API strategy](docs/API_STRATEGY.md) | Research and the zero-paid-API policy |
| [Map Explorer](docs/MAP_EXPLORER_WALKTHROUGH.md) · [Weather](docs/WEATHER_INTEGRATION_WALKTHROUGH.md) · [Travel DNA](docs/PERSONALIZATION_WALKTHROUGH.md) | Location management, provider configuration and explainable recommendations |
| [Testing](docs/TESTING.md) · [Deployment](docs/DEPLOYMENT.md) | Local toolchain, isolated tests and eventual release process |
| [Learning notes](docs/LEARNING_NOTES.md) | Spring concepts, worked examples and interview prompts |
| [Spring Boot walkthrough](docs/SPRING_BOOT_WALKTHROUGH.md) · [Persistence walkthrough](docs/PERSISTENCE_WALKTHROUGH.md) | Source-linked runtime and database internals |
| [Security walkthrough](docs/SECURITY_WALKTHROUGH.md) · [Trip management walkthrough](docs/TRIP_MANAGEMENT_WALKTHROUGH.md) | Filter chain, session security and private trip workflow |
| [Itinerary](docs/ITINERARY_WALKTHROUGH.md) · [Travel logistics](docs/TRAVEL_LOGISTICS_WALKTHROUGH.md) · [Budget](docs/BUDGET_ENGINE_WALKTHROUGH.md) | Day order and conflicts, booking estimates, payments and exact totals |
| [Contributor instructions](AGENTS.md) · [Changelog](CHANGELOG.md) | Working agreements and delivered changes |

## Technology plan

The showcase uses Java 21, Spring Boot 4.2, Spring MVC and Thymeleaf. Maven Wrapper and JUnit run verification. Flyway owns MySQL 8.4 migrations and Hibernate validates the schema before Spring Data JPA repositories run. Spring Security provides cookie-based sessions in database-enabled profiles.

## License

TripCraft is distributed under the [MIT License](LICENSE).

## Advanced travel workspace

Currency-separated analytics, four trip PDF reports, explicitly saved offline snapshots with an owner expense queue, and an assistant that reads authorized trip records are available in the authenticated workspace. Core planning and rule-based assistance work with optional providers and Ollama disabled. [Analytics and reports](docs/ANALYTICS_AND_REPORTING_WALKTHROUGH.md) · [Offline companion](docs/OFFLINE_COMPANION_WALKTHROUGH.md) · [Grounded assistant](docs/SPRING_AI_WALKTHROUGH.md)
