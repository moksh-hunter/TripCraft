package com.tripcraft.offline;

import com.tripcraft.intelligence.SnapshotReader;
import com.tripcraft.map.Coordinates;
import com.tripcraft.trip.TripScope;
import java.time.Instant;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile({"mysql", "mysql-test"})
class OfflineSnapshots {
    record Stop(String day, String start, String end, String title, String state, Coordinates coordinate) { }
    record Stay(String title, String checkIn, String checkOut) { }
    record Journey(String label, String departure, String arrival) { }
    record Snapshot(String id, String version, String name, String destination, String zone, String start,
                    String end, String currency, boolean canRecord, String savedAt, Coordinates coordinate,
                    List<Stop> activities, List<Stay> stays, List<Journey> journeys,
                    String budget, String estimated, String actual, String remaining) { }
    private final TripScope scope;
    private final SnapshotReader reader;
    private final JdbcTemplate sql;

    OfflineSnapshots(TripScope scope, SnapshotReader reader, JdbcTemplate sql) {
        this.scope = scope;
        this.reader = reader;
        this.sql = sql;
    }

    @Transactional(readOnly = true)
    Snapshot read(long actor, long id) {
        var trip = scope.read(actor, id);
        var data = reader.read(actor, id);
        if (!data.bounded()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Trip is too large for an offline snapshot.");
        }
        var destination = sql.queryForObject("SELECT destination_label FROM trip WHERE id=?", String.class, id);
        var budget = data.ledger().totals();
        return new Snapshot(Long.toString(id), Long.toString(trip.getVersion()), trip.getName(), destination,
                data.zone().getId(), data.start().toString(), data.end().toString(), data.currency(),
                trip.ownerId() == actor && !trip.isArchived(), Instant.now().toString(), data.destination(),
                data.stops().stream().map(stop -> new Stop(stop.day().toString(), stop.start().toString(),
                        stop.end().toString(), stop.title(), stop.state(), stop.point())).toList(),
                data.stays().stream().map(stay -> new Stay(stay.title(), stay.in().toString(), stay.out().toString())).toList(),
                data.journeys().stream().map(journey -> new Journey(journey.label(), journey.departure().toString(),
                        journey.arrival().toString())).toList(),
                budget.budget().toPlainString(), budget.estimated().toPlainString(), budget.actual().toPlainString(),
                budget.remaining().toPlainString());
    }
}
