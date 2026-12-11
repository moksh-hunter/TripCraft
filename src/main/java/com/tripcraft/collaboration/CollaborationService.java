package com.tripcraft.collaboration;

import com.tripcraft.notifications.TravelEvent;
import com.tripcraft.trip.TripScope;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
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
public class CollaborationService {
    public static final int MAX_ACTIVE_MEMBERS = 50;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TripScope scope;
    private final JdbcTemplate sql;
    private final ApplicationEventPublisher events;

    CollaborationService(TripScope scope, JdbcTemplate sql, ApplicationEventPublisher events) {
        this.scope = scope;
        this.sql = sql;
        this.events = events;
    }

    public record Member(long id, String name, TripScope.Role role, boolean active, long version) { }
    public record Invite(long id, long trip, String tripName, String recipient, TripScope.Role role,
                         String state, LocalDateTime expires, boolean pending) { }
    public record SharedTrip(long id, String name, String destination, LocalDate start, boolean archived, TripScope.Role role) { }

    @Transactional(readOnly = true)
    public List<Member> members(long actor, long trip) {
        return membersForTrip(trip, scope.role(actor, trip).canManage());
    }

    public List<Member> activeMembers(long actor, long trip) {
        scope.role(actor, trip);
        return membersForTrip(trip, false);
    }

    private List<Member> membersForTrip(long trip, boolean includePast) {
        return sql.query("""
                SELECT u.id,u.display_name,'OWNER',TRUE,0 FROM trip t JOIN app_user u ON u.id=t.owner_id WHERE t.id=?
                UNION ALL
                SELECT u.id,u.display_name,m.role,m.active,m.version FROM trip_member m
                JOIN app_user u ON u.id=m.user_id WHERE m.trip_id=? AND (? OR m.active)
                ORDER BY 4 DESC, 3, 1 LIMIT 100
                """, (r, n) -> new Member(r.getLong(1), r.getString(2), TripScope.Role.valueOf(r.getString(3)),
                r.getBoolean(4), r.getLong(5)), trip, trip, includePast);
    }

    @Transactional(readOnly = true)
    public List<SharedTrip> shared(long actor, int page) {
        return sql.query("""
                SELECT t.id,t.name,t.destination_label,t.start_date,t.archived_at IS NOT NULL,m.role
                FROM trip_member m JOIN trip t ON t.id=m.trip_id
                WHERE m.user_id=? AND m.active ORDER BY t.start_date,t.id LIMIT 20 OFFSET ?
                """, (r, n) -> new SharedTrip(r.getLong(1), r.getString(2), r.getString(3),
                r.getObject(4, LocalDate.class), r.getBoolean(5), TripScope.Role.valueOf(r.getString(6))),
                actor, Math.clamp(page, 0, 1000) * 20);
    }

    @Transactional(readOnly = true)
    public List<Invite> outgoing(long actor, long trip) {
        scope.requireOwner(actor, trip);
        return sql.query(inviteSelect() + " WHERE i.trip_id=? ORDER BY i.id DESC LIMIT 50", CollaborationService::invite, trip);
    }

    @Transactional(readOnly = true)
    public List<Invite> incoming(long actor) {
        return sql.query(inviteSelect() + """
                 JOIN app_user u ON u.id=? AND u.normalized_email=i.recipient
                 WHERE i.state='PENDING' AND i.expires_at>UTC_TIMESTAMP(6) AND t.archived_at IS NULL
                 ORDER BY i.id DESC LIMIT 50
                """, CollaborationService::invite, actor);
    }

