package com.tripcraft.analytics;

import com.tripcraft.budget.BudgetTotals;
import com.tripcraft.intelligence.Intelligence;
import com.tripcraft.intelligence.SnapshotReader;
import com.tripcraft.settlement.Settlements;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile({"mysql", "mysql-test"})
class TravelAnalytics {
    private static final String AUTHORIZED = """
            WITH visible AS (
                SELECT t.* FROM trip t
                WHERE (t.owner_id=? OR EXISTS (
                    SELECT 1 FROM trip_member m WHERE m.trip_id=t.id AND m.user_id=? AND m.active
                ))
            ), filtered AS (
                SELECT * FROM visible WHERE start_date<=? AND end_date>=? AND (? IS NULL OR id=?)
            )
            """;

    private final JdbcTemplate sql;
    private final TripScope scope;
    private final SnapshotReader snapshots;
    private final Intelligence intelligence;
    private final Settlements settlements;

    TravelAnalytics(JdbcTemplate sql, TripScope scope, SnapshotReader snapshots,
                    Intelligence intelligence, Settlements settlements) {
        this.sql = sql;
        this.scope = scope;
        this.snapshots = snapshots;
        this.intelligence = intelligence;
        this.settlements = settlements;
    }

    record Counts(long total, long upcoming, long ongoing, long completed, long archived,
                  long cancelled, BigDecimal averageDays) { }
    record Money(String currency, BigDecimal budget, BigDecimal estimated, BigDecimal actual) {
        public BudgetTotals totals() { return new BudgetTotals(budget, estimated, actual); }
        public BigDecimal variance() { return estimated.subtract(actual); }
        public BigDecimal comparisonMaximum() { return actual.max(estimated).max(BigDecimal.ONE); }
        public BigDecimal utilizationMeter() { return totals().actualUtilization().min(BigDecimal.valueOf(100)); }
    }
    record Spending(String currency, String label, BigDecimal amount) { }
    record Destination(String name, long trips) { }
    record TripOption(long id, String name, LocalDate start, LocalDate end) { }
    record Dashboard(Counts counts, List<Money> money, List<Spending> categories, List<Spending> daily,
                     List<Destination> destinations, List<TripOption> trips, Intelligence.Assessment readiness,
                     Settlements.Dashboard group, String selectedCurrency) {
        public BigDecimal dailyPeak(String currency) {
            return daily.stream().filter(row -> row.currency().equals(currency)).map(Spending::amount)
                    .max(BigDecimal::compareTo).orElse(BigDecimal.ONE);
        }
    }

