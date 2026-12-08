package com.tripcraft.budget;

import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile({"mysql", "mysql-test"})
public class BudgetLinks {
    public enum Source {
        ACTIVITY("activity", "activity_id", "title", "Activity"),
        ACCOMMODATION("accommodation", "accommodation_id", "title", "Stay"),
        TRANSPORTATION("transportation", "transportation_id", "CONCAT(origin, ' → ', destination)", "Journey");

        private final String table;
        private final String column;
        private final String titleSql;
        private final String label;

        Source(String table, String column, String titleSql, String label) {
            this.table = table;
            this.column = column;
            this.titleSql = titleSql;
            this.label = label;
        }
    }

    private final JdbcTemplate sql;

    public BudgetLinks(JdbcTemplate sql) {
        this.sql = sql;
    }

    public List<Option> options(long trip, long actor) {
        List<Option> options = new ArrayList<>();
        for (Source source : Source.values()) {
            String query = "SELECT r.id, " + source.titleSql
                    + " FROM " + source.table + " r JOIN trip t ON t.id=r.trip_id"
                    + " WHERE r.trip_id=? AND t.owner_id=? ORDER BY r.id";
            options.addAll(sql.query(query, (row, index) -> option(source, row.getLong(1), row.getString(2)), trip, actor));
        }
        return List.copyOf(options);
    }

    Link resolve(long trip, long actor, String value) {
        if (value == null || value.isBlank()) {
            return new Link(null, null, "");
        }
        try {
            String[] parts = value.split(":", -1);
            if (parts.length != 2) {
                throw new IllegalArgumentException();
            }
            Source source = Source.valueOf(parts[0]);
            long id = Long.parseLong(parts[1]);
            String query = "SELECT " + source.titleSql + " FROM " + source.table
                    + " r JOIN trip t ON t.id=r.trip_id WHERE r.id=? AND r.trip_id=? AND t.owner_id=?";
            return sql.query(query, (row, index) -> new Link(source, id, option(source, id, row.getString(1)).label()),
                    id, trip, actor).stream().findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Select a source from this trip."));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Select a source from this trip.");
        }
    }

    public void detach(long trip, long id, Source source) {
        // The caller already holds the owned trip lock. Keep the original payment label.
        sql.update("UPDATE expense SET " + source.column + "=NULL, version=version+1, updated_at=CURRENT_TIMESTAMP(6)"
                + " WHERE trip_id=? AND " + source.column + "=?", trip, id);
    }

    private static Option option(Source source, long id, String title) {
        String label = source.label + " · " + title;
        int end = Math.min(200, label.length());
        if (Character.isHighSurrogate(label.charAt(end - 1))) {
            end--;
        }
        return new Option(source.name() + ":" + id, label.substring(0, end));
    }

    public record Option(String value, String label) {
    }

    record Link(Source source, Long id, String label) {
        Long idFor(Source type) {
            return source == type ? id : null;
        }
    }
}
