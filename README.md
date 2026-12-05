# TripCraft

**Smart Travel Planner and Budget Management System**

TripCraft is designed for a traveler who wants to answer two questions in one place. What is planned for each day, and how much of the trip budget is left? Its core workflow connects a private itinerary, accommodation and transportation estimates, and a record of actual payments.

**Project status — Phase 1D, read-only travel workspace.** The public home introduces TripCraft through destination photography and a live preview. The Jaipur sample workspace brings the full itinerary, travel arrangements, budget and payment ledger together. The end-to-end travel planner is scheduled for Phase 7.

## Run locally

Use Java 21. Windows developers should activate the local environment in the same PowerShell session as the wrapper. See the [toolchain preflight](docs/TESTING.md).

```powershell
.\mvnw.cmd clean verify
java -jar target/tripcraft-0.1.0-SNAPSHOT.jar
```

On macOS and Linux, use `./mvnw clean verify` and the same JAR command. Open `http://localhost:8080/` and follow **View sample itinerary**. The health endpoint at `http://localhost:8080/actuator/health` returns `{"status":"UP"}`. Stop the local server with Ctrl+C.

## A trip through the planned application

1. Register, create a trip, choose dates and set a budget in one currency.
2. Arrange daily activities, see scheduling conflicts, and record stays and journeys.
3. Compare estimated costs with actual spending by category. A hotel estimate contributes to the plan once, and each payment contributes to spending once.
4. Later milestones add weather and maps, revocable itinerary links, reviews and PDF export.

## Engineering guide

| Start here | What you will find |
| --- | --- |
| [Product requirements](docs/PRD.md) | MVP, user journeys, acceptance examples and scope |
| [UI and UX guidelines](docs/UI_UX_GUIDELINES.md) · [Design system](docs/DESIGN_SYSTEM.md) · [Screen inventory](docs/SCREEN_INVENTORY.md) | Navigation, accessible color and type, responsive components and acceptance examples |
| [Architecture](docs/ARCHITECTURE.md) · [Decisions](docs/DECISIONS.md) | Module responsibilities, request flow and trade-offs |
| [Database design](docs/DATABASE_DESIGN.md) | ER diagram, money calculations and scheduling invariants |
| [Roadmap](docs/ROADMAP.md) · [Progress](docs/PROGRESS.md) | Phase gates, verification evidence and next task |
| [Testing](docs/TESTING.md) · [Deployment](docs/DEPLOYMENT.md) | Local toolchain, isolated tests and eventual release process |
| [Learning notes](docs/LEARNING_NOTES.md) | Spring concepts, worked examples and interview prompts |
| [Contributor instructions](AGENTS.md) · [Changelog](CHANGELOG.md) | Working agreements and delivered changes |

## Technology plan

Java 21, Spring Boot 4.x, Spring MVC, Thymeleaf and Bootstrap 5 will serve the web experience. Spring Security will manage sessions. Spring Data JPA and Hibernate will use a MySQL 8.4 schema versioned with Flyway. Maven Wrapper and JUnit will provide the build and verification entry point from Phase 1.

## License

TripCraft is distributed under the [MIT License](LICENSE).
