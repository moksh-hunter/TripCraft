package com.tripcraft.budget;

import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
public class BudgetLedger {
    public enum Category { ACCOMMODATION, TRANSPORTATION, FOOD, ACTIVITIES, SHOPPING, EMERGENCY, MISCELLANEOUS }

    private final TripScope scope;
    private final JdbcTemplate sql;

    BudgetLedger(TripScope scope, JdbcTemplate sql) {
        this.scope = scope;
        this.sql = sql;
    }

    @Transactional(readOnly = true)
    public Summary read(long actor, long tripId) {
        var summary = summarize(tripId, scope.read(actor, tripId).getBudget());
        var revision = sql.queryForObject("""
                SELECT CONCAT(COUNT(*), '/', COALESCE(MAX(id),0), '/', COALESCE(SUM(version),0))
                FROM expense WHERE trip_id=?
                """, String.class, tripId);
        return new Summary(summary.totals(), summary.categories(), revision);
    }

    Summary summarize(long tripId, BigDecimal budget) {
        var groups = new EnumMap<Category, Line>(Category.class);
        sql.query("""
                WITH planned AS (
                    SELECT 'A' AS source_kind, id, 'ACTIVITIES' AS category, estimated_cost AS amount
                    FROM activity WHERE trip_id=? AND state<>'SKIPPED'
                    UNION ALL
                    SELECT 'S', id, 'ACCOMMODATION', DATEDIFF(check_out,check_in)*nightly_rate
                    FROM accommodation WHERE trip_id=? AND state<>'CANCELLED'
                    UNION ALL
                    SELECT 'T', id, 'TRANSPORTATION', estimated_cost
                    FROM transportation WHERE trip_id=? AND state<>'CANCELLED'
                    UNION ALL
                    SELECT 'E', id, category, amount FROM expense
                    WHERE trip_id=? AND kind='PLANNED_EXTRA' AND voided_at IS NULL
                ), payment_rows AS (
                    SELECT category, amount,
                           CASE WHEN activity_id IS NOT NULL THEN 'A' WHEN accommodation_id IS NOT NULL THEN 'S'
                                WHEN transportation_id IS NOT NULL THEN 'T' ELSE NULL END AS source_kind,
                           COALESCE(activity_id, accommodation_id, transportation_id) AS source_id
                    FROM expense WHERE trip_id=? AND kind='ACTUAL' AND voided_at IS NULL
                ), paid AS (
                    SELECT source_kind, source_id, SUM(amount) AS amount FROM payment_rows
                    WHERE source_id IS NOT NULL GROUP BY source_kind, source_id
                ), ledger_rows AS (
                    SELECT p.category, p.amount AS planned_amount, 0 AS spent,
                           LEAST(p.amount,COALESCE(paid.amount,0)) AS credit
                    FROM planned p LEFT JOIN paid ON paid.source_kind=p.source_kind AND paid.source_id=p.id
                    UNION ALL
                    SELECT category, 0, amount, 0 FROM payment_rows
                )
                SELECT category, SUM(planned_amount) AS estimate, SUM(spent) AS actual, SUM(credit) AS credited
                FROM ledger_rows GROUP BY category
                """, (row) -> {
                    groups.put(Category.valueOf(row.getString("category")),
                            new Line(row.getBigDecimal("estimate"), row.getBigDecimal("actual"), row.getBigDecimal("credited")));
                }, tripId, tripId, tripId, tripId, tripId);
        BigDecimal estimate = groups.values().stream().map(Line::estimate).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal actual = groups.values().stream().map(Line::actual).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Summary(new BudgetTotals(budget, estimate, actual), groups);
    }

    public record Line(BigDecimal estimate, BigDecimal actual, BigDecimal linkedCredit) {
        private static final Line EMPTY = new Line(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public record Summary(BudgetTotals totals, Map<Category, Line> categories, String revision) {
        public Summary {
            categories = Map.copyOf(categories);
        }

        public Summary(BudgetTotals totals, Map<Category, Line> categories) {
            this(totals, categories, "");
        }

        public Line line(Category category) {
            return categories.getOrDefault(category, Line.EMPTY);
        }
    }
}
