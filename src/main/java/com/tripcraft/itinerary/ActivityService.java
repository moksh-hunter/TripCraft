package com.tripcraft.itinerary;

import com.tripcraft.budget.BudgetLinks;
import com.tripcraft.notifications.TravelEvent;
import com.tripcraft.trip.Trip;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
public class ActivityService {
    private final TripScope scope;
    private final ActivityRepository activities;
    private final BudgetLinks links;
    private final ApplicationEventPublisher events;

    ActivityService(TripScope scope, ActivityRepository activities, BudgetLinks links, ApplicationEventPublisher events) {
        this.scope = scope;
        this.activities = activities;
        this.links = links;
        this.events = events;
    }

    @Transactional(readOnly = true)
    Day day(long actor, long tripId, LocalDate requested) {
        Trip trip = scope.read(actor, tripId);
        LocalDate date = requested == null ? trip.getStartDate() : requested;
        if (date.isBefore(trip.getStartDate()) || date.isAfter(trip.getEndDate())) {
            throw new IllegalArgumentException("Choose a day within this trip.");
        }
        var entries = ordered(tripId, date);
        boolean owner = trip.ownerId() == actor;
        var conflicts = new HashSet<Long>();
        var chronological = entries.stream().filter(entry -> entry.state() != Activity.State.SKIPPED)
                .sorted(java.util.Comparator.comparing(Activity::start)).toList();
        Activity latest = null;
        for (Activity activity : chronological) {
            if (latest != null && ScheduleIntervals.overlap(activity.start(), activity.end(), latest.start(), latest.end())) {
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
            if (!owner) form = form.privateNotes("");
            rows.add(new Row(activity.getId(), form, conflicts.contains(activity.getId()), i > 0, i + 1 < entries.size()));
            if (activity.state() != Activity.State.SKIPPED) {
                total = total.add(form.cost());
            }
        }
        return new Day(date, List.copyOf(rows), total, !conflicts.isEmpty());
    }

    @Transactional(readOnly = true)
    ActivityForm editForm(long actor, long trip, long id) {
        scope.requireEditor(actor, trip);
        var form = activities.requireTrip(trip, id).form();
        return scope.role(actor, trip).canManage() ? form : form.privateNotes("");
    }

    @Transactional
    void save(long actor, long tripId, Long id, ActivityForm form) {
        Trip trip = scope.write(actor, tripId);
        if (id == null) {
            var editable = trip.ownerId() == actor ? form : form.privateNotes("");
            var created = activities.save(new Activity(trip, editable, nextOrder(tripId, form.day())));
            changed(actor, tripId, "activity-add:" + created.getId());
        } else {
            Activity activity = activities.requireTrip(tripId, id);
            activity.requireVersion(form.version());
            var before = activity.form();
            long order = activity.day().equals(form.day()) ? activity.order() : nextOrder(tripId, form.day());
            activity.apply(trip, trip.ownerId() == actor ? form : form.privateNotes(before.notes()), order);
            if (!before.equals(activity.form())) changed(actor, tripId, "activity-edit:" + id + ":" + form.version());
        }
    }

    @Transactional
    LocalDate remove(long actor, long trip, long id, long version) {
        scope.manage(actor, trip);
        var activity = activities.requireTrip(trip, id);
        activity.requireVersion(version);
        links.detach(trip, id, BudgetLinks.Source.ACTIVITY);
        activities.delete(activity);
        changed(actor, trip, "activity-remove:" + id);
        return activity.day();
    }

    @Transactional
    LocalDate move(long actor, long trip, long id, long version, Direction direction) {
        scope.write(actor, trip);
        var activity = activities.requireTrip(trip, id);
        activity.requireVersion(version);
        List<Activity> entries = ordered(trip, activity.day());
        int next = entries.indexOf(activity) + (direction == Direction.UP ? -1 : 1);
        if (next >= 0 && next < entries.size()) {
            var neighbor = entries.get(next);
            long original = activity.order();
            activity.reorder(neighbor.order());
            neighbor.reorder(original);
            changed(actor, trip, "activity-order:" + id + ":" + version);
        }
        return activity.day();
    }

    private long nextOrder(long trip, LocalDate day) {
        return ordered(trip, day).stream().mapToLong(Activity::order).max().orElse(-1) + 1;
    }

    @Transactional(readOnly = true)
    public List<Suggestion> suggestions(long actor, long trip) {
        scope.read(actor, trip);
        var existing = activities.findByTripId(trip, org.springframework.data.domain.Sort.unsorted())
                .stream().map(ActivityService::suggestion).map(Suggestion::key).collect(java.util.stream.Collectors.toSet());
        return sources(actor, trip).stream().map(ActivityService::suggestion).filter(item -> !existing.contains(item.key())).toList();
    }

    @Transactional
    public void applySuggestion(long actor, long tripId, long source, LocalDate day) {
        Trip trip = scope.write(actor, tripId);
        var choice = suggestionSource(actor, tripId, source);
        addSuggestion(trip, choice.form(), day, choice.start(), choice.end());
        changed(actor, tripId, "activity-suggestion:" + UUID.randomUUID());
    }

    @Transactional
    public void applyAlternative(long actor, long tripId, Suggestion expected, LocalDate date,
                                 java.time.LocalTime start, java.time.LocalTime end) {
        Trip trip = scope.write(actor, tripId);
        var choice = suggestionSource(actor, tripId, expected.id());
        if (!suggestion(choice).equals(expected)) {
            throw new org.springframework.dao.OptimisticLockingFailureException("The saved alternative has changed.");
        }
        addSuggestion(trip, choice.form(), date, start, end);
        changed(actor, tripId, "activity-alternative:" + UUID.randomUUID());
    }

    private Activity suggestionSource(long actor, long trip, long source) {
        return sources(actor, trip).stream().filter(entry -> entry.getId() == source).findFirst()
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
    }

    private void addSuggestion(Trip trip, ActivityForm form, LocalDate day,
                               java.time.LocalTime start, java.time.LocalTime end) {
        long tripId = trip.getId();
        if (activities.duplicateSuggestions(tripId, form.title(), form.category(), form.location()) > 0) {
            throw new IllegalArgumentException("This activity is already in the itinerary.");
        }
        var draft = new ActivityForm(form.title(), day, start, end, form.category(), form.location(),
                "", form.priority(), Activity.State.PLANNED, form.cost(), null);
        activities.save(new Activity(trip, draft, nextOrder(tripId, day)));
    }

    private List<Activity> sources(long actor, long trip) {
        return activities.suggestionSources(actor, trip, Activity.State.SKIPPED, org.springframework.data.domain.PageRequest.of(0, 150));
    }

    private static Suggestion suggestion(Activity entry) {
        var form = entry.form();
        return new Suggestion(entry.getId(), form.title(), form.category().name(), form.location(), form.start(),
                form.end(), form.priority().name(), form.cost());
    }

    public record Suggestion(long id, String title, String category, String location, java.time.LocalTime start,
                             java.time.LocalTime end, String priority, BigDecimal cost) {
        public String key() {
            return String.join("\n", title, category, location).toLowerCase(java.util.Locale.ROOT);
        }
    }

    @Transactional
    public void lockRoute(long actor, long tripId, long id, long version, boolean locked) {
        scope.write(actor, tripId);
        var entry = activities.requireTrip(tripId, id);
        entry.requireVersion(version);
        entry.lockRoute(locked);
    }

    @Transactional
    public void applySchedule(long actor, long tripId, List<ScheduleEdit> edits) {
        var trip = scope.write(actor, tripId);
        for (var edit : edits) {
            var entry = activities.requireTrip(tripId, edit.id());
            entry.requireVersion(edit.version());
            if (entry.state() != Activity.State.PLANNED || entry.routeLocked()) {
                throw new IllegalArgumentException("This activity is locked or already resolved.");
            }
            var form = entry.form();
            var status = edit.skip() ? Activity.State.SKIPPED : form.state();
            long order = edit.order() != null ? edit.order()
                    : entry.day().equals(edit.day()) ? entry.order() : nextOrder(tripId, edit.day());
            entry.apply(trip, new ActivityForm(form.title(), edit.day(), edit.start(), edit.end(), form.category(),
                    form.location(), form.notes(), form.priority(), status, form.cost(), entry.getVersion()), order);
        }
        if (!edits.isEmpty()) changed(actor, tripId, "activity-schedule:" + UUID.randomUUID());
    }

    public record ScheduleEdit(long id, long version, LocalDate day, java.time.LocalTime start, java.time.LocalTime end,
                               Long order, boolean skip) { }

    private void changed(long actor, long trip, String key) {
        events.publishEvent(new TravelEvent(TravelEvent.Kind.ITINERARY_CHANGED, key, trip, actor, null));
    }

    private List<Activity> ordered(long trip, LocalDate day) {
        return activities.findByTripIdAndActivityDayOrderByDisplayOrderAscIdAsc(trip, day);
    }

    enum Direction { UP, DOWN }
    record Row(long id, ActivityForm form, boolean conflict, boolean canMoveUp, boolean canMoveDown) { }
    record Day(LocalDate date, List<Row> rows, BigDecimal total, boolean conflict) { }
}
