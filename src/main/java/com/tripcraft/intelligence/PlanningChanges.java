package com.tripcraft.intelligence;

import com.tripcraft.budget.SmartBudget;
import com.tripcraft.itinerary.ActivityService;
import com.tripcraft.optimization.RouteIQ;
import com.tripcraft.trip.TripScope;
import com.tripcraft.weather.PlanningWeather;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
class PlanningChanges {
    private final TripScope trips;
    private final SnapshotReader snapshots;
    private final ActivityService activities;
    private final SmartBudget budget;
    private final RouteIQ route;
    private final PlanningWeather weather;

    PlanningChanges(TripScope trips, SnapshotReader snapshots, ActivityService activities, SmartBudget budget,
                    RouteIQ route, PlanningWeather weather) {
        this.trips = trips;
        this.snapshots = snapshots;
        this.activities = activities;
        this.budget = budget;
        this.route = route;
        this.weather = weather;
    }

    @Transactional
    public String apply(long owner, long id, ProposalTickets.Selection selection) {
        var trip = selection.action() instanceof ProposalTickets.Budget ? trips.manage(owner, id) : trips.write(owner, id);
        var current = snapshots.snapshot(owner, trip);
        if (!current.equals(selection.snapshot())) {
            throw new OptimisticLockingFailureException("The trip has changed. Review a fresh preview.");
        }
        return switch (selection.action()) {
            case ProposalTickets.Budget request -> {
                var preview = budget.preview(current.ledger(), current.reserve(), request.assumptions());
                trip.applyBudget(preview.budget(), preview.reserve());
                yield "smart-budget";
            }
            case ProposalTickets.Route request -> {
                applyRoute(owner, id, route.preview(current, request.day()));
                yield "route-iq?day=" + request.day();
            }
            case ProposalTickets.Alternative request -> {
                applyAlternative(owner, current, request);
                yield "plan-b";
            }
        };
    }

    private void applyRoute(long owner, long trip, RouteIQ.Preview route) {
        if (!route.improved()) throw new OptimisticLockingFailureException("The route no longer improves this plan.");
        List<ActivityService.ScheduleEdit> edits = new ArrayList<>();
        for (int index = 0; index < route.original().size(); index++) {
            var original = route.original().get(index);
            var next = route.proposed().get(index);
            Long order = original.displayOrder();
            if (!next.fixed() && (original.id() != next.id() || !original.start().equals(next.start())
                    || !original.end().equals(next.end()) || original.displayOrder() != next.displayOrder())) {
                edits.add(new ActivityService.ScheduleEdit(next.id(), next.version(), next.day(), next.start(), next.end(), order, false));
            }
        }
        activities.applySchedule(owner, trip, edits);
    }

    private void applyAlternative(long owner, TripSnapshot trip, ProposalTickets.Alternative request) {
        var candidate = request.candidate();
        var before = candidate.before();
        var after = candidate.after();
        if (after != null) {
            var others = trip.stops().stream().filter(stop -> stop.id() != before.id()).toList();
            if (!ScheduleChecks.validPlacement(trip, after, others)) {
                throw new OptimisticLockingFailureException("The proposed time is no longer available.");
            }
            var signal = weather.assess(trip).get(after.day());
            if (after.category().equals("OUTDOORS") && signal != null && !signal.advisories().isEmpty()) {
                throw new IllegalArgumentException("Review the current weather advisory before moving this outdoor activity.");
            }
        }
        if (candidate.skip()) activities.applySchedule(owner, trip.id(), List.of(edit(before, true)));
        if (candidate.saved() != null) {
            activities.applyAlternative(owner, trip.id(), candidate.saved(), after.day(), after.start(), after.end());
        } else if (after != null) {
            activities.applySchedule(owner, trip.id(), List.of(edit(after, false)));
        }
    }

    private static ActivityService.ScheduleEdit edit(TripSnapshot.Stop stop, boolean skip) {
        return new ActivityService.ScheduleEdit(stop.id(), stop.version(), stop.day(), stop.start(), stop.end(), null, skip);
    }
}
