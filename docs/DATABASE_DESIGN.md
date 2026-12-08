# Database design

## Implemented in Phase 2

Flyway V1 creates exactly two application tables on MySQL 8.4/InnoDB. Flyway manages its own schema history. There is no seeded user, sample trip or migration that drops data.

```mermaid
erDiagram
    APP_USER ||--o{ TRIP : owns
    APP_USER {
      bigint id PK
      varchar normalized_email UK
      varchar password_hash
      varchar display_name
      timestamp created_at
      timestamp updated_at
    }
    TRIP {
      bigint id PK
      bigint owner_id FK
      char destination_country_code
      char currency_code
      date start_date
      date end_date
      decimal budget
      bigint version
    }
```

All declared columns are required. IDs are database-generated. A binary, lowercase normalized email key rejects duplicates and preserves comparison semantics. Phase 3 defines credential encoding and account lifecycle. Trip ownership is lazy and immutable through the entity. V1 restricts deleting an owner with trips and indexes `(owner_id, start_date, id)`. Owner-scoped reads return a summary inside a read-only transaction. Trip versioning is ready for Phase 4 updates.

Trip dates are inclusive local calendar dates and require a named zone. The JDBC UTC setting and microsecond audit instants preserve a common timeline. Budget uses DECIMAL(19,4), requires nonnegative values and excludes fractions smaller than a currency minor unit. The Java constructor validates real uppercase ISO countries through `TripCurrency`. SQL validates the code shape and its INR/USD pairing. There is no exchange rate or conversion.

## Planned data beyond Phase 2

Phases 3–4 add the [V2 migration](../src/main/resources/db/migration/V2__add_account_version_and_trip_management.sql). Existing accounts gain a version initialized to zero. Existing trips gain empty notes and a nullable UTC archive timestamp. The owner/archive/start/ID index supports the dashboard's scope and default order. The original V1 migration and currency constraints remain intact. New registration stores a BCrypt hash. Existing unusable hashes confer no login access and need separate remediation if real legacy accounts exist.

Each future phase adds reviewed migrations as features need them.

```mermaid
erDiagram
    AppUser ||--o{ Trip : owns
    Trip ||--o{ ItineraryDay : groups
    ItineraryDay ||--o{ Activity : schedules
    Trip ||--o{ Accommodation : includes
    Trip ||--o{ Transport : includes
    Trip ||--o{ Expense : records
    AppUser ||--o| TravelPreference : defines
    Trip ||--o{ Collaborator : authorizes
    AppUser ||--o{ Collaborator : joins
    Trip ||--o{ BudgetScenario : simulates
    Expense ||--o{ ExpenseParticipant : allocates
    Collaborator ||--o{ ExpenseParticipant : owes
    Trip ||--o{ Settlement : reconciles
    Trip ||--o{ Notification : emits
    AppUser ||--o{ SyncOperation : submits
```

## Keys and attributes

Each table has a generated BIGINT primary key `id` and UTC `created_at` and `updated_at` timestamps. Child tables carry a required `trip_id` foreign key. Fields below are required unless marked optional. Use app-level enums with named codes and corresponding database checks for bounded sets. Plan version columns on user-editable records to detect stale form submissions.

| Relation | Fields in addition to the common fields | Uniqueness, checks and access paths |
| --- | --- | --- |
| app_user | normalized_email, password_hash, display_name | Unique normalized email with a consistent comparison policy at registration and login. Store only the encoded password. |
| trip | owner_id FK to app_user, name, destination_label, destination_country_code, zone_id, start_date, end_date, budget, currency_code, status | Require a valid uppercase ISO country code and its budgeting currency. End ≥ start, budget ≥ 0. Status is PLANNED, IN_PROGRESS, COMPLETED or CANCELLED. Index (owner_id, start_date, id) for a stable list. |
| activity | title, start_at, end_at, location_label, estimated_cost | Positive interval, cost ≥ 0. Index (trip_id, start_at, id) for day and conflict queries. |
| accommodation | property_name, check_in, check_out, nightly_rate, booking_reference (optional) | Checkout after check-in, rate ≥ 0. Index (trip_id, check_in). |
| transport | mode, origin_label, destination_label, departure_at, arrival_at, departure_zone, arrival_zone, estimated_fare, ticket_reference (optional) | Arrival after departure, fare ≥ 0. Index (trip_id, departure_at). |
| expense | kind, category, description, amount, incurred_on, submission_id | Kind is PLANNED_EXTRA or ACTUAL. Amount > 0. Unique (trip_id, submission_id) enforces idempotent payment submission. Index (trip_id, kind, category). |
| trip coordinates (8) | Nullable latitude and longitude, source and fetched instant | Coordinates are optional. Validate paired bounds and provenance. |
| itinerary_day (5, when needed) | trip_id, local_date, notes, ordering | Unique (trip_id, local_date). Preserve the trip date window. |
| travel_preference (10) | user_id, pace, interests, dietary choices, consent | Unique user_id. Keep sensitive preferences opt-in and deletable. |
| budget_scenario (12) | trip_id, name, assumed amounts, reserve, version | Owner-scoped. Keep draft assumptions separate from the expense ledger. |
| collaborator (15) | trip_id, user_id, role, status, version | Unique (trip_id, user_id). Review losing access and revocation. |
| expense_participant and settlement (16) | expense/trip references, member refs, allocated/repaid amounts, idempotency key | Preserve ledger totals and ownership. Scope unique submission keys to the operation. |
| notification (17) | user_id, trip_id, type, due_at, delivered/read_at | Index owner and due status. Deduplicate by event and recipient. |
| sync_operation (19) | user_id, client operation ID, record/version, applied_at | Unique owner and operation ID. Store enough to retry safely and expire by policy. |

