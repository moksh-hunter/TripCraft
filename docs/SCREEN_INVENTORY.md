# Screen inventory

The public showcase is available in every profile. The private workspace appears only with a MySQL profile. Phases 3–7 deliver account management, saved trips, the day-wise itinerary, accommodation and transportation screens, budget dashboard, searchable expense ledger, and confirmation views. Provider and advanced planning screens remain planned.

Core screens deliver the private planner through Phase 7. The first release of each screen shows only actions supported by that milestone. The visual acceptance gates in [testing](TESTING.md) apply to every row.

## Core MVP and shared system screens

| Screen · first milestone | Purpose and layout | Components and interactions | Responsive behavior | Screen acceptance example |
| --- | --- | --- | --- | --- |
| 01 · Public landing · P1 | Introduce the planner through a destination-led hero and a worked trip example. | Wordmark, theme selector, destination photo, “View sample itinerary” link, day timeline and budget summary. | At 390 px read headline → action → photo → sample. At 1024 px place photo next to headline and sample totals beside the agenda. | Follow the link by keyboard with JS off. Land on the named sample. All visible actions resolve, and the budget reads ₹15,000 budgeted, ₹4,500 spent and ₹10,500 remaining. |
| 02 · Registration · P3 | Create an account with a single-column form and supporting destination imagery. | Name, email, password confirmation, visible requirements, submit and login link. | Keep a comfortable form width on desktop and full-width fields on mobile. | Invalid submission shows an error summary, retains non-sensitive values and clears the password. Valid registration leads to sign-in. |
| 03 · Login · P3 | Return to a private trip from a compact, labeled sign-in panel. | Email and password with autocomplete, sign-in action, registration link and generic credential feedback. | Keep the submit action visible with browser zoom and the phone keyboard open or by scrolling. | Submit with Enter, recover from a generic error and access the signed-in dashboard when it ships. |
| 04 · User dashboard · P4 | Resume a trip or start planning. Lead with a current or upcoming trip, followed by recent trips. | Trip cards, destination/date summary, “Open trip,” “Create trip” and link to all trips. | Present one lead card and a vertical list on mobile. Pair summaries on larger screens. | New account sees a clear create-trip action. Returning owners can reach their own current trip in one action. |
| 05 · My trips · P4 | Find a trip in a searchable, paginated collection. | Search, status, sort, apply/clear, result count and real pagination links. | Filters stack or expand at small widths. Cards form multiple columns when labels fit. | Filter and reload with JS off. The URL preserves the result set, a no-results state offers reset, and each card opens the correct trip. |
| 06 · Create trip · P4 | Set the trip's destination, travel window and spending limit. | Name, destination, zone, dates, currency, budget and status, plus Save and Cancel. | One column on mobile, pair date and money fields where space permits. | A same-day trip saves. Reversed dates show an associated error. Save opens the overview with matching currency and dates. |
| 07 · Edit trip · P4 | Update an existing trip with its current values visible. | Same field groups, version-aware save, cancel, separate destructive confirmation. | Stack actions on small screens and retain form order. | Reject stale edits and a later date change that strands activities. Cancel returns to the original trip. Deletion names the trip being removed. |
| 08 · Trip overview · P4 | Establish the trip context and show the next planning action. | Trip header, section links, dates, budget and edit action. Add current-day agenda and financial summaries as available. | Main agenda plus a summary rail on desktop. On mobile follow context → next activity → budget. | Accessible current section matches the URL. Dates, zone and currency agree with saved fields. |
| 09 · Day-wise itinerary · P5 | Read a trip in chronological order by local day. | Labeled day selector, vertical timeline, daily estimate, add and edit links. | Use a single agenda column on phones and an adjacent day index on wide screens. | Switch days by keyboard or URL. Activities appear in local-time order. An empty day still offers “Add activity.” |
| 10 · Activity management · P5 | Create, reschedule or remove one activity. | Title, location, day, start/end, cost, field feedback and delete confirmation. | Stack times on narrow layouts, pair them on wide forms. | Adjacent intervals save. An overlap retains input and explains the clash. Save returns to the selected day. |
| 11 · Accommodation · P6 | Compare stays and their estimated cost. | Stay list, property editor, date pair, nightly rate, private reference and calculated total. | Stay summaries become labeled cards on small screens. | A two-night stay at 50 shows 100 estimated. Invalid checkout is explained and an empty list offers “Add stay.” |
| 12 · Transportation · P6 | Plan a journey and understand local departure and arrival. | Mode, endpoints, times, zones, fare, private reference and edit action. | Route endpoints stack in time order on phones. Show both zones at all widths. | An overnight journey displays the correct dates and zones. Invalid arrival receives a correction message. |
| 13 · Budget and expense dashboard · P7 | Compare the plan with actual spending, then inspect contributing entries. | Budget, estimated, actual, remaining and utilization metrics, category chart/table, payment form and ledger. | Put totals first and preserve category labels and amounts in narrow ledger rows. | The PRD example reconciles after refresh. Repeated submission adds one payment. Zero budget displays a dash for utilization. The table works with charts disabled. |
| 18 · User settings and profile · P3 | Review identity and update supported profile fields privately. | Profile form, associated errors, save confirmation and sign-out action. | Keep one reading column and put session actions after the form. | Saved profile values survive reload. Another user cannot update the profile. Logout ends the session. |
| 19 · Error pages · P1 onward | Help the traveler recover when a route or request fails. | Plain-language heading, short explanation and a working home or safe return link. Add retry when appropriate. | Render a readable single column at every size with visible focused action. | A missing route provides a working exit. Later private-resource errors avoid revealing ownership. Unexpected failures expose no credentials, traces or booking details. |

