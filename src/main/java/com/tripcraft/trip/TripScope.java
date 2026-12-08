package com.tripcraft.trip;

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
    private final TripRepository trips;
    private final JdbcTemplate sql;

    public TripScope(TripRepository trips, JdbcTemplate sql) {
        this.trips = trips;
        this.sql = sql;
    }

    public Trip read(long actor, long id) {
        return trips.findByIdAndOwnerId(id, actor).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public Trip lock(long actor, long id) {
        return trips.lockOwned(id, actor).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public Trip write(long actor, long id) {
        Trip trip = lock(actor, id);
        if (trip.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        return trip;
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
        var start = LocalDateTime.ofInstant(proposed.start().atStartOfDay(proposed.zone()).toInstant(), ZoneOffset.UTC);
        var end = LocalDateTime.ofInstant(proposed.end().plusDays(1).atStartOfDay(proposed.zone()).toInstant(), ZoneOffset.UTC);
        if (exists("SELECT EXISTS (SELECT 1 FROM activity WHERE trip_id = ? AND (activity_day < ? OR activity_day > ?))",
                   id, proposed.start(), proposed.end())
                || exists("SELECT EXISTS (SELECT 1 FROM accommodation WHERE trip_id = ? AND (check_in < ? OR check_out > ?))",
                          id, proposed.start(), proposed.end().plusDays(1))
                || exists("SELECT EXISTS (SELECT 1 FROM transportation WHERE trip_id = ? AND (departure_utc < ? OR arrival_utc > ?))",
                          id, start, end)) {
            throw new IllegalArgumentException("The new dates would exclude an activity, accommodation stay, or journey. Update it first.");
        }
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