## Dates, transactions and relationships

- Store a trip's calendar dates as DATE and its reference time zone as an IANA identifier. Store scheduled instants as UTC with consistent fractional precision. Use the trip zone to render itinerary days. For journeys, keep endpoint display zones as well. Resolve ambiguous local times explicitly and reject nonexistent ones.
- The window runs from the start of the first date through the start of the day after the last date, exclusive. Timed items may end exactly at that boundary. Activities in the MVP fit one itinerary day, allowing midnight as the end. Stays use occupied nights in the same window, so checkout may be the following morning. Count nights by calendar dates.
- For activity intervals use `existing.start < proposed.end && proposed.start < existing.end`, excluding the edited ID. Serialize competing schedule inserts and date edits with the same owner-scoped trip-row lock, then read current rows in that transaction. Reject shrinking a trip around existing scheduled items. Expense dates represent payments or estimates and can precede departure. Freeze the trip zone once scheduling starts and preserve the destination of a reviewed trip. [MySQL locking reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html)
- Use lazy parent references and explicit projections for listings. Avoid collection fetch joins on paginated trip queries. The trip is the lifecycle owner of its children. Delete children via trip FK cascade only after an authorized trip deletion. Restrict account deletion while trips exist. Avoid cascading child operations toward a parent. Independent actual payments survive removal of a hotel, activity or journey.
- Row-local ordering and amount checks belong in the database as well as form/domain validation. Parent ranges, ownership, enum transitions and concurrent overlap checks need service transactions. Migrate forward with Flyway and set Hibernate to validate the schema. [MySQL check constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-check-constraints.html)

## Money and reconciliation

Use one supported ISO currency per trip and DECIMAL(19,4) mapped to BigDecimal for money. Persist the destination country and its budgeting currency together. The service must validate INR for `IN` and USD for any other valid ISO country; absent or invalid countries are rejected. Child amounts inherit the trip currency. Validate scale against the currency's minor units. Restrict country edits that would change the currency to trips with zero budget and no monetary entries or priced items. Conversion and multi-country trips require separate policies. Use categories such as ACTIVITY, LODGING, TRANSPORT, FOOD and OTHER. [MySQL fixed-point types](https://dev.mysql.com/doc/refman/8.4/en/fixed-point-types.html)

| Metric | Authoritative calculation |
| --- | --- |
| Estimated cost | Activity quotes + stay nights × nightly rates per stay + journey fares + PLANNED_EXTRA expenses |
| Actual spending | Sum of ACTUAL expenses, grouped by category for the breakdown |
| Remaining budget | Trip budget minus actual spending |
| Utilization | 100 × actual / budget, rounded for display. With a zero budget, display a dash. |
| Alerts | Compare estimated and actual totals separately with the trip budget. A negative remaining amount is valid. |

The booking forms own their estimates. The extra-estimate form is for costs outside those bookings. Payment entry creates one actual row with an idempotency identifier retained across retries. On duplicate submission return the existing result for the same payload, and reject conflicting reuse. Compute each source aggregate separately before combining them. Joining raw child tables can multiply rows and inflate totals. Derive totals and balances from the ledger. Introduce a day row only when day-level state warrants it.

In the Jaipur sample, two nights at ₹2,500 and a fare of ₹1,000 produce an estimate of ₹6,000. With ₹15,000 budgeted, a ₹4,500 lodging payment leaves ₹10,500 remaining. In future persistence, an idempotent retry must leave that amount unchanged.
