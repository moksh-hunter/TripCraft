# Expense settlement walkthrough

[GroupExpenses](../src/main/java/com/tripcraft/budget/GroupExpenses.java) writes a shared actual expense and its participant shares in the same transaction. The actual expense already belongs to the authoritative trip ledger. The payer, split method and participant rows extend it. Existing individual expenses keep their historical amounts and have no payer or allocation metadata. Trip currency continues to come from the existing INR/USD rule. Ordinary budget and SmartBudget totals still count the actual expense once.

## Allocating cents and paise

[GroupMoney](../src/main/java/com/tripcraft/settlement/GroupMoney.java) accepts equal, exact, percentage and selected-participant splits. Selected splits divide an expense among a chosen subset. An equal split distributes leftover minor units in ascending account ID order. For ₹100 among three people, that yields ₹33.34, ₹33.33 and ₹33.33. Explicit shares must add to the amount exactly. Percentage inputs must total 100. The service floors each quota in minor units, then assigns leftovers to the largest fractional remainders with account ID as the tie-breaker. It uses BigDecimal for amounts and BigInteger for minor units, so totals are exact, including for USD.

## Net balances and repayment

Net balance = paid − allocated share + reimbursements sent − reimbursements received. Positive balances receive, negative balances owe, and all balances sum to zero. [Settlements](../src/main/java/com/tripcraft/settlement/Settlements.java) sorts debtors and creditors by absolute amount, then account ID. The greedy pass transfers the smaller of a remaining debt and a credit. It advances at least one of the two lists at each step. Sorting is O(n log n), the matching pass is O(n), and the algorithm makes no global minimum-transfer claim.

Reimbursements are self-reported payments made outside TripCraft. An editor can record a payment where they are the payer. The owner can record on behalf of group members. The service locks the trip, recomputes the balance and validates amount and submission ID. An identical retry is idempotent. A correction reverses the original record and retains its history. Void a shared expense after active reimbursements have been reversed, then record a corrected expense. Historical shares and obligations survive membership removal. Reimbursements never feed into recorded travel spending.
