package com.tripcraft.budget;

import com.tripcraft.trip.TripCurrency;
import com.tripcraft.trip.TripInputs;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile({"mysql", "mysql-test"})
public class OfflineExpenses {
    public record Draft(UUID operation, String title, BudgetLedger.Category category, LocalDate date,
                        BigDecimal amount, TripCurrency currency, long version) { }
    public enum Outcome { APPLIED, ALREADY_APPLIED }
    private record Receipt(long actor, byte[] digest) { }
    private final TripScope scope;
    private final BudgetService budget;
    private final JdbcTemplate sql;

    OfflineExpenses(TripScope scope, BudgetService budget, JdbcTemplate sql) {
        this.scope = scope;
        this.budget = budget;
        this.sql = sql;
    }

    @Transactional
    public Outcome apply(long actor, long id, Draft draft) {
        var trip = scope.manage(actor, id);
        if (draft.currency() != trip.getCurrencyCode()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Trip currency changed.");
        }
        if (draft.operation() == null || draft.category() == null || draft.version() < 0) {
            throw new IllegalArgumentException("Expense is missing required information.");
        }
        String title = TripInputs.text(draft.title(), 120, true);
        var date = TripInputs.date(draft.date());
        var amount = TripInputs.amount(draft.amount());
        if (amount.signum() <= 0) throw new IllegalArgumentException("Enter a positive amount.");
        byte[] digest = digest(draft, title, date, amount);
        List<Receipt> receipts = sql.query("""
                SELECT actor_id,payload_digest FROM offline_expense_operation
                WHERE trip_id=? AND operation_id=? FOR UPDATE
                """, (r, i) -> new Receipt(r.getLong(1), r.getBytes(2)), id, draft.operation().toString());
        if (!receipts.isEmpty()) {
            var receipt = receipts.getFirst();
            if (receipt.actor() == actor && MessageDigest.isEqual(receipt.digest(), digest)) return Outcome.ALREADY_APPLIED;
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This operation ID is already in use.");
        }
        if (draft.version() != trip.getVersion()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The trip changed. Review the expense against a refreshed trip before re-entering it.");
        }
        budget.save(actor, id, null, new ExpenseForm(title, Expense.Kind.ACTUAL, Expense.Category.valueOf(draft.category().name()),
                date, amount, "", "", draft.operation(), null));
        sql.update("INSERT INTO offline_expense_operation(trip_id,operation_id,actor_id,payload_digest) VALUES (?,?,?,?)",
                id, draft.operation().toString(), actor, digest);
        return Outcome.APPLIED;
    }

    private static byte[] digest(Draft draft, String title, LocalDate date, BigDecimal amount) {
        try {
            var data = draft.category() + "\n" + date + "\n" + amount.stripTrailingZeros().toPlainString() + "\n"
                    + draft.currency() + "\n" + draft.version() + "\n" + title;
            return MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