    @Transactional
    public String invite(long owner, long trip, String email, TripScope.Role role) {
        scope.manage(owner, trip);
        memberRole(role);
        String recipient = normalized(email);
        sql.update("""
                UPDATE trip_invitation SET state='REVOKED',responded_at=UTC_TIMESTAMP(6)
                WHERE trip_id=? AND recipient=? AND state='PENDING'
                """, trip, recipient);
        long pending = sql.queryForObject("""
                SELECT COUNT(*) FROM trip_invitation WHERE trip_id=? AND state='PENDING' AND expires_at>UTC_TIMESTAMP(6)
                """, Long.class, trip);
        if (pending >= MAX_ACTIVE_MEMBERS) throw new IllegalArgumentException("Revoke an outstanding invitation before adding another.");
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        var key = new GeneratedKeyHolder();
        sql.update(connection -> {
            var statement = connection.prepareStatement("""
                    INSERT INTO trip_invitation(trip_id,recipient,token_digest,role,expires_at)
                    VALUES(?,?,?,?,DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 7 DAY))
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, trip);
            statement.setString(2, recipient);
            statement.setString(3, digest(token));
            statement.setString(4, role.name());
            return statement;
        }, key);
        long invitation = key.getKey().longValue();
        sql.query("SELECT id FROM app_user WHERE normalized_email=? AND id<>?", (r, n) -> r.getLong(1), recipient, owner)
                .forEach(user -> events.publishEvent(new TravelEvent(TravelEvent.Kind.INVITATION,
                        "invite:" + invitation, null, owner, user)));
        return token;
    }

    @Transactional
    public void revoke(long owner, long trip, long invite) {
        scope.manage(owner, trip);
        int changed = sql.update("""
                UPDATE trip_invitation SET state='REVOKED',responded_at=UTC_TIMESTAMP(6)
                WHERE id=? AND trip_id=? AND state='PENDING' AND expires_at>UTC_TIMESTAMP(6)
                """, invite, trip);
        if (changed == 0) throw new OptimisticLockingFailureException("The invitation is no longer pending.");
    }

    @Transactional
    public long respond(long actor, long invitation, boolean accept) {
        return respondTo(actor, "i.id", invitation, accept);
    }

    @Transactional
    public long respondLink(long actor, String token, boolean accept) {
        if (token == null || token.length() != 43 || !token.matches("[A-Za-z0-9_-]+")) throw unavailable();
        return respondTo(actor, "i.token_digest", digest(token), accept);
    }

    private long respondTo(long actor, String keyColumn, Object key, boolean accept) {
        // Acquire the trip lock first, without establishing a repeatable-read snapshot of mutable permissions.
        var ids = sql.query("SELECT t.id FROM trip t WHERE t.id=(SELECT i.trip_id FROM trip_invitation i"
                + " JOIN app_user u ON u.normalized_email=i.recipient WHERE u.id=? AND " + keyColumn
                + "=?) AND t.archived_at IS NULL FOR UPDATE",
                (r, n) -> r.getLong(1), actor, key);
        long trip = ids.stream().findFirst().orElseThrow(CollaborationService::unavailable);
        var invitation = sql.query(inviteSelect() + " JOIN app_user u ON u.id=? AND u.normalized_email=i.recipient"
                        + " WHERE " + keyColumn + "=? AND i.trip_id=? FOR UPDATE", CollaborationService::invite, actor, key, trip)
                .stream().findFirst().orElseThrow(CollaborationService::unavailable);
        if (!invitation.pending()) throw new OptimisticLockingFailureException("The invitation is no longer pending.");
        if (accept) join(actor, trip, invitation);
        sql.update("UPDATE trip_invitation SET state=?,responded_at=UTC_TIMESTAMP(6) WHERE id=?",
                accept ? "ACCEPTED" : "REJECTED", invitation.id());
        return trip;
    }

    private void join(long actor, long trip, Invite invite) {
        if (Boolean.TRUE.equals(sql.queryForObject("SELECT owner_id=? FROM trip WHERE id=?", Boolean.class, actor, trip))) {
            throw new OptimisticLockingFailureException("This account already owns the trip.");
        }
        if (Boolean.TRUE.equals(sql.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM trip_member WHERE trip_id=? AND user_id=? AND active)
                """, Boolean.class, trip, actor))) {
            throw new OptimisticLockingFailureException("This account already has access.");
        }
        int count = sql.queryForObject("SELECT COUNT(*) FROM trip_member WHERE trip_id=? AND active", Integer.class, trip);
        if (count >= MAX_ACTIVE_MEMBERS - 1) throw new IllegalArgumentException("This trip has reached its membership limit.");
        int reused = sql.update("""
                UPDATE trip_member SET active=TRUE,role=?,joined_at=UTC_TIMESTAMP(6),updated_at=UTC_TIMESTAMP(6),version=version+1
                WHERE trip_id=? AND user_id=? AND NOT active
                """, invite.role().name(), trip, actor);
        if (reused == 0) {
            int historical = sql.queryForObject("SELECT COUNT(*) FROM trip_member WHERE trip_id=?", Integer.class, trip);
            if (historical >= 249) throw new IllegalArgumentException("This trip has reached its lifetime membership limit.");
            sql.update("INSERT INTO trip_member(trip_id,user_id,role) VALUES(?,?,?)", trip, actor, invite.role().name());
        }
        touch(trip);
        events.publishEvent(new TravelEvent(TravelEvent.Kind.MEMBER_JOINED, "join:" + invite.id(), trip, actor, null));
    }

