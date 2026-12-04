# Product requirements

## Goal and users

A traveler should be able to open a trip, see the order of the day's activities and decide whether another purchase fits the budget. The MVP serves one authenticated owner per trip. A visitor can browse the landing page and register. A later read-only sharing flow will let a traveler send a limited itinerary to someone without an account.

## MVP acceptance contract

| Area | Traveler action | Observable outcome |
| --- | --- | --- |
| Account | Register, sign in, update a profile and sign out | A normalized email identifies one account. The session ends on logout. Another traveler cannot retrieve or change its private records. |
| Trips | Create, view, edit and delete a named trip with destination, dates, time zone, budget, currency and status | Same-day trips are valid. Reversed dates are rejected. The dashboard supports search, status filtering, stable sorting and pagination within the owner's trips. |
| Itinerary | Add, edit and remove a timed activity with a location and estimated cost | The timeline groups by trip-local date and shows daily totals. Adjacent activities are accepted. An overlap, an invalid duration or an out-of-range activity produces field feedback. |
| Stays | Record property, check-in, checkout, nightly rate and optional booking reference | Two nights at 50 add 100 to accommodation estimates. Changing the rate recalculates the plan. |
| Transportation | Record a flight, train, bus, cab or other journey with endpoints, times, fare and optional reference | The display preserves departure and arrival zones and rejects arrival before or at departure. |
| Budget | Enter an extra estimate or actual payment with a category and compare totals | The owner sees estimated cost, actual cost, remaining budget, utilization and category totals. Planned and actual overruns are labeled separately. A zero budget supports spending and displays an undefined percentage as a dash. |
| Interface | Navigate the dashboard, cards, forms, timeline and budget chart on mobile or desktop | Keyboard-accessible controls, visible focus, associated field errors, text equivalents for charts, confirmation for deletion, empty states and success messages support the complete workflow. |

### Demonstration scenario

For a trip budget of 300, enter two nights at 50 and a train fare of 20. The plan is 120. Enter an actual hotel payment of 90 and refresh the confirmation page. Spending remains 90, available budget is 210 and utilization is 30%. Editing the hotel estimate changes the plan while preserving the payment. A second account requesting the first account's trip receives the same private-resource response as for a missing trip.

## Milestones and boundaries

Phases 1–7 deliver the core planner. Travelers can enter destinations and locations manually throughout the MVP. Each trip has one primary destination and currency. An itinerary day is derived from activity dates. Multi-owner editing, currency conversion, bookings, payments processing and live ticket purchases are outside this design.

Phase 8 adds destination search, geocoding, forecasts and an interactive map. Evaluate routing against provider terms, quota and coverage. Phase 9 adds a revocable read-only itinerary, a destination review associated with a completed trip, PDF reports and richer cross-trip analytics. Private booking information stays visible only to the owner. Provider failure must leave the saved itinerary usable.

## Quality and release evidence

Phase 1 must deliver a polished public landing page with licensed destination imagery, responsive journal-style typography and a working link to an illustrative day plan and budget. Account and trip actions appear as their routes become available. The design contract covers 19 screens with responsive layouts, recoverable errors, keyboard access and WCAG 2.2 AA targets. Each implemented screen requires browser review against its acceptance example. [Screen inventory](SCREEN_INVENTORY.md) · [Design system](DESIGN_SYSTEM.md) · [UI and UX guidelines](UI_UX_GUIDELINES.md)

Private operations require ownership checks on the server. Errors should explain how to correct input and avoid disclosing internal details. Lists must page at the database, and totals must stay accurate across retries and edits. Phase 10 records accessibility, query-count, performance and security evidence on a documented dataset. Phase 11 verifies deployment and recovery within an approved hosting budget. Phase 12 publishes a reproducible demo and release notes.
