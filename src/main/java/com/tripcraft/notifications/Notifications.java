package com.tripcraft.notifications;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile({"mysql", "mysql-test"})
public class Notifications {
    public enum Filter { ALL, UNREAD, READ }

    private static final String VISIBILITY = """
            (n.trip_id IS NULL OR t.owner_id=n.user_id OR EXISTS(
                SELECT 1 FROM trip_member m WHERE m.trip_id=n.trip_id AND m.user_id=n.user_id AND m.active))
            """;
    private final JdbcTemplate sql;

    Notifications(JdbcTemplate sql) {
        this.sql = sql;
    }

    public record Entry(long id, TravelEvent.Kind kind, String tripName, Long trip,
                        LocalDateTime createdAt, boolean read) {
        public String link() {
            if (kind == TravelEvent.Kind.INVITATION) return "/group-invitations";
            return "/trips/" + trip + (kind.getSection().isBlank() ? "" : "/" + kind.getSection());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onEvent(TravelEvent event) {
        if (event.recipient() != null) {
            sql.update("""
                    INSERT INTO notification(user_id,trip_id,kind,event_key,created_at)
                    VALUES(?,?,?,?,UTC_TIMESTAMP(6))
                    ON DUPLICATE KEY UPDATE notification.id=notification.id
                    """, event.recipient(), event.trip(), event.kind().name(), event.key());
        } else {
            fanOut(event);
        }
    }

    private void fanOut(TravelEvent event) {
        sql.update("""
                INSERT INTO notification(user_id,trip_id,kind,event_key,created_at)
                SELECT people.user_id,?,?,?,UTC_TIMESTAMP(6) FROM (
                    SELECT owner_id AS user_id FROM trip WHERE id=? AND archived_at IS NULL
                    UNION
                    SELECT m.user_id FROM trip_member m JOIN trip t ON t.id=m.trip_id
                        WHERE m.trip_id=? AND t.archived_at IS NULL AND m.active
                ) people WHERE people.user_id<>?
                ON DUPLICATE KEY UPDATE notification.id=notification.id
                """, event.trip(), event.kind().name(), event.key(), event.trip(), event.trip(), event.actor());
    }

    @Transactional(readOnly = true)
    public long unread(long actor) {
        return sql.queryForObject("SELECT COUNT(*) FROM notification n LEFT JOIN trip t ON t.id=n.trip_id "
                + "WHERE n.user_id=? AND n.read_at IS NULL AND " + VISIBILITY, Long.class, actor);
    }

    @Transactional(readOnly = true)
    public List<Entry> list(long actor, Filter filter, int page) {
        return sql.query("""
                SELECT n.id,n.kind,t.name,n.trip_id,n.created_at,n.read_at IS NOT NULL
                FROM notification n LEFT JOIN trip t ON t.id=n.trip_id
                WHERE n.user_id=? AND (? OR (n.read_at IS NULL)=?) AND
                """ + VISIBILITY + " ORDER BY n.id DESC LIMIT 20 OFFSET ?",
                (r, i) -> new Entry(r.getLong(1), TravelEvent.Kind.valueOf(r.getString(2)), r.getString(3),
                        r.getObject(4, Long.class), r.getObject(5, LocalDateTime.class), r.getBoolean(6)),
                actor, filter == Filter.ALL, filter == Filter.UNREAD, Math.clamp(page, 0, 1000) * 20);
    }

    @Transactional
    public void mark(long actor, long id, boolean read) {
        var visible = sql.query("""
                SELECT n.id FROM notification n LEFT JOIN trip t ON t.id=n.trip_id
                WHERE n.id=? AND n.user_id=? AND
                """ + VISIBILITY, (r, i) -> r.getLong(1), id, actor);
        if (visible.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        sql.update("""
                UPDATE notification SET read_at=IF(?,COALESCE(read_at,UTC_TIMESTAMP(6)),NULL)
                WHERE id=? AND user_id=?
                """, read, id, actor);
    }

    @Transactional
    public void markAll(long actor) {
        sql.update("""
                UPDATE notification n LEFT JOIN trip t ON t.id=n.trip_id
                SET n.read_at=UTC_TIMESTAMP(6) WHERE n.user_id=? AND n.read_at IS NULL AND
                """ + VISIBILITY, actor);
    }

    @Transactional
    public long generateReminders(long afterTrip, Instant now) {
        var utc = now.atOffset(ZoneOffset.UTC).toLocalDate();
        var upcoming = sql.query("""
                SELECT id, start_date, zone_id FROM trip
                WHERE id>? AND archived_at IS NULL AND status='PLANNED' AND start_date BETWEEN ? AND ?
                ORDER BY id LIMIT 40
                """, (r, i) -> new Upcoming(r.getLong(1), r.getObject(2, java.time.LocalDate.class),
                        ZoneId.of(r.getString(3))), afterTrip, utc, utc.plusDays(2));
        for (Upcoming trip : upcoming) {
            if (now.atZone(trip.zone()).toLocalDate().plusDays(1).equals(trip.start())) {
                fanOut(new TravelEvent(TravelEvent.Kind.TRIP_START, "trip-start:" + trip.id() + ":" + trip.start(),
                        trip.id(), 0, null));
            }
        }
        return upcoming.size() < 40 ? 0 : upcoming.getLast().id();
    }

    private record Upcoming(long id, java.time.LocalDate start, ZoneId zone) { }
}
