# Learning notes

## Phase 0 · From a form to a business rule

Phase 0 delivered a design and repository conventions. The following walkthrough describes future code. There are no implemented Java classes, endpoints or annotations in this milestone.

**Example.** A traveler adds a museum visit from 10:00 to 11:00. A second activity starting exactly at 11:00 fits. One starting at 10:45 conflicts. The form can check whether its end follows its start. Only a service with access to the current schedule can decide whether the visit fits.

| Future participant | Spring or Java concept | Responsibility in this example |
| --- | --- | --- |
| Security filter chain | Session, authentication and CSRF | Authenticate the traveler and check the form token before dispatch. |
| MVC controller | DispatcherServlet, @Controller, @PostMapping, @Valid and BindingResult | Convert submitted fields into a form object and report invalid input. Pass the authenticated actor to the service. |
| Itinerary service | Constructor injection, @Service and @Transactional | Spring supplies the repository through the constructor. A proxy starts a transaction on a call into the service and commits or rolls back the unit of work. |
| Repository and domain | Spring Data, JPA persistence context, Java Time | Lock the owned trip, compare scheduled intervals, then persist the activity. The domain rule uses instants for comparisons and the trip zone for the day label. |
| Response | DTO, view resolver, Thymeleaf and Post/Redirect/Get | Redirect after a successful write. A separate GET reads a projection and renders a fresh timeline. |

A transaction makes a change atomic. Overlap protection also requires the competing writers to coordinate on the same trip. A unique expense submission ID handles a different failure, where the same user retries a successful payment. The [database design](DATABASE_DESIGN.md) gives both rules and the [test strategy](TESTING.md) describes how to observe them.

**Money exercise.** A two-night stay at 50 is a 100 estimate. A 90 payment is evidence of spending. Store each in its own authoritative place. BigDecimal and a currency-specific scale preserve decimal values. Reading both back into a single combined total would answer neither the estimate nor spending question.

### Practice and interview questions

1. Trace a form submission on the [request diagram](ARCHITECTURE.md). Where does an invalid CSRF token stop the request, and where does an overlap stop it?
2. Why does constructor injection help test the service? Identify which rule can be tested without Spring and which concurrency test needs MySQL.
3. How can an authenticated user still be unauthorized? Try the same trip ID with two synthetic accounts once the feature exists.
4. If two stays and three fares are joined directly, how many result rows can appear? Explain why estimates are aggregated independently.
5. Review the ER diagram and identify which constraints a single database row can enforce. Trace which service coordinates a trip date edit.

### Notes for subsequent phases

For each completed feature add its user-visible behavior and purpose, concrete classes and methods, annotations and lifecycle, transaction and SQL behavior, patterns and trade-offs, access controls, automated evidence, manual reproduction and interview questions. Record real commands and outcomes in [progress](PROGRESS.md).