    @Transactional(readOnly = true)
    Dashboard dashboard(long actor, LocalDate from, LocalDate to, Long trip, int page) {
        if (from.getYear() < 1000 || to.getYear() > 9999 || from.isAfter(to) || from.plusDays(365).isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select a date range of up to 366 days.");
        }
        String currency = trip == null ? null : scope.read(actor, trip).getCurrencyCode().name();
        Object[] filters = {actor, actor, to, from, trip, trip};
        var counts = sql.queryForObject(AUTHORIZED + """
                , dated AS (
                    SELECT *, COALESCE(DATE(CONVERT_TZ(UTC_TIMESTAMP(),'+00:00',zone_id)),UTC_DATE()) AS today
                    FROM filtered
                )
                SELECT COUNT(*),
                       COUNT(CASE WHEN archived_at IS NULL AND status NOT IN ('COMPLETED','CANCELLED') AND start_date>today THEN 1 END),
                       COUNT(CASE WHEN archived_at IS NULL AND status NOT IN ('COMPLETED','CANCELLED') AND today BETWEEN start_date AND end_date THEN 1 END),
                       COUNT(CASE WHEN archived_at IS NULL AND (status='COMPLETED' OR (status<>'CANCELLED' AND end_date<today)) THEN 1 END),
                       COUNT(archived_at),
                       COUNT(CASE WHEN archived_at IS NULL AND status='CANCELLED' THEN 1 END),
                       COALESCE(AVG(DATEDIFF(end_date,start_date)+1),0)
                FROM dated
                """, (r, i) -> new Counts(r.getLong(1), r.getLong(2), r.getLong(3), r.getLong(4), r.getLong(5),
                r.getLong(6), r.getBigDecimal(7)), filters);
        var totals = sql.query(AUTHORIZED + """
                , money AS (
                    SELECT currency_code, budget, 0 AS estimate, 0 AS actual FROM filtered
                    UNION ALL SELECT t.currency_code, 0, a.estimated_cost, 0
                      FROM filtered t JOIN activity a ON a.trip_id=t.id WHERE a.state<>'SKIPPED'
                    UNION ALL SELECT t.currency_code, 0, DATEDIFF(a.check_out,a.check_in)*a.nightly_rate, 0
                      FROM filtered t JOIN accommodation a ON a.trip_id=t.id WHERE a.state<>'CANCELLED'
                    UNION ALL SELECT t.currency_code, 0, j.estimated_cost, 0
                      FROM filtered t JOIN transportation j ON j.trip_id=t.id WHERE j.state<>'CANCELLED'
                    UNION ALL SELECT t.currency_code, 0, IF(e.kind='PLANNED_EXTRA',e.amount,0), IF(e.kind='ACTUAL',e.amount,0)
                      FROM filtered t JOIN expense e ON e.trip_id=t.id WHERE e.voided_at IS NULL
                )
                SELECT currency_code,SUM(budget),SUM(estimate),SUM(actual) FROM money GROUP BY currency_code ORDER BY currency_code
                """, (r, i) -> new Money(r.getString(1), r.getBigDecimal(2), r.getBigDecimal(3),
                r.getBigDecimal(4)), filters);
        var categories = sql.query(AUTHORIZED + """
                SELECT t.currency_code,e.category,SUM(e.amount) FROM filtered t JOIN expense e ON e.trip_id=t.id
                WHERE e.kind='ACTUAL' AND e.voided_at IS NULL
                GROUP BY t.currency_code,e.category ORDER BY t.currency_code,SUM(e.amount) DESC,e.category
                """, (r, i) -> new Spending(r.getString(1), r.getString(2), r.getBigDecimal(3)), filters);
        var daily = sql.query(AUTHORIZED + """
                SELECT t.currency_code,e.incurred_on,SUM(e.amount) FROM filtered t JOIN expense e ON e.trip_id=t.id
                WHERE e.kind='ACTUAL' AND e.voided_at IS NULL AND e.incurred_on BETWEEN ? AND ?
                GROUP BY t.currency_code,e.incurred_on ORDER BY e.incurred_on,t.currency_code
                """, (r, i) -> new Spending(r.getString(1), r.getString(2), r.getBigDecimal(3)),
                actor, actor, to, from, trip, trip, from, to);
        var destinations = sql.query(AUTHORIZED + """
                SELECT CONCAT(destination_label,', ',destination_country_code),COUNT(*) FROM filtered
                GROUP BY destination_label,destination_country_code ORDER BY COUNT(*) DESC,1 LIMIT 12
                """, (r, i) -> new Destination(r.getString(1), r.getLong(2)), filters);
        var trips = sql.query(AUTHORIZED + """
                SELECT id,name,start_date,end_date FROM filtered ORDER BY start_date DESC,id DESC LIMIT 13 OFFSET ?
                """, (r, i) -> new TripOption(r.getLong(1), r.getString(2), r.getObject(3, LocalDate.class),
                r.getObject(4, LocalDate.class)), actor, actor, to, from, trip, trip, page * 12L);
        return new Dashboard(counts, totals, categories, daily, destinations, trips,
                trip == null ? null : intelligence.assess(snapshots.read(actor, trip), Map.of()),
                trip == null ? null : settlements.dashboard(actor, trip, 0), currency);
    }
}
