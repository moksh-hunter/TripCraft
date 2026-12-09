# Budget engine walkthrough

The parent trip owns the one authoritative INR or USD currency. Costs and ledger amounts are DECIMAL(19,4) with at most two fractional digits enforced on input and in MySQL. Java uses BigDecimal throughout. V3 retains the parent trip identity on every financial row and uses composite foreign keys for linked payments, so a payment cannot refer to a record in another trip. [Budget service](../src/main/java/com/tripcraft/budget/BudgetService.java) · [V3 migration](../src/main/resources/db/migration/V3__add_core_trip_records.sql)

| Metric | Formula |
| --- | --- |
| Estimated | Non-skipped activity estimates + non-cancelled stay nights × rates + non-cancelled journey estimates + visible extra estimate entries |
| Actual | Sum of visible actual payments, including linked payments exactly once |
| Actual balance | Trip budget − actual |
| Planned headroom | Trip budget − estimated |
| Utilization | Estimated or actual × 100 ÷ budget, rounded half-up to one decimal for display |

A zero budget shows an undefined utilization dash and still reports signed balances and spending. The visual meters end at 100 percent and the numeric labels show overruns. Category totals include only actual payments. Ledger filters narrow the rows independently of the totals. [Budget totals](../src/main/java/com/tripcraft/budget/BudgetTotals.java) · [Dashboard template](../src/main/resources/templates/budget/index.html)

A linked payment keeps one optional activity, stay, or journey reference and a captured source name. Changing travel estimates affects the plan. Removing a linked source clears its reference, keeps the payment and increments the ledger row version. Removing a ledger entry retains a void timestamp and submission identifier while excluding it from the visible ledger and totals. Reposting an identical current submission cannot count it twice. Reusing the identifier with a changed payload conflicts. [Expense entity](../src/main/java/com/tripcraft/budget/Expense.java) · [Link handling](../src/main/java/com/tripcraft/budget/BudgetLinks.java)

A trip with any travel or ledger rows keeps its currency. The user may set a new destination that uses the same currency. Metadata-only trip duplication creates an empty planner and ledger for the copy. The browser sends entry details, and the owner, currency, calculations and mutation rules all come from the server.
