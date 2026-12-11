package com.tripcraft.trip;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
@Profile({"mysql", "mysql-test"})
public class TripScope {
    public enum Role {
        OWNER, EDITOR, VIEWER;

        public boolean canWrite() { return this != VIEWER; }
        public boolean canManage() { return this == OWNER; }
    }
    private static final LocalDate FIRST_STORED_DATE = LocalDate.of(1000, 1, 1);
    private static final LocalDate LAST_STORED_DATE = LocalDate.of(9999, 12, 31);
    private final TripRepository trips;
    private final JdbcTemplate sql;

    public TripScope(TripRepository trips, JdbcTemplate sql) {
        this.trips = trips;
        this.sql = sql;
    }

    public Trip read(long actor, long id) {
        role(actor, id);
        return trips.findById(id).orElseThrow(TripScope::missing);
    }

    public Role role(long actor, long id) {
        return sql.query("""
                SELECT CASE WHEN owner_id=? THEN 'OWNER' ELSE m.role END AS member_role
                FROM trip t LEFT JOIN trip_member m ON m.trip_id=t.id AND m.user_id=? AND m.active
                WHERE t.id=? AND (t.owner_id=? OR m.user_id IS NOT NULL)
                """, (row, index) -> Role.valueOf(row.getString(1)), actor, actor, id, actor)
                .stream().findFirst().orElseThrow(TripScope::missing);
    }

    public void requireOwner(long actor, long id) {
        if (!role(actor, id).canManage()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public void requireEditor(long actor, long id) {
        if (!role(actor, id).canWrite()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public Trip lock(long actor, long id) {
        return trips.lockOwned(id, actor).orElseThrow(() -> {
            role(actor, id);
            return new ResponseStatusException(HttpStatus.FORBIDDEN);
        });
    }

    public Trip manage(long actor, long id) {
        return active(lock(actor, id));
    }

    public Trip write(long actor, long id) {
        Trip trip = trips.lockTrip(id).orElseThrow(TripScope::missing);
        if (trip.ownerId() != actor) {
            Role fresh = sql.query("SELECT role FROM trip_member WHERE trip_id=? AND user_id=? AND active FOR UPDATE",
                    (row, index) -> Role.valueOf(row.getString(1)), id, actor).stream().findFirst().orElseThrow(TripScope::missing);
            if (!fresh.canWrite()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return active(trip);
    }

    private static Trip active(Trip trip) {
        if (trip.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        return trip;
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    void validateEdit(Trip trip, Trip.Details proposed) {
        long id = trip.getId();
        if (trip.getCurrencyCode() != proposed.currency() && anyEntries(id)) {
            throw new IllegalArgumentException("Remove dependent travel and ledger entries before changing this trip’s currency.");
        }
        if (!trip.getZoneId().equals(proposed.zone()) && scheduleExists(id)) {
            throw new IllegalArgumentException("The trip time zone cannot change while scheduled records exist.");
        }
        if (trip.getStartDate().equals(proposed.start()) && trip.getEndDate().equals(proposed.end())) {
            return;
        }
        LocalDate checkoutLimit = proposed.end().equals(LAST_STORED_DATE) ? LAST_STORED_DATE : proposed.end().plusDays(1);
        var start = boundedUtc(proposed.start(), proposed.zone());
        var end = boundedUtc(proposed.end().plusDays(1), proposed.zone());
        if (exists("SELECT EXISTS (SELECT 1 FROM activity WHERE trip_id = ? AND (activity_day < ? OR activity_day > ?))",
                   id, proposed.start(), proposed.end())
                || exists("SELECT EXISTS (SELECT 1 FROM accommodation WHERE trip_id = ? AND (check_in < ? OR check_out > ?))",
                          id, proposed.start(), checkoutLimit)
                || exists("SELECT EXISTS (SELECT 1 FROM transportation WHERE trip_id = ? AND (departure_utc < ? OR arrival_utc > ?))",
                          id, start, end)) {
            throw new IllegalArgumentException("The new dates would exclude an activity, accommodation stay, or journey. Update it first.");
        }
    }

    private static LocalDateTime boundedUtc(LocalDate date, java.time.ZoneId zone) {
        LocalDateTime utc = LocalDateTime.ofInstant(date.atStartOfDay(zone).toInstant(), ZoneOffset.UTC);
        if (utc.toLocalDate().isBefore(FIRST_STORED_DATE)) {
            return FIRST_STORED_DATE.atStartOfDay();
        }
        if (utc.toLocalDate().isAfter(LAST_STORED_DATE)) {
            return LAST_STORED_DATE.atTime(23, 59, 59, 999_999_000);
        }
        return utc;
    }

    private boolean scheduleExists(long id) {
        return exists("""
                SELECT EXISTS (SELECT 1 FROM activity WHERE trip_id = ?)
                    OR EXISTS (SELECT 1 FROM accommodation WHERE trip_id = ?)
                    OR EXISTS (SELECT 1 FROM transportation WHERE trip_id = ?)
                """, id, id, id);
    }

    private boolean anyEntries(long id) {
        return scheduleExists(id) || exists("SELECT EXISTS (SELECT 1 FROM expense WHERE trip_id = ?)", id);
    }

    private boolean exists(String query, Object... arguments) {
        return Boolean.TRUE.equals(sql.queryForObject(query, Boolean.class, arguments));
    }
}
