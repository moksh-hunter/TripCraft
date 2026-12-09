package com.tripcraft.intelligence;

import com.tripcraft.budget.BudgetLedger;
import com.tripcraft.map.Coordinates;
import com.tripcraft.trip.Trip;
import com.tripcraft.trip.TripScope;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.TimeZone;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile({"mysql", "mysql-test"})
public class SnapshotReader {
    static final int MAX_RECORDS = 250;
    private final TripScope trips;
    private final JdbcTemplate sql;
    private final BudgetLedger ledger;

    SnapshotReader(TripScope trips, JdbcTemplate sql, BudgetLedger ledger) {
        this.trips = trips;
        this.sql = sql;
        this.ledger = ledger;
    }

    @Transactional(readOnly = true)
    public TripSnapshot read(long owner, long id) {
        return snapshot(owner, trips.read(owner, id));
    }

    TripSnapshot snapshot(long owner, Trip trip) {
        long id = trip.getId();
        // Match Hibernate's UTC JDBC calendar before converting to its Java local time types.
        Calendar jdbcCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        var destination = sql.queryForObject("SELECT latitude, longitude FROM trip WHERE id=? AND owner_id=?",
                (row, index) -> Coordinates.optional(row.getBigDecimal(1), row.getBigDecimal(2)), id, owner);
        var stops = sql.query("""
                SELECT id,version,activity_day,starts_at,ends_at,title,state,category,priority,route_locked,
                       display_order,latitude,longitude,estimated_cost
                FROM activity WHERE trip_id=? ORDER BY activity_day,starts_at,id LIMIT ?
                """, (r, i) -> new TripSnapshot.Stop(r.getLong(1), r.getLong(2), r.getObject(3, LocalDate.class),
                localTime(r, 4, jdbcCalendar), localTime(r, 5, jdbcCalendar), r.getString(6), r.getString(7),
                r.getString(8), r.getString(9), r.getBoolean(10), r.getLong(11),
                Coordinates.optional(r.getBigDecimal(12), r.getBigDecimal(13)), r.getBigDecimal(14)), id, MAX_RECORDS + 1);
        var stays = sql.query("""
                SELECT id,version,title,check_in,check_out,check_in_time,check_out_time
                FROM accommodation WHERE trip_id=? AND state<>'CANCELLED' ORDER BY check_in,id LIMIT ?
                """, (r, i) -> new TripSnapshot.Stay(r.getLong(1), r.getLong(2), r.getString(3),
                r.getObject(4, LocalDate.class), r.getObject(5, LocalDate.class),
                localTime(r, 6, jdbcCalendar), localTime(r, 7, jdbcCalendar)), id, MAX_RECORDS + 1);
        var journeys = sql.query("""
                SELECT id,version,CONCAT(origin,' → ',destination),departure_utc,arrival_utc
                FROM transportation WHERE trip_id=? AND state<>'CANCELLED' ORDER BY departure_utc,id LIMIT ?
                """, (r, i) -> new TripSnapshot.Journey(r.getLong(1), r.getLong(2), r.getString(3),
                r.getTimestamp(4, jdbcCalendar).toLocalDateTime(), r.getTimestamp(5, jdbcCalendar).toLocalDateTime()),
                id, MAX_RECORDS + 1);
        List<String> categories = sql.query("SELECT categories FROM travel_preference WHERE user_id=?",
                (r, i) -> r.getString(1), owner);
        var interests = new HashSet<String>();
        categories.stream().filter(value -> !value.isBlank()).forEach(value -> interests.addAll(Arrays.asList(value.split(","))));
        return new TripSnapshot(id, trip.getVersion(), trip.getZoneId(), trip.getStartDate(), trip.getEndDate(),
                trip.getCurrencyCode().name(), trip.getEmergencyReserve(), destination, stops, stays, journeys,
                ledger.read(owner, id), interests,
                stops.size() <= MAX_RECORDS && stays.size() <= MAX_RECORDS && journeys.size() <= MAX_RECORDS);
    }

    private static LocalTime localTime(ResultSet row, int column, Calendar jdbcCalendar) throws SQLException {
        var time = row.getTime(column, jdbcCalendar);
        return time == null ? null : time.toLocalTime();
    }
}
