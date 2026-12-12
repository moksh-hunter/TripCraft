# Production readiness and acceptance

PR #9 established the v3.0 Advanced Platform baseline at `ee49da94da6e8330e1834fac244545826771d705`. This milestone prepares a release candidate. A production URL depends on operator approval and hosted staging verification. [Advanced Platform merge](https://github.com/moksh-hunter/TripCraft/pull/9) · [Post-merge CI](https://github.com/moksh-hunter/TripCraft/actions/runs/48751786826)

| Capability | Status | Evidence or limits |
| --- | --- | --- |
| Landing page and sample itinerary | Verified | Showcase controller and packaged public routes |
| Registration and sign-in | Verified | Workspace HTTP flow, BCrypt and CSRF |
| Profile and password change | Verified | Account route tests and forced session expiration |
| Trip dashboard | Verified | Search, pagination and account separation |
| Create and edit trips | Verified | Ownership, optimistic version and lifecycle tests |
| Duplicate trip | Verified | Metadata-only copy preserves financial history |
| Archive and restore | Verified | Archived records readable, writes conflict |
| Itinerary | Verified | Timed, ordered activities and nested-ID boundaries |
| Accommodation | Verified | Occupied nights, exact rates and private booking fields |
| Transportation | Verified | Zoned endpoint times and scoped journey records |
| Budget and expense ledger | Verified | Exact planned and actual amounts, source links and voiding |
| Map Explorer | Optional, live tiles verified | Saved coordinates and manual input available; Jaipur tile evidence from Phase 20 |
| Weather | Optional, live verified | Jaipur Open-Meteo source and fetched time verified in Phase 20 |
| Travel DNA | Verified | Account-scoped preferences and saved suggestions |
| TripCraft Intelligence | Verified | Separate readiness and coverage; missing evidence is explicit |
| SmartBudget | Verified | BigDecimal scenarios credit linked actuals |
| RouteIQ | Verified | Bounded straight-line optimization with fixed-slot rules |
| Adaptive Plan B | Verified | Read-only previews and explicit application of supported changes |
| Group collaboration | Verified | Owner, editor and viewer scope, history survives revocation |
| Invitations and permissions | Verified | Recipient matching, expiry, replay and cross-account denial |
| Expense splitting | Verified | Equal, selected, exact and percentage methods conserve minor units |
| Settlements and reversals | Verified | Reimbursement history is separate from travel spending |
| Notifications and reminders | Verified | Owned inbox, committed events and durable reminder uniqueness |
| Analytics | Verified | Date and trip filters, separate INR and USD, group aggregates |
| PDF reports | Verified | Four authorized types, exact totals, timezone and redaction; PDF/UA remains outside scope |
| Offline companion | Verified | Browser opt-in, reconnect, privacy and logout; browser-profile access remains a limitation |
| Offline expense sync | Verified | Owner-only additive expense, version and currency rechecks, transactional replay receipts |
| Grounded assistant | Verified rule-based, optional model unconfigured | Exact evidence and stubbed model routing; a real Ollama runtime is pending |
| Responsive themes | Verified on reviewed workflows | Four widths and light/dark evidence, plus system preference and keyboard checks |

Geocoding, discovery and road routing are optional and unconfigured. The app requires an approved HTTPS origin and the applicable operator identification or scoped key. RouteIQ remains a straight-line planning aid. [Provider policy](API_STRATEGY.md)

Existing personal MySQL connectivity remains pending. All migration and performance evidence comes from disposable instances. [Operations runbook](OPERATIONS_RUNBOOK.md)
