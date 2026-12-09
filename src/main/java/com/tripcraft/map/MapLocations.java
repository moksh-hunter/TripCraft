package com.tripcraft.map;

import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile({"mysql", "mysql-test"})
public class MapLocations {
    public enum Kind {
        DESTINATION("trip", "", "Destination"), ACTIVITY("activity", "", "Activity"),
        STAY("accommodation", "", "Accommodation"), DEPARTURE("transportation", "origin_", "Departure"),
        ARRIVAL("transportation", "destination_", "Arrival");

        private final String table;
        private final String prefix;
        private final String label;

        Kind(String table, String prefix, String label) {
            this.table = table;
            this.prefix = prefix;
            this.label = label;
        }

        public String getLabel() { return label; }
    }

    private final TripScope scope;
    private final JdbcTemplate sql;

    MapLocations(TripScope scope, JdbcTemplate sql) {
        this.scope = scope;
        this.sql = sql;
    }

    @Transactional(readOnly = true)
    public Day day(long owner, long tripId, LocalDate requested) {
        var trip = scope.read(owner, tripId);
        var day = requested == null ? trip.getStartDate() : requested;
        if (day.isBefore(trip.getStartDate()) || day.isAfter(trip.getEndDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        List<Pin> pins = new ArrayList<>();
        pins.addAll(read(Kind.DESTINATION, "destination_label", "id=? AND owner_id=?", tripId, owner));
        pins.addAll(read(Kind.ACTIVITY, "title", """
                trip_id=? AND activity_day=? ORDER BY display_order,id
                """, tripId, day));
        pins.addAll(read(Kind.STAY, "title", "trip_id=? ORDER BY check_in,id", tripId));
        pins.addAll(read(Kind.DEPARTURE, "origin", "trip_id=? ORDER BY departure_utc,id", tripId));
        pins.addAll(read(Kind.ARRIVAL, "destination", "trip_id=? ORDER BY arrival_utc,id", tripId));
        return new Day(day, List.copyOf(pins));
    }

    @Transactional(readOnly = true)
    public boolean outdoors(long owner, long trip, LocalDate day) {
        scope.read(owner, trip);
        return Boolean.TRUE.equals(sql.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM activity WHERE trip_id=? AND activity_day=?
                    AND category='OUTDOORS' AND state<>'SKIPPED')
                """, Boolean.class, trip, day));
    }

    @Transactional
    public void update(long owner, long trip, Kind kind, long id, long version, Coordinates point) {
        scope.write(owner, trip);
        boolean destination = kind == Kind.DESTINATION;
        String parent = destination ? "owner_id=?" : "trip_id=?";
        if (destination && id != trip || !Boolean.TRUE.equals(sql.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM " + kind.table + " WHERE id=? AND " + parent + ")",
                Boolean.class, id, destination ? owner : trip))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        int changed = sql.update("UPDATE " + kind.table + " SET " + kind.prefix + "latitude=?, "
                + kind.prefix + "longitude=?, version=version+1, updated_at=CURRENT_TIMESTAMP(6)"
                + " WHERE id=? AND " + parent + " AND version=?",
                point == null ? null : BigDecimal.valueOf(point.latitude()),
                point == null ? null : BigDecimal.valueOf(point.longitude()),
                id, destination ? owner : trip, version);
        if (changed != 1) {
            throw new OptimisticLockingFailureException("The location changed");
        }
    }

    private List<Pin> read(Kind kind, String labelColumn, String condition, Object... parameters) {
        return sql.query("SELECT id, version, " + labelColumn + ", " + kind.prefix + "latitude, "
                + kind.prefix + "longitude FROM " + kind.table + " WHERE " + condition,
                (row, index) -> new Pin(kind, row.getLong(1), row.getLong(2), row.getString(3),
                        Coordinates.optional(row.getBigDecimal(4), row.getBigDecimal(5))), parameters);
    }

    public record Pin(Kind kind, long id, long version, String label, Coordinates point) {
        public String key() { return kind.name() + "-" + id; }
    }

    public record Day(LocalDate day, List<Pin> pins) {
        public Pin forecastLocation() {
            return pins.stream().filter(pin -> pin.kind() == Kind.DESTINATION || pin.kind() == Kind.ACTIVITY)
                    .filter(pin -> pin.point() != null).findFirst().orElse(null);
        }

        public Coordinates forecastPoint() {
            var location = forecastLocation();
            return location == null ? null : location.point();
        }

        public List<Pin> activities() {
            return pins.stream().filter(pin -> pin.kind() == Kind.ACTIVITY).toList();
        }
    }
}