    @Transactional
    public void change(long owner, long trip, long user, long version, TripScope.Role role, boolean remove) {
        scope.manage(owner, trip);
        changeRow(owner, trip, user, version, role, remove);
    }

    @Transactional
    public void leave(long actor, long trip, long version) {
        if (sql.query("SELECT id FROM trip WHERE id=? AND archived_at IS NULL FOR UPDATE", (r, n) -> r.getLong(1), trip).isEmpty()) {
            throw unavailable();
        }
        if (scope.role(actor, trip).canManage()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        changeRow(actor, trip, actor, version, null, true);
    }

    private void changeRow(long actor, long trip, long user, long version, TripScope.Role role, boolean remove) {
        if (!remove) memberRole(role);
        int changed = remove ? sql.update("""
                UPDATE trip_member SET active=FALSE,version=version+1,updated_at=UTC_TIMESTAMP(6)
                WHERE trip_id=? AND user_id=? AND version=? AND active
                """, trip, user, version) : sql.update("""
                UPDATE trip_member SET role=?,version=version+1,updated_at=UTC_TIMESTAMP(6)
                WHERE trip_id=? AND user_id=? AND version=? AND active
                """, role.name(), trip, user, version);
        if (changed == 0) throw new OptimisticLockingFailureException("This membership changed.");
        touch(trip);
        events.publishEvent(new TravelEvent(TravelEvent.Kind.MEMBERSHIP_CHANGED,
                "member:" + trip + ":" + user + ":" + (version + 1), trip, actor, null));
    }

    private void touch(long trip) {
        sql.update("UPDATE trip SET version=version+1,updated_at=UTC_TIMESTAMP(6) WHERE id=?", trip);
    }

    private static String inviteSelect() {
        return """
                SELECT i.id,i.trip_id,t.name,i.recipient,i.role,i.state,i.expires_at,
                       i.state='PENDING' AND i.expires_at>UTC_TIMESTAMP(6)
                FROM trip_invitation i JOIN trip t ON t.id=i.trip_id
                """;
    }

    private static Invite invite(java.sql.ResultSet r, int n) throws java.sql.SQLException {
        return new Invite(r.getLong(1), r.getLong(2), r.getString(3), r.getString(4), TripScope.Role.valueOf(r.getString(5)),
                r.getString(6), r.getObject(7, LocalDateTime.class), r.getBoolean(8));
    }

    private static String normalized(String email) {
        String value = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (value.length() > 254 || !value.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
                || value.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Enter a valid recipient email address.");
        return value;
    }

    private static void memberRole(TripScope.Role role) {
        if (role != TripScope.Role.EDITOR && role != TripScope.Role.VIEWER) {
            throw new IllegalArgumentException("Choose Editor or Viewer.");
        }
    }

    private static String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
