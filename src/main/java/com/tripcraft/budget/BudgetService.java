package com.tripcraft.budget;

import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
class BudgetService {
    private final TripScope scope;
    private final ExpenseRepository expenses;
    private final BudgetLinks links;
    private final JdbcTemplate sql;

    BudgetService(TripScope scope, ExpenseRepository expenses, BudgetLinks links, JdbcTemplate sql) {
        this.scope = scope;
        this.expenses = expenses;
        this.links = links;
        this.sql = sql;
    }

    @Transactional(readOnly = true)
    Dashboard dashboard(long actor, long tripId, Expense.Kind kind, Expense.Category category, String query, int page) {
        var trip = scope.read(actor, tripId);
        // Aggregate each independent estimate source without multiplying rows through joins.
        BigDecimal estimate = sql.queryForObject("""
                SELECT COALESCE((SELECT SUM(estimated_cost) FROM activity
                                  WHERE trip_id=? AND state <> 'SKIPPED'),0)
                     + COALESCE((SELECT SUM(DATEDIFF(check_out,check_in)*nightly_rate) FROM accommodation
                                  WHERE trip_id=? AND state <> 'CANCELLED'),0)
                     + COALESCE((SELECT SUM(estimated_cost) FROM transportation
                                  WHERE trip_id=? AND state <> 'CANCELLED'),0)
                     + COALESCE((SELECT SUM(amount) FROM expense
                                  WHERE trip_id=? AND kind='PLANNED_EXTRA' AND voided_at IS NULL),0)
                """, BigDecimal.class, tripId, tripId, tripId, tripId);
        var categories = sql.query("""
                SELECT category, SUM(amount) AS spent FROM expense
                WHERE trip_id=? AND kind='ACTUAL' AND voided_at IS NULL
                GROUP BY category ORDER BY spent DESC, category
                """, (row, index) -> new Spending(Expense.Category.valueOf(row.getString(1)), row.getBigDecimal(2)), tripId);
        BigDecimal actual = categories.stream().map(Spending::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        var entries = expenses.ledger(tripId, actor, kind, category, query,
                PageRequest.of(Math.max(0, Math.min(page, 10000)), 12))
                .map(entry -> new Row(entry.getId(), entry.form(), entry.sourceLabel()));
        return new Dashboard(new BudgetTotals(trip.getBudget(), estimate, actual), categories, entries);
    }

    @Transactional(readOnly = true)
    ExpenseForm form(long actor, long trip, long id) {
        var entry = expenses.requireOwned(actor, trip, id);
        entry.requireVisible();
        return entry.form();
    }

    @Transactional
    void save(long actor, long tripId, Long id, ExpenseForm form) {
        var trip = scope.write(actor, tripId);
        if (id == null) {
            if (form.submission() == null) {
                throw new IllegalArgumentException("Reload the expense form and try again.");
            }
            var link = links.resolve(tripId, actor, form.source());
            var proposed = new Expense(trip, form, link);
            var retry = expenses.findByTripIdAndTripOwnerIdAndSubmissionId(tripId, actor, form.submission().toString());
            if (retry.isEmpty()) {
                expenses.save(proposed);
            } else if (!retry.get().sameSubmission(proposed)) {
                throw new OptimisticLockingFailureException("Expense submission was already used");
            }
        } else {
            var entry = expenses.requireOwned(actor, tripId, id);
            entry.requireVisible();
            entry.requireVersion(form.version());
            entry.apply(form, links.resolve(tripId, actor, form.source()));
        }
    }

    @Transactional
    void remove(long actor, long trip, long id, long version) {
        scope.write(actor, trip);
        var entry = expenses.requireOwned(actor, trip, id);
        entry.requireVisible();
        entry.requireVersion(version);
        entry.remove();
    }

    record Dashboard(BudgetTotals totals, List<Spending> categories, Page<Row> entries) { }
    record Spending(Expense.Category category, BigDecimal amount) { }
    record Row(long id, ExpenseForm form, String sourceLabel) { }
}
