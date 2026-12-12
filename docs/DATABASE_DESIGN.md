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

## Phases 3–7

Phases 3–4 add the [V2 migration](../src/main/resources/db/migration/V2__add_account_version_and_trip_management.sql). Existing accounts gain a version initialized to zero. Existing trips gain empty notes and a nullable UTC archive timestamp. The owner/archive/start/ID index supports the dashboard's scope and default order. The original V1 migration and currency constraints remain intact. New registration stores a BCrypt hash. Existing unusable hashes confer no login access and need separate remediation if real legacy accounts exist.

[V3](../src/main/resources/db/migration/V3__add_core_trip_records.sql) adds `activity`, `accommodation`, `transportation`, and `expense`. Each uses a generated primary key, required parent, timestamps, version and an index for owner-scoped schedules or ledgers. The parent trip carries currency. Composite foreign keys ensure optional expense links belong to the same trip. Removing travel records detaches those links in the same transaction, preserving payment history and the captured source name. Expenses are voided and excluded from totals. Trip deletion is unavailable.

```mermaid
erDiagram
    APP_USER ||--o{ TRIP : owns
    TRIP ||--o{ ACTIVITY : schedules
    TRIP ||--o{ ACCOMMODATION : includes
    TRIP ||--o{ TRANSPORTATION : includes
    TRIP ||--o{ EXPENSE : records
    ACTIVITY o|--o{ EXPENSE : may_link
    ACCOMMODATION o|--o{ EXPENSE : may_link
    TRANSPORTATION o|--o{ EXPENSE : may_link
```

Activities have positive same-day local durations and a stable display order per date. Adjacent activities are valid. Overlap is a warning. The service rejects changing the trip date range if it would exclude an existing schedule entry, and freezes the trip zone while scheduled records exist. Stays require occupied nights. Journeys store UTC datetimes and the named endpoint zones. [Itinerary](ITINERARY_WALKTHROUGH.md) · [Logistics](TRAVEL_LOGISTICS_WALKTHROUGH.md)

## Phases 8–10

[V4](../src/main/resources/db/migration/V4__add_locations_and_travel_preferences.sql) adds optional latitude and longitude to the trip, activity and accommodation records and to each transportation endpoint. Each pair uses decimal columns at six fractional digits and a MySQL check for presence and bounds. Legacy rows retain null coordinates, their original text, costs and versions.

```mermaid
erDiagram
    APP_USER ||--o| TRAVEL_PREFERENCE : defines
    APP_USER ||--o{ TRIP : owns
    TRIP ||--o{ ACTIVITY : schedules
    TRIP ||--o{ ACCOMMODATION : includes
    TRIP ||--o{ TRANSPORTATION : includes
    TRIP ||--o{ EXPENSE : records
    TRAVEL_PREFERENCE {
      bigint user_id PK,FK
      varchar pace
      varchar travel_style
      varchar budget_style
      varchar categories
      varchar dietary
      varchar accessibility
      bigint version
      timestamp updated_at
    }
```

Travel preferences are optional. The primary key is the owner's account ID and the foreign key restricts orphaned data. Clearing preferences erases the selected values and notes while preserving row version semantics. Geographic origin URLs and routing credentials are server configuration only. [Personalization](PERSONALIZATION_WALKTHROUGH.md)

## Planned data beyond Phase 10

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
| mapped location (8) | Nullable latitude and longitude or endpoint pair | Coordinates are optional. Pair checks enforce valid ranges. |
| itinerary_day (future, if day-level state needs persistence) | trip_id, local_date, notes, ordering | Unique (trip_id, local_date). Preserve the trip date window. |
| travel_preference (10) | user_id, pace, travel_style, categories, budget_style, dietary, accessibility, version, updated_at | One versioned record per owner. Users can clear voluntary preferences. |
| budget_scenario (12) | trip_id, name, assumed amounts, reserve, version | Owner-scoped. Keep draft assumptions separate from the expense ledger. |
| collaborator (15) | trip_id, user_id, role, status, version | Unique (trip_id, user_id). Review losing access and revocation. |
| expense_participant and settlement (16) | expense/trip references, member refs, allocated/repaid amounts, idempotency key | Preserve ledger totals and ownership. Scope unique submission keys to the operation. |
| notification (17) | user_id, trip_id, type, due_at, delivered/read_at | Index owner and due status. Deduplicate by event and recipient. |
| sync_operation (19) | user_id, client operation ID, record/version, applied_at | Unique owner and operation ID. Store enough to retry safely and expire by policy. |

## Dates, transactions and relationships

