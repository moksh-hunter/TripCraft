# TripCraft

**Smart Travel Planner and Budget Management System**

TripCraft is designed for a traveler who wants to answer two questions in one place. What is planned for each day, and how much of the trip budget is left? Its core workflow connects a private itinerary, accommodation and transportation estimates, and a record of actual payments.

**Project status — Phase 0, foundation and planning.** This repository contains the requirements and engineering design. The first runnable milestone will be a Spring MVC landing page in Phase 1. The end-to-end travel planner is scheduled for Phase 7.

## A trip through the planned application

1. Register, create a trip, choose dates and set a budget in one currency.
2. Arrange daily activities, see scheduling conflicts, and record stays and journeys.
3. Compare estimated costs with actual spending by category. A hotel estimate contributes to the plan once, and each payment contributes to spending once.
4. Later milestones add weather and maps, revocable itinerary links, reviews and PDF export.

## Engineering guide

| Start here | What you will find |
| --- | --- |
| [Product requirements](docs/PRD.md) | MVP, user journeys, acceptance examples and scope |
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