## Advanced screens after MVP

| Screen · first milestone | Purpose and layout | Components and interactions | Responsive behavior | Screen acceptance example |
| --- | --- | --- | --- | --- |
| 14 · Destination explorer · P8 | Choose among similar place names. Show search above results with locality and country. | Search form, disambiguated result list, select action, empty state and manual-entry path. | Stack search and results on phones. Place details beside a selected result on wider screens. | The traveler can distinguish two same-name destinations and continue planning during a provider outage. |
| 15 · Interactive map · P8 | Relate itinerary locations to each other spatially. | Leaflet map, labeled pins, zoom controls, attribution, skip link and address list. | Use a bounded-height map above the list on mobile and a split view on desktop. | Keyboard users can reach a location through the list and exit the map. Attribution stays visible. Failed tiles leave location text usable. |
| 16 · Weather information · P8 | Decide what to plan for a destination day. | Forecast dates, units, condition text, provider and update time, unavailable message and retry. | Stack daily summaries at small widths and align cards across a wider view. | A date outside forecast coverage shows availability guidance. Icons have text equivalents, and the saved plan stays accessible during an outage. |
| 17 · Shared itinerary · P9 | Read an owner's limited itinerary from a valid share link. | Public trip title, dates and approved activities in a read-only timeline. | Single-column reading order on mobile with a constrained desktop width. | Expired and revoked grants show safe recovery. Valid pages omit profile data, financial details, booking references and private controls. |

| Additional planned surface | Primary interaction and key states | Phase |
| --- | --- | --- |
| Map Explorer and travel conditions | Sync list, marker and day. Show attribution, stale data, list fallback and no-location state. | 8–9 |
| Travel DNA | Set interests, dietary preferences, budget and pace. Preview and reset consent and preferences. | 10 |
| Trip readiness | Expand conflicts into evidence and next actions. Show an unresolved state if data is missing. | 11 |
| SmartBudget | Compare three scenarios with assumptions and reserves, preserving the live ledger. | 12 |
| RouteIQ and Plan B | Inspect current and proposed order, times and trade-offs. Apply only after confirmation. | 13–14 |
| Collaboration and settlements | Invite/manage roles, show stale versions. Preview exact allocations and repayment history. | 15–16 |
| Notifications and analytics | Filter reminders and alerts. Explore charts with accessible table and PDF alternatives. | 17–18 |
| Offline companion | Save itinerary, view sync queue, retry errors and resolve conflicts after reconnect. | 19 |
| Optional assistant | Inspect grounded sources, see unavailable and permission-denied states, keep core navigation available. | 20 |

The existing landing page and sample itinerary preserve their Phase 1 designs. Later surfaces follow the [roadmap](ROADMAP.md).

## Authenticated planning screens

| Screen | Entry | Main workflow |
| --- | --- | --- |
| Map Explorer | Trip tabs | Filter an itinerary day, edit location coordinates, request an optional road route or place search |
| Trip weather | Trip tabs | Check a forecast day, review current temperature, daily conditions and advisories |
| Travel DNA | Account | Save or clear optional ranking preferences and private notes |
| Activity recommendations | Trip tabs | Review the reasons for a suggestion and choose a date before adding it |

## Intelligent travel screens

| Screen | Main action |
| --- | --- |
| TripCraft Intelligence | Review readiness, coverage, budget forecast, route opportunity and checks |
| SmartBudget | Compare saved and hypothetical values, then optionally confirm the trip budget and reserve |
| RouteIQ | Fix or unlock an activity, review a day’s distance and time order, then confirm a valid proposal |
| Adaptive Plan B | Report or review a disruption, compare ranked alternatives, and accept or dismiss a preview |

## Group travel screens

| Screen | Main action |
| --- | --- |
| Shared trips | Open a trip granted to the authenticated account |
| Trip group | Review roles, manage invitations and membership, or leave |
| Trip invitations | Accept or decline an account-targeted invitation |
| Group settlements | Review exact shares, repayments and history |
| Notifications | Filter the recipient's inbox and update read status |
