package com.tripcraft.reporting;

import com.tripcraft.budget.BudgetLedger;
import com.tripcraft.intelligence.Intelligence;
import com.tripcraft.intelligence.SnapshotReader;
import com.tripcraft.settlement.Settlements;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
class TravelReports {
    enum Type { ITINERARY, BUDGET, SETTLEMENTS, SUMMARY }
    record Info(String name, String destination, String notes) { }
    record Entry(String when, String title, String detail, String booking, String notes) { }
    record Expense(LocalDate date, String title, String category, BigDecimal amount, String kind) { }
    record Report(Info trip, String dates, String currency, BigDecimal reserve, Instant generated,
                  List<Entry> activities, List<Entry> stays, List<Entry> journeys, BudgetLedger.Summary budget,
                  List<Expense> expenses, Settlements.Dashboard settlements, Intelligence.Assessment readiness) { }
    private static final int MAX_ROWS = 150;
    private final TripScope scope;
    private final JdbcTemplate sql;
    private final BudgetLedger ledger;
    private final Settlements settlements;
    private final SnapshotReader snapshots;
    private final Intelligence intelligence;

    TravelReports(TripScope scope, JdbcTemplate sql, BudgetLedger ledger, Settlements settlements,
                  SnapshotReader snapshots, Intelligence intelligence) {
        this.scope = scope;
        this.sql = sql;
        this.ledger = ledger;
        this.settlements = settlements;
        this.snapshots = snapshots;
        this.intelligence = intelligence;
    }

    @Transactional(readOnly = true)
    Report read(long actor, long id, Type type) {
        var trip = scope.read(actor, id);
        boolean owner = trip.ownerId() == actor;
        boolean schedule = type == Type.ITINERARY || type == Type.SUMMARY;
        boolean finance = type == Type.BUDGET || type == Type.SUMMARY;
        boolean group = type == Type.SETTLEMENTS || type == Type.SUMMARY;
        // Decode schedule columns with the same JDBC calendar as Hibernate and the planning snapshot.
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        var info = sql.queryForObject("""
                SELECT name,destination_label,CASE WHEN ? THEN notes ELSE '' END FROM trip WHERE id=?
                """, (r, i) -> new Info(r.getString(1), r.getString(2), r.getString(3)), owner && schedule, id);
        var activities = schedule ? sql.query("""
                SELECT activity_day,starts_at,ends_at,title,location,CASE WHEN ? THEN notes ELSE '' END,state
                FROM activity WHERE trip_id=? ORDER BY activity_day,starts_at,id LIMIT ?
                """, (r, i) -> new Entry(r.getObject(1, LocalDate.class) + "  " + localTime(r, 2, utc) + "–" + localTime(r, 3, utc),
                r.getString(4), withState(r.getString(5), r.getString(7)), "", r.getString(6)), owner, id, MAX_ROWS) : List.<Entry>of();
        var stays = schedule ? sql.query("""
                SELECT check_in,check_out,title,location,CASE WHEN ? THEN booking_reference ELSE '' END,
                       CASE WHEN ? THEN notes ELSE '' END,state,check_in_time,check_out_time
                FROM accommodation WHERE trip_id=? ORDER BY check_in,id LIMIT ?
                """, (r, i) -> new Entry(dateTime(r, 1, 8, utc) + " to " + dateTime(r, 2, 9, utc), r.getString(3),
                withState(r.getString(4), r.getString(7)), r.getString(5), r.getString(6)), owner, owner, id, MAX_ROWS) : List.<Entry>of();
        var journeys = schedule ? sql.query("""
                SELECT departure_utc,arrival_utc,departure_zone,arrival_zone,origin,destination,mode,carrier,
                       CASE WHEN ? THEN booking_reference ELSE '' END,CASE WHEN ? THEN notes ELSE '' END,state
                FROM transportation WHERE trip_id=? ORDER BY departure_utc,id LIMIT ?
                """, (r, i) -> new Entry(endpoint(r, 1, 3, utc) + " to " + endpoint(r, 2, 4, utc),
                r.getString(5) + " to " + r.getString(6), r.getString(7) + " · " + withState(r.getString(8), r.getString(11)),
                r.getString(9), r.getString(10)), owner, owner, id, MAX_ROWS) : List.<Entry>of();
        var expenses = finance || group ? sql.query("""
                SELECT incurred_on,title,category,amount,kind
                FROM expense WHERE trip_id=? AND voided_at IS NULL AND (? OR payer_id IS NOT NULL)
                ORDER BY incurred_on DESC,id DESC LIMIT ?
                """, (r, i) -> new Expense(r.getObject(1, LocalDate.class), r.getString(2), r.getString(3), r.getBigDecimal(4),
                r.getString(5)), id, finance && owner, MAX_ROWS) : List.<Expense>of();
        return new Report(info, trip.getStartDate() + " to " + trip.getEndDate() + " · " + trip.getZoneId(),
                trip.getCurrencyCode().name(), trip.getEmergencyReserve(), Instant.now(), activities, stays, journeys,
                finance ? ledger.read(actor, id) : null, expenses, group ? settlements.dashboard(actor, id, 0) : null,
                type == Type.SUMMARY ? intelligence.assess(snapshots.read(actor, id), Map.of()) : null);
    }

    private static String withState(String detail, String state) {
        return detail.isBlank() ? state : detail + " · " + state;
    }

    private static LocalTime localTime(ResultSet row, int time, Calendar utc) throws SQLException {
        var value = row.getTime(time, utc);
        return value == null ? null : value.toLocalTime();
    }

    private static String dateTime(ResultSet row, int date, int time, Calendar utc) throws SQLException {
        var value = localTime(row, time, utc);
        return row.getObject(date, LocalDate.class) + (value == null ? "" : " " + value);
    }

    private static String endpoint(ResultSet row, int time, int zone, Calendar utc) throws SQLException {
        var local = row.getTimestamp(time, utc).toLocalDateTime().atOffset(ZoneOffset.UTC)
                .atZoneSameInstant(ZoneId.of(row.getString(zone)));
        return local.toLocalDate() + " " + local.toLocalTime() + " " + local.getZone().getId();
    }
}
