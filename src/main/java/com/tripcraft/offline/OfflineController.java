package com.tripcraft.offline;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.budget.OfflineExpenses;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile({"mysql", "mysql-test"})
class OfflineController {
    record Session(String account, String header, String token) { }
    record SyncResult(String status, String detail) { }
    private final OfflineSnapshots snapshots;
    private final OfflineExpenses expenses;

    OfflineController(OfflineSnapshots snapshots, OfflineExpenses expenses) {
        this.snapshots = snapshots;
        this.expenses = expenses;
    }

    @GetMapping("/trips/offline/session")
    Session session(@AuthenticationPrincipal AccountPrincipal account, CsrfToken csrf, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return new Session(Long.toString(account.accountId()), csrf.getHeaderName(), csrf.getToken());
    }

    @GetMapping("/trips/{trip}/offline-snapshot")
    OfflineSnapshots.Snapshot snapshot(@AuthenticationPrincipal AccountPrincipal account, @PathVariable long trip,
                                       HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return snapshots.read(account.accountId(), trip);
    }

    @PostMapping("/trips/{trip}/offline-expenses")
    ResponseEntity<SyncResult> sync(@AuthenticationPrincipal AccountPrincipal account, @PathVariable long trip,
                                    OfflineExpenses.Draft draft, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        try {
            return ResponseEntity.ok(new SyncResult(expenses.apply(account.accountId(), trip, draft).name(), ""));
        } catch (IllegalArgumentException invalid) {
            return ResponseEntity.badRequest().body(new SyncResult("INVALID", "Review the amount, title, and date."));
        } catch (OptimisticLockingFailureException duplicate) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new SyncResult("CONFLICT", "This operation ID is already in use."));
        } catch (ResponseStatusException rejected) {
            String detail = switch (rejected.getStatusCode().value()) {
                case 403, 404 -> "This account can no longer record an expense for this trip.";
                case 409 -> rejected.getReason() == null ? "The trip is archived." : rejected.getReason();
                default -> "The trip expense could not be synchronized.";
            };
            return ResponseEntity.status(rejected.getStatusCode()).body(new SyncResult("REJECTED", detail));
        }
    }
}
