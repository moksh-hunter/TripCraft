package com.tripcraft.budget;

import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import java.util.Comparator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
class BudgetService {
    private final TripScope scope;
    private final ExpenseRepository expenses;
    private final BudgetLinks links;
    private final BudgetLedger ledger;

    BudgetService(TripScope scope, ExpenseRepository expenses, BudgetLinks links, BudgetLedger ledger) {
        this.scope = scope;
        this.expenses = expenses;
        this.links = links;
        this.ledger = ledger;
    }

    @Transactional(readOnly = true)
    Dashboard dashboard(long actor, long tripId, Expense.Kind kind, Expense.Category category, String query, int page) {
        var trip = scope.read(actor, tripId);
        var summary = ledger.summarize(tripId, trip.getBudget());
        var categories = summary.categories().entrySet().stream().filter(row -> row.getValue().actual().signum() > 0)
                .map(row -> new Spending(Expense.Category.valueOf(row.getKey().name()), row.getValue().actual()))
                .sorted(Comparator.comparing(Spending::amount).reversed().thenComparing(row -> row.category().name()))
                .toList();
        var entries = expenses.ledger(tripId, kind, category, query,
                PageRequest.of(Math.max(0, Math.min(page, 10000)), 12))
                .map(entry -> new Row(entry.getId(), trip.ownerId() == actor ? entry.form() : entry.form().withoutNotes(),
                        entry.sourceLabel(), entry.shared()));
        return new Dashboard(summary.totals(), categories, entries);
    }

    @Transactional(readOnly = true)
    ExpenseForm form(long actor, long trip, long id) {
        scope.requireOwner(actor, trip);
        var entry = expenses.requireTrip(trip, id);
        entry.requireVisible();
        entry.requireIndividual();
        return entry.form();
    }

    @Transactional
    void save(long actor, long tripId, Long id, ExpenseForm form) {
        var trip = scope.manage(actor, tripId);
        if (id == null) {
            if (form.submission() == null) {
                throw new IllegalArgumentException("Reload the expense form and try again.");
            }
            var link = links.resolve(tripId, actor, form.source());
            var proposed = new Expense(trip, form, link);
            var retry = expenses.findByTripIdAndSubmissionId(tripId, form.submission().toString());
            if (retry.isEmpty()) {
                expenses.save(proposed);
            } else if (!retry.get().sameSubmission(proposed)) {
                throw new OptimisticLockingFailureException("Expense submission was already used");
            }
        } else {
            var entry = expenses.requireTrip(tripId, id);
            entry.requireVisible();
            entry.requireIndividual();
            entry.requireVersion(form.version());
            entry.apply(form, links.resolve(tripId, actor, form.source()));
        }
    }

    @Transactional
    void remove(long actor, long trip, long id, long version) {
        scope.manage(actor, trip);
        var entry = expenses.requireTrip(trip, id);
        entry.requireVisible();
        entry.requireIndividual();
        entry.requireVersion(version);
        entry.remove();
    }

    record Dashboard(BudgetTotals totals, List<Spending> categories, Page<Row> entries) { }
    record Spending(Expense.Category category, BigDecimal amount) { }
    record Row(long id, ExpenseForm form, String sourceLabel, boolean shared) { }
}
