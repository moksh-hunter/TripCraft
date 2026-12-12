# TripCraft UI and UX guidelines

## Design around the traveler's next decision

On a trip morning, a traveler needs the next stop, its local time and the day's plan. While booking a stay, the same traveler needs the estimate and the amount still available. Bring that information to the top of its screen. Keep editing tools close to the records they change.

TripCraft's visual identity pairs a destination photograph with a compact itinerary that reads like a travel journal. Use a bold place name, a dated sequence of stops connected by a fine route line, and right-aligned currency figures. Carry these details from the public sample into the private trip. Study Airbnb's quality of travel imagery, Wanderlog's day-level organization and Linear's compact controls. Compose original layouts and copy. Reserve broad photography for the landing page and trip covers. In forms and ledgers, spend the space on information.

## Journeys and navigation

Overview, Itinerary, Accommodation, Transportation and Budget share one trip navigation. Timeline rows show dates and booking status alongside exact amounts. Budget separates the two balances and gives overruns a text warning. Links and forms support the main flows without JavaScript.

The private workspace pairs a desktop sidebar with wrapping navigation on smaller screens. A trip overview presents destination, dates, status, exact budget and notes before contextual actions. Archived trips use a separate list with an explicit restore action. Login and registration use the existing destination photography and semantic theme tokens. Forms keep labeled native controls and show a summary for server validation. A stale version page directs users back to the latest record.

| Traveler goal | Path through the interface | Return point |
| --- | --- | --- |
| Understand the product | Public home → “View sample itinerary” → dated sample and budget example | The sample works on the landing page from Phase 1. Add account entry points when authentication ships. |
| Start planning | Register or sign in → dashboard → create trip → overview → add first activity | Return to the new trip with its dates, currency and next action visible. |
| Change the plan | My trips → select trip → itinerary day → edit activity | Keep the selected day on save or cancel. Show a timing conflict beside the interval. |
| Reconcile a cost | Trip → budget → add actual payment → review remaining balance | Return to the ledger and announce the updated total. Identify estimate and actual separately. |
| Share later | Trip → sharing → preview reader view → create or revoke link | Keep grant controls private. The reader sees only the redacted itinerary. |

Public navigation contains the wordmark, sample link and available account actions. The authenticated shell has Dashboard, My trips and Profile. In an owned trip, show a link back to My trips, destination and dates, then Overview, Itinerary, Stays, Transport and Budget as those sections ship. Use ordinary links with an identifiable current page. Use buttons for actions. Keep destination tools inside the trip when Phase 8 arrives. Shared pages use a separate public shell.

The public header also offers a keyboard-accessible theme selector. System mode follows the device setting and works without scripts. Both budget views use the trip currency and keep numeric amounts and utilization labels visible in each theme. The Jaipur preview shows ₹15,000 budgeted, ₹4,500 spent and ₹10,500 remaining.

## Responsive composition

The future authenticated workspace uses a persistent sidebar on wide screens and a labelled disclosure with ordinary links on small screens. Keep destination imagery in the trip overview and prioritize date, budget and the next scheduled item. Link map markers to corresponding itinerary rows without trapping focus. Provide a list with equivalent actions when the map is unavailable.

Readiness shows reasons and suggested corrections. Plan B and RouteIQ show before/after changes, confidence and a confirm action. SmartBudget distinguishes assumptions from actual amounts. Offline status separates saved snapshots from queued changes and offers a retry or conflict review. Show empty, pending and failed states beside the affected region so existing trip details stay usable.

At 390 CSS px put the page title and primary action before the content. Stack itinerary and budget summaries in reading order. Use a labeled menu disclosure when links run out of room. At 768 px allow paired compact fields and two trip cards where content fits. At 1024 px use a main column and summary rail on overview pages. At 1440 px cap content width and keep the extra space at the edges. Let controls wrap and long place names grow vertically. Keep critical amounts, dates and controls visible at every size.

### Text wireframe · Phase 1 home

```text
Desktop                                      Mobile reading order
TripCraft                 Sample itinerary    TripCraft / Sample itinerary
Plan the day. See what it costs. | Trip photo  Headline + View sample itinerary
[View sample itinerary]          |             Destination photograph
Sample itinerary · Jaipur · 12 Feb             Sample itinerary · Jaipur · 12 Feb
09:00  Old city walk    | Budget    ₹15,000    09:00  Old city walk
11:00  Museum visit     | Spent      ₹4,500    11:00  Museum visit
                       | Remaining ₹10,500    Budget / Spent / Remaining
```

