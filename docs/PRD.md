# Product requirements

## Goal and users

A traveler should be able to open a trip, see the order of the day's activities and decide whether another purchase fits the budget. The MVP serves one authenticated owner per trip. A visitor can browse the landing page and register. A later read-only sharing flow will let a traveler send a limited itinerary to someone without an account.

## MVP acceptance contract

| Area | Traveler action | Observable outcome |
| --- | --- | --- |
| Account | Register, sign in, update a profile and sign out | A normalized email identifies one account. The session ends on logout. Another traveler cannot retrieve or change its private records. |
| Trips | Create, view, edit, duplicate, archive and restore a named trip with destination country, dates, time zone, budget and status | A valid country determines budgeting currency. Same-day trips are valid. Existing travel records block incompatible date, zone or currency changes. |
| Itinerary | Add, edit, reorder, move and remove a timed activity with location, status and estimated cost | The timeline groups by trip-local date and shows daily totals. Adjacent activities are accepted, overlaps warn, and invalid duration or range is rejected. |
| Stays | Record property, check-in, checkout, nightly rate and optional booking reference | Two nights at 50 add 100 to accommodation estimates. Changing the rate recalculates the plan. |
| Transportation | Record a flight, train, bus, cab or other journey with endpoints, times, fare and optional reference | The display preserves departure and arrival zones and rejects arrival before or at departure. |
| Budget | Enter an extra estimate or actual payment with a category and compare totals | The owner sees estimated cost, actual cost, remaining budget, utilization and category totals. Planned and actual overruns are labeled separately. A zero budget supports spending and displays an undefined percentage as a dash. |
| Interface | Navigate the dashboard, cards, forms, timeline and budget chart on mobile or desktop | Keyboard-accessible controls, visible focus, associated field errors, text equivalents for charts, confirmation for deletion, empty states and success messages support the complete workflow. |

### Demonstration scenario

The read-only Jaipur demonstration budgets ₹15,000. Two nights at ₹2,500 and a train fare of ₹1,000 produce a plan of ₹6,000. A sample hotel payment of ₹4,500 leaves ₹10,500 available (30% spent), while planned headroom is ₹9,000 (40% planned). In the future authenticated workflow, editing a hotel estimate changes the plan while preserving the payment. A second account requesting the first account's trip receives the same private-resource response as for a missing trip.

India (`IN`) uses INR. Every other valid ISO 3166-1 alpha-2 destination country uses USD as the budgeting currency. Missing or invalid codes are rejected. The policy is independent of locale and does not describe the destination's official currency. Multi-country itineraries will need an explicit trip-level rule. Converting expenses or storing exchange rates requires separate functionality.

## Milestones and boundaries

Phase 3 delivers password-based registration, session login, logout, profile editing and password change. Registered email stays read-only. Phase 4 delivers private trip creation, viewing, editing, duplication, archive and restore, with server pagination, search and lifecycle filters. Changing budget currency requires explicit confirmation and keeps amounts as entered.

Phases 1–7 deliver the core planner. Travelers can enter destinations and locations manually throughout the MVP. Each trip has one primary destination and currency. An itinerary day is derived from activity dates. Multi-owner editing, currency conversion, bookings, payments processing and live ticket purchases are outside this design.

TripCraft's long-term goal is intelligent travel planning, budget optimization and adaptive itinerary management. Phases 8–14 introduce Map Explorer, weather, Travel DNA, explainable readiness, budget scenarios, route proposals and disruption alternatives. Users inspect evidence and approve changes. Every proposal preserves fixed commitments unless the traveler explicitly changes them.

Phases 15–20 introduce group permissions, exact expense settlement, notifications, analytics and PDF reporting, offline snapshots and queued updates, and an optional grounded local assistant. Settlement supports equal, unequal and percentage splits. Collaboration supports revocation and stale write recovery. The assistant reasons from authorized backend data with read-only tools. Core planning remains available when external providers and AI are disabled. [Roadmap](ROADMAP.md) · [Provider policy](API_STRATEGY.md)

## Quality and release evidence

Phase 1 must deliver a polished public landing page with licensed destination imagery, responsive journal-style typography and a working link to an illustrative day plan and budget. Account and trip actions appear as their routes become available. The design contract covers 19 screens with responsive layouts, recoverable errors, keyboard access and WCAG 2.2 AA targets. Each implemented screen requires browser review against its acceptance example. [Screen inventory](SCREEN_INVENTORY.md) · [Design system](DESIGN_SYSTEM.md) · [UI and UX guidelines](UI_UX_GUIDELINES.md)

Private operations require ownership or explicit role checks on the server. Errors should explain how to correct input and avoid disclosing internal details. Lists must page at the database, and totals must stay accurate across retries and edits. Phase 21 records accessibility, query-count, performance, security and recovery evidence. Phase 22 verifies deployment and rollback within an approved hosting budget. Phase 23 publishes a reproducible demo and release notes.

## Phases 8–10 delivered scope

Authenticated travelers can manage and review mapped trip locations, get clearly labeled local distances and optionally ask configured private providers for places and road routes. Weather forecasts cover seven destination-local days when the noncommercial provider is enabled. Travel DNA uses voluntarily provided preferences and the traveler's own saved activities to explain and apply recommendations. A provider outage leaves core planning and the local map available. The existing public showcase is unchanged. [Provider policy](API_STRATEGY.md#phase-810-provider-configuration)

## Phases 11–14 acceptance

A traveler can inspect weighted readiness and its evidence coverage, compare a budget scenario against the saved ledger, preview a route around fixed appointments, and review alternatives for a disruption. An approved change revalidates the current trip in a transaction. Missing locations, opening hours and forecasts remain unknown. Forecast and route decisions continue to work with optional providers disabled. [Intelligence](INTELLIGENCE_ENGINE_WALKTHROUGH.md)

## Group travel delivery

An owner can invite editors and viewers. Accepted members find shared trips through their own dashboard and see permitted planning information. Editors can make planning changes and record eligible shared payments. The group ledger computes exact shares and outstanding repayments. The notification center shows committed group events and upcoming trip reminders. Shared workspaces function with all external providers disabled. [Permissions](GROUP_COLLABORATION_WALKTHROUGH.md)

## Advanced workspace behavior

Analytics separates INR and USD and labels full-trip totals and windowed daily spending. PDFs honor existing private-field scopes. Offline users explicitly choose snapshots and may queue individual actual expenses on owned active trips. The assistant displays exact rule-based evidence when local model routing is disabled or unavailable.

## Production release gates

The release candidate preserves private, group, offline and provider-disabled workflows. Review container behavior, release acceptance evidence and secure configuration before granting hosted deployment access. Public availability awaits separate approval. [Acceptance matrix](PRODUCTION_READINESS.md)
