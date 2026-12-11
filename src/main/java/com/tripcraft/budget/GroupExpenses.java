package com.tripcraft.budget;

import com.tripcraft.collaboration.CollaborationService;
import com.tripcraft.notifications.TravelEvent;
import com.tripcraft.settlement.GroupMoney;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile({"mysql", "mysql-test"})
class GroupExpenses {
    private final TripScope scope;
    private final CollaborationService membership;
    private final ExpenseRepository expenses;
    private final BudgetLinks links;
    private final JdbcTemplate sql;
    private final ApplicationEventPublisher events;

    GroupExpenses(TripScope scope, CollaborationService membership, ExpenseRepository expenses, BudgetLinks links,
                  JdbcTemplate sql, ApplicationEventPublisher events) {
        this.scope = scope;
        this.membership = membership;
        this.expenses = expenses;
        this.links = links;
        this.sql = sql;
        this.events = events;
    }

    record Draft(String title, LocalDate date, Expense.Category category, BigDecimal amount, Long payer,
                 GroupMoney.Method method, String source, UUID submission) { }
    record Participant(long id, String name, BigDecimal amount) { }
    record Summary(long id, String title, String payer, long payerId, String category, BigDecimal amount,
                   LocalDate date, String method, boolean voided, long version, String source,
                   List<Participant> participants) {
        Summary finished() { return new Summary(id, title, payer, payerId, category, amount, date, method, voided,
                version, source, List.copyOf(participants)); }
    }

    @Transactional(readOnly = true)
    public List<Summary> recent(long actor, long trip) {
        scope.role(actor, trip);
        var entries = new LinkedHashMap<Long, Summary>();
        sql.query("""
                SELECT e.id,e.title,p.display_name,e.payer_id,e.category,e.amount,e.incurred_on,e.split_method,
                       e.voided_at IS NOT NULL,e.version,e.source_label,s.user_id,u.display_name,s.amount
                FROM (SELECT * FROM expense WHERE trip_id=? AND payer_id IS NOT NULL ORDER BY id DESC LIMIT 30) e
                JOIN app_user p ON p.id=e.payer_id JOIN expense_share s ON s.expense_id=e.id
                JOIN app_user u ON u.id=s.user_id ORDER BY e.id DESC,s.user_id
                """, (r) -> {
                    long id = r.getLong(1);
                    var item = entries.get(id);
                    if (item == null) {
                        item = new Summary(id, r.getString(2), r.getString(3), r.getLong(4), r.getString(5), r.getBigDecimal(6),
                                r.getObject(7, LocalDate.class), r.getString(8), r.getBoolean(9), r.getLong(10),
                                r.getString(11), new ArrayList<>());
                        entries.put(id, item);
                    }
                    item.participants().add(new Participant(r.getLong(12), r.getString(13), r.getBigDecimal(14)));
                }, trip);
        return entries.values().stream().map(Summary::finished).toList();
    }

    @Transactional
    public void add(long actor, long tripId, Draft draft, List<GroupMoney.Portion> portions) {
        var trip = scope.write(actor, tripId);
        long payer = draft.payer() == null ? actor : draft.payer();
        if (payer != actor && trip.ownerId() != actor) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (draft.submission() == null) throw new IllegalArgumentException("Reload the expense form.");
        var members = new HashSet<>(membership.activeMembers(actor, tripId).stream().map(CollaborationService.Member::id).toList());
        if (!members.contains(payer) || portions.stream().anyMatch(row -> !members.contains(row.user()))) {
            throw new IllegalArgumentException("Choose a payer and participants from the active trip membership.");
        }
        var selected = portions.isEmpty() && draft.method() == GroupMoney.Method.EQUAL
                ? members.stream().map(id -> new GroupMoney.Portion(id, null)).toList() : portions;
        var shares = GroupMoney.split(draft.amount(), draft.method(), selected);
        var expense = new Expense(trip, new ExpenseForm(draft.title(), Expense.Kind.ACTUAL, draft.category(), draft.date(),
                draft.amount(), "", draft.source(), draft.submission(), null), links.resolve(tripId, actor, draft.source()));
        expense.allocateTo(payer, draft.method());
        var retry = expenses.findByTripIdAndSubmissionId(tripId, draft.submission().toString());
        if (retry.isPresent()) {
            var previous = retry.get();
            previous.requireVisible();
            var existing = sql.query("SELECT user_id,amount FROM expense_share WHERE expense_id=? ORDER BY user_id",
                    (row, i) -> new GroupMoney.Share(row.getLong(1), row.getBigDecimal(2).setScale(2)), previous.getId());
            if (!previous.sameSubmission(expense) || !existing.equals(shares)) {
                throw new OptimisticLockingFailureException("This expense submission was already used.");
            }
            return;
        }
        long id = expenses.save(expense).getId();
        sql.batchUpdate("INSERT INTO expense_share(expense_id,trip_id,user_id,amount) VALUES(?,?,?,?)",
                shares.stream().map(share -> new Object[]{id, tripId, share.user(), share.amount()}).toList());
        events.publishEvent(new TravelEvent(TravelEvent.Kind.SHARED_EXPENSE, "share:" + id, tripId, actor, null));
    }

    @Transactional
    public void voidExpense(long actor, long tripId, long id, long version) {
        var trip = scope.write(actor, tripId);
        var entry = expenses.requireTrip(tripId, id);
        entry.requireVisible();
        entry.requireVersion(version);
        if (!entry.shared()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (trip.ownerId() != actor && entry.payerId() != actor) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (Boolean.TRUE.equals(sql.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM settlement WHERE trip_id=? AND reversed_at IS NULL)
                """, Boolean.class, tripId))) {
            throw new IllegalArgumentException("Reverse the trip’s active reimbursements before voiding a shared expense.");
        }
        entry.remove();
        events.publishEvent(new TravelEvent(TravelEvent.Kind.SHARED_EXPENSE, "void-share:" + id, tripId, actor, null));
    }
}
