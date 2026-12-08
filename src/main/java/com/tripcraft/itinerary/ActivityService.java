package com.tripcraft.itinerary;

import com.tripcraft.budget.BudgetLinks;
import com.tripcraft.trip.Trip;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
class ActivityService {
    private final TripScope scope;
    private final ActivityRepository activities;
    private final BudgetLinks links;

    ActivityService(TripScope scope, ActivityRepository activities, BudgetLinks links) {
        this.scope = scope;
        this.activities = activities;
        this.links = links;
    }

    @Transactional(readOnly = true)
    Day day(long actor, long tripId, LocalDate requested) {
        Trip trip = scope.read(actor, tripId);
        LocalDate date = requested == null ? trip.getStartDate() : requested;
        if (date.isBefore(trip.getStartDate()) || date.isAfter(trip.getEndDate())) {
            throw new IllegalArgumentException("Choose a day within this trip.");
        }
        var entries = ordered(tripId, actor, date);
        var conflicts = new HashSet<Long>();
        var chronological = entries.stream().filter(entry -> entry.state() != Activity.State.SKIPPED)
                .sorted(java.util.Comparator.comparing(Activity::start)).toList();
        Activity latest = null;
        for (Activity activity : chronological) {
            if (latest != null && activity.start().isBefore(latest.end())) {
                conflicts.add(latest.getId());
                conflicts.add(activity.getId());
            }
            if (latest == null || activity.end().isAfter(latest.end())) {
                latest = activity;
            }
        }
        List<Row> rows = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < entries.size(); i++) {
            Activity activity = entries.get(i);
            ActivityForm form = activity.form();
            rows.add(new Row(activity.getId(), form, conflicts.contains(activity.getId()), i > 0, i + 1 < entries.size()));
            if (activity.state() != Activity.State.SKIPPED) {
                total = total.add(form.cost());
            }
        }
        return new Day(date, List.copyOf(rows), total, !conflicts.isEmpty());
    }

    @Transactional(readOnly = true)
    ActivityForm editForm(long actor, long trip, long id) {
        return activities.requireOwned(actor, trip, id).form();
    }

    @Transactional
    void save(long actor, long tripId, Long id, ActivityForm form) {
        Trip trip = scope.write(actor, tripId);
        if (id == null) {
            activities.save(new Activity(trip, form, nextOrder(tripId, actor, form.day())));
        } else {
            Activity activity = activities.requireOwned(actor, tripId, id);
            activity.requireVersion(form.version());
            long order = activity.day().equals(form.day()) ? activity.order() : nextOrder(tripId, actor, form.day());
            activity.apply(trip, form, order);
        }
    }

    @Transactional
    LocalDate remove(long actor, long trip, long id, long version) {
        scope.write(actor, trip);
        var activity = activities.requireOwned(actor, trip, id);
        activity.requireVersion(version);
        links.detach(trip, id, BudgetLinks.Source.ACTIVITY);
        activities.delete(activity);
        return activity.day();
    }

    @Transactional
    LocalDate move(long actor, long trip, long id, long version, Direction direction) {
        scope.write(actor, trip);
        var activity = activities.requireOwned(actor, trip, id);
        activity.requireVersion(version);
        List<Activity> entries = ordered(trip, actor, activity.day());
        int next = entries.indexOf(activity) + (direction == Direction.UP ? -1 : 1);
        if (next >= 0 && next < entries.size()) {
            var neighbor = entries.get(next);
            long original = activity.order();
            activity.reorder(neighbor.order());
            neighbor.reorder(original);
        }
        return activity.day();
    }

    private long nextOrder(long trip, long actor, LocalDate day) {
        return ordered(trip, actor, day).stream().mapToLong(Activity::order).max().orElse(-1) + 1;
    }

    private List<Activity> ordered(long trip, long actor, LocalDate day) {
        return activities.findByTripIdAndTripOwnerIdAndActivityDayOrderByDisplayOrderAscIdAsc(trip, actor, day);
    }

    enum Direction { UP, DOWN }
    record Row(long id, ActivityForm form, boolean conflict, boolean canMoveUp, boolean canMoveDown) { }
    record Day(LocalDate date, List<Row> rows, BigDecimal total, boolean conflict) { }
}
