# TripCraft

[![CI](https://github.com/moksh-hunter/TripCraft/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/moksh-hunter/TripCraft/actions/workflows/ci.yml)

**Smart Travel Planner and Budget Management System**

TripCraft is designed for a traveler who wants to answer two questions in one place. What is planned for each day, and how much of the trip budget is left? Its core workflow connects a private itinerary, accommodation and transportation estimates, and a record of actual payments.

**Project status — Phase 1, read-only itinerary showcase.** The public home and Jaipur workspace demonstrate a daily itinerary, lodging, transport and budgeting. The ₹15,000 sample budget demonstrates the India-to-INR rule. Trips outside India use USD for budgeting. Both pages support system, light and dark themes. Accounts, saved trips and public deployment belong to later milestones.

## Run locally

Use Java 21. Windows developers should activate the local environment in the same PowerShell session as the wrapper. See the [toolchain preflight](docs/TESTING.md).

```powershell
.\mvnw.cmd -B -ntp clean verify
java -jar target/tripcraft-0.1.0-SNAPSHOT.jar
```

On Linux and macOS, run `./mvnw -B -ntp clean verify` and the same JAR command. Maven Wrapper selects Maven 3.9.11. Add `-o` after the required artifacts have been cached. Open `http://localhost:8080/` and follow **View sample itinerary**. The health endpoint at `http://localhost:8080/actuator/health` returns `{"status":"UP"}`. Stop the local server with Ctrl+C.

## Continuous integration

GitHub Actions runs the 68-test suite and packages the JAR with Temurin Java 21 on Ubuntu. Each run lists available `surefire-reports` and `tripcraft-jar` artifacts for seven days. The badge tracks `main`. Use the pull request's Checks tab for feature-branch results. [CI workflow](.github/workflows/ci.yml)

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

The showcase uses Java 21, Spring Boot 4.2, Spring MVC and Thymeleaf. Maven Wrapper and JUnit run the build and verification. Later milestones add Spring Security sessions and a MySQL 8.4 schema managed by Flyway with Spring Data JPA and Hibernate.

## License

TripCraft is distributed under the [MIT License](LICENSE).
