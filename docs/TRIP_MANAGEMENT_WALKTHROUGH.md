# Trip management walkthrough

[TripController](../src/main/java/com/tripcraft/trip/TripController.java) binds a form record and reads the owner ID from Spring Security. It validates ordinary inputs with Bean Validation and passes a typed draft to [TripPersistence](../src/main/java/com/tripcraft/trip/TripPersistence.java). Successful submissions redirect to a GET. Validation failures re-render the form with a summary and submitted non-secret values.

```mermaid
sequenceDiagram
    Browser->>Controller: POST edit with version and CSRF token
    Controller->>Service: Principal ID and validated draft
    Service->>Repository: Find by trip ID and owner ID
    Repository-->>Service: Managed trip or no match
    Service->>Service: Check version, lifecycle and currency confirmation
    Service->>MySQL: Flush version-checked update at commit
    Controller-->>Browser: Redirect to the trip overview
```

[Trip](../src/main/java/com/tripcraft/trip/Trip.java) validates date order and MySQL-supported year range, an IANA zone, an uppercase ISO country and a nonnegative exact budget. Its planned lifecycle can advance to ongoing, then completed. A planned or ongoing trip can be cancelled. The archived timestamp is independent of lifecycle, so a restore preserves the prior status. A duplicate copies trip-level fields under the same owner and starts as planned. Currency comes from country. A currency-changing edit requires confirmation of a budget entered in the new currency.

Read methods run in read-only transactions and return view records. The dashboard uses [TripRepository](../src/main/java/com/tripcraft/trip/TripRepository.java) to page eight owner-scoped trips at a time. Search is a case-folded literal substring over title or destination. Status and archive filters are parameters. Sort options are a fixed enum and include an ID tie-breaker. Render the DTO with escaped Thymeleaf expressions, leaving lazy associations inside persistence.

The edit and lifecycle forms carry the observed version. The service rejects stale forms, and Hibernate's `@Version` predicate protects concurrent writes even when both passed the service check. The 409 page directs users back to the current record. Combined changes flush in one transaction. Flyway [V2](../src/main/resources/db/migration/V2__add_account_version_and_trip_management.sql) adds notes, archive time, an owner/archive/date index, and an account version column. V1 stays immutable. No itinerary items, booking records, expenses or external providers are needed by this workflow.
