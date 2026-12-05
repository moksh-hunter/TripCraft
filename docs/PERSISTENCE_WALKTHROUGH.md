# Persistence walkthrough

The default profile serves the showcase. The `mysql` profile reads private development credentials and `mysql-test` uses distinct, isolated test inputs. [Runtime configuration](../src/main/resources/application.properties) selects datasource auto-configuration, Flyway and validation. [Profile setup](TESTING.md)

```mermaid
flowchart LR
    Config["Profile and environment"] --> Pool["Hikari DataSource"]
    Pool --> JDBC["MySQL Connector/J"]
    JDBC --> MySQL[(MySQL)]
    Flyway["Flyway V1 and schema history"] --> Pool
    Hibernate["Hibernate and schema validation"] --> Pool
    Repository["Spring Data repository proxy"] --> EntityManager["JPA EntityManager"]
    EntityManager --> Hibernate
```

JDBC is Java's connection and SQL API. A `DataSource` supplies connections. Hikari pools physical connections that Connector/J establishes with MySQL. Flyway records versions and checksums, applies pending migrations, and starts before Hibernate schema validation. [V1 migration](../src/main/resources/db/migration/V1__create_account_and_trip.sql)

JPA specifies entity mappings and the `EntityManager`. Hibernate implements them. New objects are transient. Managed entities belong to a persistence context, detached objects are outside it, and removed entities have deletions queued. The context tracks identity and dirty state. Flush sends SQL. Commit makes the transaction durable. A row using identity generation can be inserted early to obtain its ID.

Spring Data provides proxies for [account queries](../src/main/java/com/tripcraft/account/UserAccountRepository.java) and [trip queries](../src/main/java/com/tripcraft/trip/TripRepository.java). It derives predicates and binds values from method arguments. [TripPersistence](../src/main/java/com/tripcraft/trip/TripPersistence.java) uses a read-only transaction to project a trip by owner into an immutable summary. Private controllers and authenticated principals are future work.

The transaction manager binds an EntityManager and connection to the transaction. Atomicity makes a unit of writes succeed or fail together. Consistency relies on constraints and domain rules. Isolation governs concurrent visibility. Durability relies on commits and storage configuration. An unchecked failure triggers rollback by default. [Integration tests](../src/test/java/com/tripcraft/trip/MySqlPersistenceIT.java) show committed data surviving a fresh context and an intentional exception rolling back both account and trip.

[Trip](../src/main/java/com/tripcraft/trip/Trip.java) owns a lazy many-to-one association and an optimistic version. Open-session-in-view is disabled. Return a projection or fetch explicitly within a transaction. Reading the owner lazily for every trip can produce an N+1 query pattern. Indexes support owner/date and normalized email lookups. Use execution plans and representative data before adding indexes. [Database design](DATABASE_DESIGN.md)

For connection failures, check version, schema and grants with an authorized client. For Flyway errors, inspect recorded migration versions and checksums. For Hibernate errors, compare mapped fields with the reviewed SQL. Future production separates DDL and runtime identities, verifies TLS, injects secrets, tunes pool size and exercises backups and recovery. [Deployment plan](DEPLOYMENT.md)
