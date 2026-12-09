package com.tripcraft.intelligence;

import com.tripcraft.budget.BudgetLedger;
import com.tripcraft.map.Coordinates;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public record TripSnapshot(long id, long version, ZoneId zone, LocalDate start, LocalDate end, String currency,
                           BigDecimal reserve, Coordinates destination, List<Stop> stops, List<Stay> stays,
                           List<Journey> journeys, BudgetLedger.Summary ledger, Set<String> interests, boolean bounded) {
    public TripSnapshot {
        stops = List.copyOf(stops);
        stays = List.copyOf(stays);
        journeys = List.copyOf(journeys);
        interests = Set.copyOf(interests);
    }

    public List<Stop> day(LocalDate date) {
        return stops.stream().filter(stop -> stop.active() && stop.day().equals(date))
                .sorted(Comparator.comparing(Stop::start).thenComparingLong(Stop::id)).toList();
    }

    public record Stop(long id, long version, LocalDate day, LocalTime start, LocalTime end, String title,
                       String state, String category, String priority, boolean locked, long displayOrder,
                       Coordinates point, BigDecimal cost) {
        public boolean active() { return !state.equals("SKIPPED"); }
        public boolean fixed() { return locked || !state.equals("PLANNED"); }
        public Duration duration() { return Duration.between(start, end); }
        public Stop scheduled(LocalDate date, LocalTime starts, LocalTime ends) {
            return new Stop(id, version, date, starts, ends, title, state, category, priority, locked, displayOrder, point, cost);
        }
    }

    public record Stay(long id, long version, String title, LocalDate in, LocalDate out, LocalTime inTime, LocalTime outTime) { }
    public record Journey(long id, long version, String label, LocalDateTime departure, LocalDateTime arrival) { }
}
