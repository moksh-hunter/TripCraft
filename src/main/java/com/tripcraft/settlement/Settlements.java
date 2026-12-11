package com.tripcraft.settlement;

import com.tripcraft.notifications.TravelEvent;
import com.tripcraft.trip.TripInputs;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile({"mysql", "mysql-test"})
public class Settlements {
    private final TripScope scope;
    private final JdbcTemplate sql;
    private final ApplicationEventPublisher events;

    Settlements(TripScope scope, JdbcTemplate sql, ApplicationEventPublisher events) {
        this.scope = scope;
        this.sql = sql;
        this.events = events;
    }

    public record Balance(long user, String name, BigDecimal paid, BigDecimal share, BigDecimal sent, BigDecimal received) {
        public BigDecimal net() { return paid.subtract(share).add(sent).subtract(received); }
    }

    public record Payment(long id, long payer, String payerName, long recipient, String recipientName,
                          long recorder, BigDecimal amount, LocalDateTime time, boolean reversed) { }
    public record Dashboard(BigDecimal groupTotal, List<Balance> balances, List<GroupMoney.Repayment> suggestions,
                            List<Payment> history) { }

    @Transactional(readOnly = true)
    public Dashboard dashboard(long actor, long trip, int page) {
        scope.role(actor, trip);
        var balances = balances(trip);
        var net = new LinkedHashMap<Long, BigDecimal>();
        balances.forEach(row -> net.put(row.user(), row.net()));
        var history = sql.query("""
                SELECT s.id,s.payer_id,p.display_name,s.recipient_id,r.display_name,s.recorded_by,s.amount,
                       s.recorded_at,s.reversed_at IS NOT NULL
                FROM settlement s JOIN app_user p ON s.payer_id=p.id JOIN app_user r ON s.recipient_id=r.id
                WHERE s.trip_id=? ORDER BY s.id DESC LIMIT 20 OFFSET ?
                """, Settlements::payment, trip, Math.clamp(page, 0, 1000) * 20);
        return new Dashboard(balances.stream().map(Balance::paid).reduce(BigDecimal.ZERO, BigDecimal::add),
                balances, GroupMoney.suggestions(net), history);
    }

    @Transactional
    public void record(long actor, long id, long payer, long recipient, BigDecimal amount, UUID submission) {
        var trip = scope.write(actor, id);
        if (payer != actor && trip.ownerId() != actor) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        BigDecimal value = TripInputs.amount(amount);
        if (submission == null || value.signum() == 0 || payer == recipient) {
            throw new IllegalArgumentException("Choose different members and an amount above zero.");
        }
        var retry = sql.query("""
                SELECT payer_id,recipient_id,amount,recorded_by FROM settlement WHERE trip_id=? AND submission_id=?
                """, (r, n) -> new Attempt(r.getLong(1), r.getLong(2), r.getBigDecimal(3), r.getLong(4)), id, submission.toString());
        if (!retry.isEmpty()) {
            var existing = retry.getFirst();
            if (existing.payer() != payer || existing.recipient() != recipient || existing.actor() != actor
                    || existing.amount().compareTo(value) != 0) {
                throw new OptimisticLockingFailureException("This reimbursement submission was already used.");
            }
            return;
        }
        var net = new java.util.HashMap<Long, BigDecimal>();
        balances(id).forEach(row -> net.put(row.user(), row.net()));
        var owed = net.getOrDefault(payer, BigDecimal.ZERO).negate();
        var due = net.getOrDefault(recipient, BigDecimal.ZERO);
        if (owed.signum() <= 0 || due.signum() <= 0 || value.compareTo(owed.min(due)) > 0) {
            throw new IllegalArgumentException("The proposed reimbursement exceeds the current obligation.");
        }
        var key = new GeneratedKeyHolder();
        sql.update(conn -> {
            var statement = conn.prepareStatement("""
                    INSERT INTO settlement(trip_id,payer_id,recipient_id,recorded_by,amount,submission_id,recorded_at)
                    VALUES(?,?,?,?,?,?,UTC_TIMESTAMP(6))
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, id);
            statement.setLong(2, payer);
            statement.setLong(3, recipient);
            statement.setLong(4, actor);
            statement.setBigDecimal(5, value);
            statement.setString(6, submission.toString());
            return statement;
        }, key);
        events.publishEvent(new TravelEvent(TravelEvent.Kind.SETTLEMENT_RECORDED, "settlement:" + key.getKey(), id, actor, null));
    }

    @Transactional
    public void reverse(long actor, long id, long payment) {
        var trip = scope.write(actor, id);
        var owners = sql.query("SELECT recorded_by FROM settlement WHERE trip_id=? AND id=?",
                (r, n) -> r.getLong(1), id, payment);
        long recorder = owners.stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (recorder != actor && trip.ownerId() != actor) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        int changed = sql.update("""
                UPDATE settlement SET reversed_at=UTC_TIMESTAMP(6),reversed_by=?
                WHERE id=? AND trip_id=? AND reversed_at IS NULL
                """, actor, payment, id);
        if (changed == 0) throw new OptimisticLockingFailureException("This reimbursement was already reversed.");
        events.publishEvent(new TravelEvent(TravelEvent.Kind.SETTLEMENT_REVERSED, "reverse:" + payment, id, actor, null));
    }

    private List<Balance> balances(long id) {
        return sql.query("""
                WITH entries AS (
                    SELECT payer_id AS person,amount AS paid,0 AS allocation_total,0 AS sent,0 AS received
                        FROM expense WHERE trip_id=? AND payer_id IS NOT NULL AND voided_at IS NULL
                    UNION ALL
                    SELECT s.user_id,0,s.amount,0,0 FROM expense_share s JOIN expense e ON e.id=s.expense_id
                        WHERE s.trip_id=? AND e.voided_at IS NULL
                    UNION ALL
                    SELECT payer_id,0,0,amount,0 FROM settlement WHERE trip_id=? AND reversed_at IS NULL
                    UNION ALL
                    SELECT recipient_id,0,0,0,amount FROM settlement WHERE trip_id=? AND reversed_at IS NULL
                    UNION ALL
                    SELECT user_id,0,0,0,0 FROM trip_member WHERE trip_id=? AND active
                    UNION ALL
                    SELECT owner_id,0,0,0,0 FROM trip WHERE id=?
                )
                SELECT u.id,u.display_name,SUM(e.paid),SUM(e.allocation_total),SUM(e.sent),SUM(e.received)
                FROM entries e JOIN app_user u ON u.id=e.person GROUP BY u.id,u.display_name ORDER BY u.id
                """, (r, n) -> new Balance(r.getLong(1), r.getString(2), r.getBigDecimal(3), r.getBigDecimal(4),
                r.getBigDecimal(5), r.getBigDecimal(6)), id, id, id, id, id, id);
    }

    private static Payment payment(java.sql.ResultSet r, int n) throws java.sql.SQLException {
        return new Payment(r.getLong(1), r.getLong(2), r.getString(3), r.getLong(4), r.getString(5), r.getLong(6),
                r.getBigDecimal(7), r.getObject(8, LocalDateTime.class), r.getBoolean(9));
    }

    private record Attempt(long payer, long recipient, BigDecimal amount, long actor) { }
}