- Store a trip's calendar dates as DATE and its reference time zone as an IANA identifier. Store scheduled instants as UTC with consistent fractional precision. Use the trip zone to render itinerary days. For journeys, keep endpoint display zones as well. Resolve ambiguous local times explicitly and reject nonexistent ones.
- The window runs from the start of the first date through the start of the day after the last date. Journeys may end exactly at that boundary. Activities fit one itinerary day with a strict same-day end. Stays use occupied nights within the window, so checkout may be the following morning.
- For activity intervals use `existing.start < proposed.end && proposed.start < existing.end`, excluding the edited ID. Serialize competing schedule inserts and date edits with the same owner-scoped trip-row lock, then read current rows in that transaction. Reject shrinking a trip around existing scheduled items. Expense dates represent payments or estimates and can precede departure. Freeze the trip zone once scheduling starts and preserve the destination of a reviewed trip. [MySQL locking reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html)
- Use lazy parent references and explicit projections for listings. Avoid collection fetch joins on paginated trip queries. Restrictive foreign keys protect the parent and ledger references. Independent actual payments survive removal of a hotel, activity or journey.
- Row-local ordering and amount checks belong in the database as well as form/domain validation. Parent ranges, ownership, enum transitions and concurrent overlap checks need service transactions. Migrate forward with Flyway and set Hibernate to validate the schema. [MySQL check constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-check-constraints.html)

## Money and reconciliation

Use one supported ISO currency per trip and DECIMAL(19,4) mapped to BigDecimal for money. INR applies to `IN`, USD to other valid ISO countries. Child amounts inherit the trip currency and use at most two fractional digits. Any dependent travel or ledger record blocks a currency-changing edit. Metadata-only trips use the confirmation policy described in the trip form. [Budget walkthrough](BUDGET_ENGINE_WALKTHROUGH.md)

| Metric | Authoritative calculation |
| --- | --- |
| Estimated cost | Activity quotes + stay nights × nightly rates per stay + journey fares + PLANNED_EXTRA expenses |
| Actual spending | Sum of ACTUAL expenses, grouped by category for the breakdown |
| Remaining budget | Trip budget minus actual spending |
| Utilization | 100 × estimated or actual / budget, rounded half-up to one decimal for display. With a zero budget, display a dash. |
| Alerts | Compare estimated and actual totals separately with the trip budget. A negative remaining amount is valid. |

The booking forms own their estimates. The extra-estimate form is for costs outside those bookings. Payment entry creates one actual row with an idempotency identifier retained across retries. On duplicate submission return the existing result for the same payload, and reject conflicting reuse. Compute each source aggregate separately before combining them. Joining raw child tables can multiply rows and inflate totals. Derive totals and balances from the ledger. Introduce a day row only when day-level state warrants it.

In the Jaipur sample, two nights at ₹2,500 and a fare of ₹1,000 produce an estimate of ₹6,000. With ₹15,000 budgeted, a ₹4,500 lodging payment leaves ₹10,500 remaining. In future persistence, an idempotent retry must leave that amount unchanged.

## Phases 11–14

[V5](../src/main/resources/db/migration/V5__add_planning_constraints.sql) adds a fixed emergency reserve allocation to the trip and a route lock flag to activities. Existing values default to zero reserve and unlocked. Both are versioned by their parent row. The reserve follows the trip's currency, must be between zero and budget, and uses DECIMAL(19,4) with a two-decimal check. Reducing the budget or changing currency may require reducing the reserve first. Activities retain existing foreign keys and travel details. Scenarios and disruptions have no new tables. Their short-lived approval tokens reference the authenticated session and compare trip, child and ledger state before writing.

## V6 group relationships

[V6](../src/main/resources/db/migration/V6__add_collaboration_settlements_and_notifications.sql) retains the owner on trip, adds one versioned active or former membership per trip and account, and stores hashed, account-targeted invitations. It adds nullable payer and split-method fields to actual expenses. The composite foreign key on each share binds it to the expense's trip. Settlement rows hold distinct parties, recorder, amount, submission ID and optional reversal marker. Notification rows hold an optional trip and a unique recipient/event key. UTC audit instants and restrictive foreign keys retain history, including former members' obligations. The existing trip currency governs every amount. V1–V5 records remain valid with null allocation metadata.

```mermaid
erDiagram
    APP_USER ||--o{ TRIP : owns
    TRIP ||--o{ TRIP_MEMBER : grants
    APP_USER ||--o{ TRIP_MEMBER : joins
    TRIP ||--o{ TRIP_INVITATION : offers
    TRIP ||--o{ EXPENSE : records
    EXPENSE ||--o{ EXPENSE_SHARE : allocates
    APP_USER ||--o{ EXPENSE_SHARE : participates
    TRIP ||--o{ SETTLEMENT : reconciles
    APP_USER ||--o{ NOTIFICATION : receives
    TRIP o|--o{ NOTIFICATION : concerns
```

## V7 offline expense receipts

Flyway V7 adds `offline_expense_operation`, keyed by `(trip_id, operation_id)`, with actor, canonical payload digest and application time. It records a receipt in the same transaction as an individual actual expense. A changed payload cannot reuse a consumed ID. The receipt remains after later edits and voiding. Flyway V1–V6 stay intact. Analytics uses existing trip, membership, expense-date and category indexes. Assistant history is not persisted.

## Production migration review

The deployment candidate uses the published V1–V7 migrations. InnoDB foreign keys keep trip and nested records related. Monetary columns preserve their scale and schema checks validate minor-unit consistency. Unique submissions, settlement keys and offline receipts preserve idempotency, while versions guard stale writes. Flyway validates schema history and Hibernate validates mappings at startup. [Operations runbook](OPERATIONS_RUNBOOK.md) · [Query evidence](PERFORMANCE_REPORT.md)