The sample uses clearly illustrative dates and amounts. Put text on a solid surface beside the image. Use an in-page destination for the primary link and a real heading at its target. Route to account creation and owned trips as those workflows become available.

## Feedback and interaction

| State | Behavior and evidence |
| --- | --- |
| Loading | Keep existing content during a filter refresh. Mark the region busy and announce completion once. For a slow initial fetch reserve its dimensions and show a short status. |
| Empty | State what belongs in the area and offer its available next action, e.g. “No stays yet” with “Add a stay.” A filter returning zero trips offers “Clear filters.” |
| Success | Return to the edited record, show the saved values and announce a short confirmation. A durable ledger row confirms a payment after the toast disappears. |
| Field or domain error | Retain non-sensitive entries. Move focus to a linked error summary and associate specific correction text with fields. A timing clash names the conflicting interval in the trip zone. |
| System or provider error | Keep the trip readable. Give a retry path for a recoverable read. For uncertain payment results, reconcile the existing submission before retrying. |
| Destructive action | Spell out the affected trip or item and the consequence. Offer Cancel first in the confirmation. Restore focus when a dialog closes. |

## Accessibility and performance

Target WCAG 2.2 AA. Use native controls, landmarks, a skip link and ordered headings. Give every control an accessible name. Provide persistent labels and units, explicit dates and zones, text for status, and list or table alternatives to charts and maps. Preserve keyboard focus after partial updates. Keep successful flows usable through standard links and forms with JavaScript off. Provide the four-width browser evidence and interaction checks in the [test plan](TESTING.md). [WCAG 2.2](https://www.w3.org/TR/WCAG22/)

Use an original or appropriately licensed asset. At adoption record creator, source, applicable license, attribution and any redistribution limits for photographs, fonts, icons and map tiles. Choose a destination-specific crop with a stable focal point, and give informative photos concise alt text. Decorative crops adjacent to the same destination heading can use empty alt text. Provide a place-name fallback when imagery fails. Omit user photos or sensitive metadata from examples.

Serve responsive AVIF/WebP with an appropriate fallback, intrinsic dimensions and `sizes`. Load the hero promptly and lazy-load below-fold media. Start with a 200 KB transferred mobile hero budget and measure changes on a cold mobile load. Reserve space for images, fonts and async regions. Load charts and maps only on their screens. Target field p75 LCP ≤ 2.5 s, INP ≤ 200 ms and CLS ≤ 0.10 separately for mobile and desktop once traffic exists. Until then record lab conditions, transferred bytes, LCP and CLS, and exercise interactions manually. [Core Web Vitals](https://web.dev/articles/vitals)

## Working with maps, forecasts and preferences

Map Explorer pairs the visual view with a location list and visible coordinates. Selecting an activity location focuses the map. Marker popups use plain text and support the companion list. Separate provider road distances from local straight-line estimates. Identify forecast availability and freshness next to the conditions. Recommendation cards show plain-language evidence and an explicit itinerary date and action. Preserve labels, keyboard focus and light, dark and system themes.

## Intelligent travel workspace

Readiness and evidence coverage use separate labels. Unknowns appear with explanatory text and accessible links. Budget comparisons pair exact amounts with their forecast assumptions. RouteIQ shows original and proposed activity order with dashed straight-line previews when coordinates exist. Plan B identifies the evidence source and presents a clear confirmation or dismissal. Every workflow follows the existing trip theme and navigation.

## Shared travel workspace

Show the current role and hide actions outside its capabilities. Keep invitation states distinct from membership. The group ledger distinguishes contribution, share, outstanding repayment and recorded reimbursement. Pair the notification badge with a text label, support keyboard access to status and read controls, and keep financial overflow inside the table container.

## Analytics, offline, and assistant journeys

Use trip links to move between insights and source records. Show each currency separately, date the offline information, and distinguish expense drafts from ledger entries. Display the assistant's current mode and link each answer to its source workspace. Keep the offline controls keyboard accessible and show conflicts beside the affected draft.

## Release review

Use the established mobile, tablet and desktop widths in light and dark. Review form labels, keyboard-reachable actions, selected themes, horizontal overflow and permissions. Portfolio samples use fixture data. [Acceptance evidence](PRODUCTION_READINESS.md)
