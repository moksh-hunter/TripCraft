# Release system design

```mermaid
sequenceDiagram
    actor User
    participant MVC as Spring Security and MVC
    participant Service as Feature service
    participant Database as MySQL
    User->>MVC: Authenticated request and CSRF on writes
    MVC->>Service: Validated DTO and authenticated account
    Service->>Database: Resolve member and scoped record
    Service->>Database: Lock trip and recheck versions on writes
    Database-->>Service: Authoritative rows
    Service-->>MVC: View model or private response
    MVC-->>User: Escaped HTML, JSON or PDF
```

```mermaid
erDiagram
    APP_USER ||--o{ TRIP : owns
    APP_USER ||--o{ TRIP_MEMBER : joins
    TRIP ||--o{ TRIP_MEMBER : grants
    TRIP ||--o{ TRIP_INVITATION : issues
    TRIP ||--o{ ACTIVITY : schedules
    TRIP ||--o{ ACCOMMODATION : includes
    TRIP ||--o{ TRANSPORTATION : includes
    TRIP ||--o{ EXPENSE : records
    EXPENSE ||--o{ EXPENSE_SHARE : allocates
    APP_USER ||--o{ EXPENSE_SHARE : owes
    TRIP ||--o{ SETTLEMENT : reconciles
    APP_USER ||--o{ NOTIFICATION : receives
    TRIP ||--o{ OFFLINE_EXPENSE_OPERATION : deduplicates
    APP_USER ||--o| TRAVEL_PREFERENCE : sets
```

Package boundaries keep authentication, trip authorization, itinerary, logistics and budget distinct. Analytics uses JDBC aggregates. Reports authorize first, read a bounded projection in a transaction, then render after the transaction. Notifications insert durable inbox entries with the original mutation. A scheduled idempotent scan handles trip-start reminders. Offline payout is intentionally limited to owner-created individual expenses with a durable digest and operation UUID. Assistant routing selects a read-only tool and uses scoped Java services after model inference.

Authorization follows the [collaboration matrix](GROUP_COLLABORATION_WALKTHROUGH.md). RouteIQ uses saved coordinates and constrained nearest-neighbor and 2-opt. SmartBudget discounts already-linked actuals from future estimates. The settlement algorithm tallies paid, allocated, sent, and received amounts by member, then matches sorted debt and credit. [RouteIQ](ROUTE_OPTIMIZATION_WALKTHROUGH.md) · [SmartBudget](SMART_BUDGET_WALKTHROUGH.md) · [Settlements](EXPENSE_SETTLEMENT_WALKTHROUGH.md)

Production serves HTTPS through a trusted edge with a private app origin and an isolated MySQL network. Normalize and bound workload before adding replicas. A shared session strategy, shared admission controls and scheduling coordination would be required to preserve behavior with multiple application processes. [Deployment](DEPLOYMENT.md)
