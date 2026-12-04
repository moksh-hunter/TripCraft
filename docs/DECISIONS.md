# Architecture decision record

Accepted for Phase 0 design, 2026-12-04. Revisit a decision when a use case changes its assumptions. Record the new evidence and migration impact here.

| Decision | Alternative considered | Reason and consequence |
| --- | --- | --- |
| One Spring MVC deployable, packaged by business feature | Separate services or global controller/service/repository packages | A single team can change a trip and its schedule in one transaction. Feature packages group related rules. Cross-feature access needs explicit service or query boundaries. |
| Server-rendered Thymeleaf with session authentication | SPA with a separate token-based backend | Forms, redirects and HTML support the MVP in one build. CSRF tokens, session expiry and owner checks become part of every private workflow. |
| Java 21, Boot-managed dependency set and Maven Wrapper | Independently pin the Spring, Hibernate and test stacks | The Boot compatibility table covers Java 21 and Maven 3.9.11. Boot 4.2.0 was listed as stable during planning. Recheck the release, advisories and managed versions when adding the first POM. Pin the exact release and wrapper distribution at that point. |
| Flyway owns schema history, Hibernate validates mappings | Hibernate automatic updates | Reviewed migrations reproduce the schema and capture constraints and indexes. Test migration and application compatibility together. |
| One currency per trip, estimates on source items, actual payments in expenses | Mixed currencies, copied booking estimates or a balance stored on the trip | Derived totals remain traceable when a booking changes or a payment is retried. Independent aggregates avoid join multiplication. FX rates and settlement are outside the MVP. |
| Ordered trip-local schedule with explicit instants and a parent lock | Local timestamps without zones or an unlocked check before insert | Use the trip zone for calendar days and instants for ordering. A short transaction serializes conflicting writes to a single trip. Other trips can proceed independently. |
| Test against a disposable MySQL 8.4 schema and restricted test identity | Substitute an in-memory SQL dialect or share development data | Exercise actual Flyway DDL, decimal behavior, constraints and locks. Local tests require a separately provisioned target. Containers become an option when Docker is approved. |
| Implement core features before provider calls and sharing | Make weather, maps or an external API a prerequisite for trip creation | Manual destination entry keeps the core planner usable through provider outages. Share only the intended DTO fields when public access is introduced. |

Spring publishes the toolchain requirements and the managed coordinates for each Boot release. Use the official Maven Wrapper distribution and verify its checksum when adopting it. Review unmanaged client and OpenAPI compatibility when their phases begin. [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html) · [Managed coordinates](https://docs.spring.io/spring-boot/appendix/dependency-versions/coordinates.html) · [Apache Maven Wrapper](https://maven.apache.org/tools/wrapper/)
