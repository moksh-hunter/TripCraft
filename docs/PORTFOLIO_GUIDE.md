# Portfolio and demonstration guide

TripCraft brings personal and group itinerary planning, exact expense tracking, explainable planning tools, and offline trip access into one Spring Boot workspace.

**Resume entry:** Built a Java 21 travel planning application with Spring MVC, Thymeleaf, MySQL, Flyway, and Spring Security. Implemented transactional group settlements, constrained itinerary optimization, authorization-aware PDF exports, idempotent offline synchronization, and a rule-based assistant with optional Spring AI routing. Verified behavior with Maven, disposable MySQL, browser scenarios, and GitHub Actions.

## Demonstration sequence

1. Start the showcase without a database and open the sample plan.
2. Start MySQL mode with disposable data. Create a trip, add activities and expenses, and show separate estimates and actuals.
3. Compare route ordering and budget assumptions, then show how a stale preview is rejected.
4. Invite an editor and a viewer. Split a shared expense, record a reimbursement, and open the recipient inbox.
5. Download a private report. Save a trip offline, queue an individual expense, reconnect, and sync once.
6. Ask the rule-based assistant a budget question and follow its link to the authoritative ledger.

The main engineering decisions are a single transaction ledger, active membership with retained financial history, exact integer minor units for group allocation, Haversine plus nearest-neighbor and 2-opt for route suggestions, and a small typed boundary for optional model classification. Deployment and public publication await approval. [Acceptance matrix](PRODUCTION_READINESS.md) · [Architecture](ARCHITECTURE.md) · [Security review](SECURITY_AUDIT.md)
