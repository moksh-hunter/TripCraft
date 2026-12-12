# Engineering interview preparation

## Beginner

- **What do Java records and Java Time model here?** Records represent form and projection values. Local dates model itinerary days, while transportation stores UTC values and endpoint zones.
- **How do IoC and constructor injection relate?** Spring constructs controllers, application services and adapters from explicit dependencies. MVC binds validated inputs and Thymeleaf renders the response.
- **Where do JPA, JDBC, HikariCP and Flyway fit?** JPA manages transactional entities, JDBC projects bounded reads, Hikari reuses connections, and Flyway versions the schema.
- **How does session-based authentication work?** Spring Security validates BCrypt credentials, rotates the session and resolves an account principal. CSRF protects browser-originated writes.

## Intermediate

- **Why use BigDecimal and minor units?** BigDecimal preserves exact sums; integer units let the allocator distribute indivisible remainders deterministically.
- **What problem does optimistic locking solve?** A client can detect a stale edit instead of overwriting a newer record. Parent locking serializes critical money and membership changes.
- **How do bounded caching and rate limits help provider integrations?** Cache key, TTL, request budget and response limits prevent repeated work and keep requests predictable.
- **Why use Haversine, nearest-neighbor and 2-opt?** Haversine estimates great-circle cost, the greedy seed provides a usable order, and 2-opt searches for local improvements with fixed constraints.
- **Why do Java events persist inbox rows transactionally?** Rolled-back modifications cannot create misleading inbox items. A recipient/event uniqueness key handles scheduled repeats.

## Advanced and scenarios

- **A settlement request is retried concurrently. What prevents double recording?** Describe parent locking, the submission identifier, balance validation, and the immutable reversal model.
- **An offline client timed out after committing. What does the receipt guarantee?** The same actor and payload resolve to the prior outcome. An ID with a changed payload conflicts.
- **A viewer modifies an HTML form locally. Where is the rejection enforced?** The service resolves current membership and its actual capability. Describe the nested-resource lookup and parent scope.
- **The model requests an arbitrary mutation. What happens?** The adapter accepts a single known read-only tool with empty arguments. Java supplies the authorized context and never renders model prose.
- **The app is behind a reverse proxy. Which headers are trustworthy?** The app trusts only configured proxy peers. The edge strips untrusted forwarding headers, enforces HTTPS, and forwards verified protocol.
- **How would you ship or scale the app?** Explain the pinned multi-stage Docker build, non-root runtime, CI gates, isolated persistence, backup/restore verification, and the changes needed before scaling in-memory sessions and rate limits.
