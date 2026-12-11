# Group collaboration walkthrough

Authentication identifies the account behind the session. Authorization runs separately on every trip request. [TripScope](../src/main/java/com/tripcraft/trip/TripScope.java) resolves the owner or an active member, enforces the requested capability, and locks the parent trip before mutable checks.

| Capability | Owner | Editor | Viewer |
| --- | --- | --- | --- |
| Read the shared overview, itinerary, stays, journeys, budget, maps, weather, readiness and group ledger | Yes | Yes | Yes |
| Create and edit activities, logistics and coordinates | Yes | Yes | Read only |
| Delete planning records, edit trip metadata, duplicate, archive or restore | Yes | — | — |
| See private trip and planning notes or booking references | Yes | — | — |
| Preview RouteIQ, SmartBudget or Plan B | Yes | Yes | Read only |
| Apply RouteIQ, Plan B and permitted saved recommendations | Yes | Yes | — |
| Apply SmartBudget or change individual expenses | Yes | — | — |
| Record shared expenses or reimbursements | Yes, including for group members | Yes, as the payer | — |
| Invite, revoke, change roles or remove members | Yes | — | — |
| Leave an active shared trip | Sole owner is retained | Yes | Yes |

Financial reversal is available to the owner and, for reimbursements, the original recorder with current write access. A shared expense can be voided by its payer with current write access or by the owner. Archived trips allow authorized reads and block workspace writes. Owners retain archive and restore controls. Travel DNA stays account-owned, and shared recommendations draw from the requesting account's own saved trips. Editor edits preserve private notes and booking references without returning those fields.

[CollaborationService](../src/main/java/com/tripcraft/collaboration/CollaborationService.java) creates an account-targeted, seven-day invitation and generates 32 random bytes for a manually shareable URL fragment. The database keeps a SHA-256 digest. A signed-in account must match the normalized intended address. The app sends an in-app notice if the address belongs to a registered account and gives the owner the same response either way. The fragment stays off server request URLs. Sign in with the intended account before following a shared link, or use the inbox. Accept, decline and revoke operations serialize on the trip. Accepted, declined, expired and revoked invitations cannot be used again.

The existing trip owner is authoritative. Membership rows carry editor or viewer roles, optimistic versions and active status. Removal and leaving revoke access while retaining history for financial records. Membership changes increment the trip version, making affected approval snapshots stale. The maximum is 50 active members and 250 accounts over a trip's lifetime, including the owner. Ownership transfer has a separate future design.
