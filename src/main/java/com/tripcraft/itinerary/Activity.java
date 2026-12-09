package com.tripcraft.itinerary;

import com.tripcraft.trip.Trip;
import com.tripcraft.trip.TripEntry;
import com.tripcraft.trip.TripInputs;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
class Activity extends TripEntry {
    enum Category {
        SIGHTSEEING("Sightseeing", "compass"), FOOD("Food", "pin"), OUTDOORS("Outdoors", "map"),
        CULTURE("Culture", "compass"), SHOPPING("Shopping", "wallet"), OTHER("Other", "calendar");

        private final String label;
        private final String icon;
        Category(String label, String icon) { this.label = label; this.icon = icon; }
        public String getLabel() { return label; }
        public String getIcon() { return icon; }
    }

    enum Priority {
        LOW("Low"), NORMAL("Normal"), HIGH("High");
        private final String label;
        Priority(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    enum State {
        PLANNED("Planned"), COMPLETED("Completed"), SKIPPED("Skipped");
        private final String label;
        State(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    private LocalDate activityDay;
    private LocalTime startsAt;
    private LocalTime endsAt;
    private String title;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Category category;
    private String location;
    private String notes;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Priority priority;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private State state;
    @Column(precision = 19, scale = 4)
    private BigDecimal estimatedCost;
    private long displayOrder;
    private boolean routeLocked;

    protected Activity() {
    }

    Activity(Trip trip, ActivityForm form, long order) {
        super(trip);
        apply(trip, form, order);
    }

    void apply(Trip trip, ActivityForm form, long order) {
        LocalDate day = TripInputs.date(form.day());
        if (day.isBefore(trip.getStartDate()) || day.isAfter(trip.getEndDate())) {
            throw new IllegalArgumentException("Choose a day within this trip.");
        }
        if (form.start() == null || form.end() == null || !form.end().isAfter(form.start())) {
            throw new IllegalArgumentException("The activity must end later on the same day.");
        }
        TripInputs.utc(day.atTime(form.start()), trip.getZoneId());
        TripInputs.utc(day.atTime(form.end()), trip.getZoneId());
        title = TripInputs.text(form.title(), 120, true);
        location = TripInputs.text(form.location(), 200, false);
        notes = TripInputs.text(form.notes(), 2000, false);
        if (form.category() == null || form.priority() == null || form.state() == null) {
            throw new IllegalArgumentException("Select a category, priority and status.");
        }
        category = form.category();
        priority = form.priority();
        state = form.state();
        estimatedCost = TripInputs.amount(form.cost());
        activityDay = day;
        startsAt = form.start();
        endsAt = form.end();
        displayOrder = order;
    }

    ActivityForm form() {
        return new ActivityForm(title, activityDay, startsAt, endsAt, category, location, notes,
                priority, state, estimatedCost.setScale(2), getVersion());
    }

    LocalDate day() { return activityDay; }
    LocalTime start() { return startsAt; }
    LocalTime end() { return endsAt; }
    State state() { return state; }
    boolean routeLocked() { return routeLocked; }
    void lockRoute(boolean locked) { routeLocked = locked; }
    long order() { return displayOrder; }
    void reorder(long order) { displayOrder = order; }
}
