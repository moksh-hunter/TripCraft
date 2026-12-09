package com.tripcraft.replanning;

import com.tripcraft.budget.SmartBudget;
import com.tripcraft.intelligence.Intelligence;
import com.tripcraft.intelligence.ScheduleChecks;
import com.tripcraft.intelligence.TripSnapshot;
import com.tripcraft.itinerary.ActivityService;
import com.tripcraft.optimization.RouteIQ;
import com.tripcraft.personalization.TravelDna;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class PlanB {
    public enum Issue {
        DETECTED("Use detected conflicts"), WEATHER("Cached weather advisory"), BUDGET("Budget overrun"),
        CANCELLATION("Report an activity cancellation"), TRANSPORT_DELAY("Report a transportation delay"),
        SCHEDULING("Scheduling conflict"), MISSED("Report a missed or skipped activity"),
        UNAVAILABLE("Report an unavailable activity");

        private final String label;
        Issue(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    public record Report(Issue issue, Long activity, Integer delayMinutes) { }
    public record Candidate(String title, String explanation, TripSnapshot.Stop before, TripSnapshot.Stop after,
                            ActivityService.Suggestion saved, boolean skip, BigDecimal estimatedChange,
                            BigDecimal plannedHeadroom, Integer readiness, int coverage, Double straightLineChange,
                            long conflicts, boolean matchesInterests, int rank) { }
    public record Preview(Issue issue, String source, TripSnapshot.Stop activity, List<Candidate> alternatives, String guidance) { }

    private final Intelligence intelligence;
    private final RouteIQ route;
    private final SmartBudget budget;

    public PlanB(Intelligence intelligence, RouteIQ route, SmartBudget budget) {
        this.intelligence = intelligence;
        this.route = route;
        this.budget = budget;
    }

    public Preview preview(TripSnapshot trip, Map<LocalDate, Intelligence.WeatherSignal> weather,
                           List<TravelDna.Recommendation> saved, Report report) {
        Issue issue = report.issue() == null ? Issue.DETECTED : report.issue();
        if (!trip.bounded()) return empty(issue, "Planning data", null, "This trip exceeds the safe record limit. Review its current plan.");
        var assessment = intelligence.assess(trip, weather);
        if (issue == Issue.DETECTED) issue = detected(assessment, trip);
        if (issue == Issue.DETECTED) return empty(issue, "Saved plan", null, "No supported disruption was detected. You can report one.");
        int delay = report.delayMinutes() == null ? 0 : report.delayMinutes();
        if (delay < 0 || delay > 480) throw new IllegalArgumentException("Use a delay from 0 through 480 minutes.");
        var target = select(trip, assessment, issue, report.activity());
        String source = switch (issue) {
            case WEATHER -> "Cached forecast";
            case CANCELLATION, TRANSPORT_DELAY, UNAVAILABLE -> "Traveler report";
            case MISSED -> report.activity() == null ? "Saved itinerary state" : "Traveler report";
            default -> "Saved trip";
        };
        if (target == null) return empty(issue, source, null, issue == Issue.BUDGET
                ? "Compare assumptions in SmartBudget. The saved plan has no unlocked low-priority activity to skip."
                : "Choose an affected activity, or check the relevant saved information before replanning.");
        if (issue == Issue.WEATHER) {
            var evidence = weather.get(target.day());
            if (!target.active() || !target.category().equals("OUTDOORS") || evidence == null || evidence.advisories().isEmpty()) {
                return empty(issue, "Forecast evidence unavailable", target,
                        "No fresh cached advisory applies to this outdoor activity. Check the forecast before replanning.");
            }
        }
        if (target.locked() || target.state().equals("COMPLETED")) return empty(issue, source, target,
                "This activity is fixed or completed. Review it in the itinerary before making changes.");
        List<Candidate> choices = new ArrayList<>();
        boolean canMove = target.active() && switch (issue) {
            case WEATHER, TRANSPORT_DELAY, SCHEDULING, MISSED -> true;
            default -> false;
        };
        if (canMove) {
            var placement = place(trip, target, issue, delay, weather);
            if (placement != null) {
                choices.add(evaluate(trip, weather, target, placement, null, false, "Reschedule " + target.title(),
                        "Keeps the activity and its duration. Review local travel time and any unconfirmed conditions."));
            }
        }
        if (issue != Issue.BUDGET) {
            for (var savedChoice : saved) {
                var alternative = savedChoice.activity();
                var slot = new TripSnapshot.Stop(-alternative.id(), 0, target.day(), target.start(), target.end(), alternative.title(),
                        "PLANNED", alternative.category(), alternative.priority(), false, target.displayOrder(), null, alternative.cost());
                Duration duration = Duration.between(alternative.start(), alternative.end());
                var available = trip.stops().stream().filter(stop -> stop.id() != target.id()).toList();
                LocalTime end = slot.start().plus(duration);
                slot = slot.scheduled(slot.day(), slot.start(), end);
                boolean badWeather = issue == Issue.WEATHER && slot.category().equals("OUTDOORS");
                if (!badWeather && ScheduleChecks.validPlacement(trip, slot, available)) {
                    choices.add(evaluate(trip, weather, target, slot, alternative, target.active(), "Add saved alternative " + alternative.title(),
                            "Uses a previous activity from your own trips. " + String.join(". ", savedChoice.reasons())
                                    + ". Confirm its opening hours and availability."));
                    break;
                }
            }
        }
        if (target.active() && (target.priority().equals("LOW") || issue == Issue.CANCELLATION || issue == Issue.UNAVAILABLE)) {
            choices.add(evaluate(trip, weather, target, null, null, true, "Skip " + target.title(),
                    "Keeps the original activity and payment history. Its estimate no longer contributes to the planned total."));
        }
        choices.sort(Comparator.comparingInt(Candidate::rank).reversed().thenComparing(Candidate::title));
        String guidance = choices.isEmpty() ? "No supported alternative fits the evidence. Review the affected itinerary or budget manually."
                : "Review the impact before choosing one change. Historical payments stay in the ledger.";
        return new Preview(issue, source, target, List.copyOf(choices), guidance);
    }

    private static Preview empty(Issue issue, String source, TripSnapshot.Stop target, String text) {
        return new Preview(issue, source, target, List.of(), text);
    }

    public static Issue detected(Intelligence.Assessment assessment, TripSnapshot trip) {
        if (has(assessment, "journey-conflict", Intelligence.Status.CONFLICT)
                || has(assessment, "activity-overlap", Intelligence.Status.CONFLICT)) return Issue.SCHEDULING;
        if (has(assessment, "outdoor-weather", Intelligence.Status.WARNING)) return Issue.WEATHER;
        if (has(assessment, "actual-budget", Intelligence.Status.CONFLICT)
                || has(assessment, "planned-budget", Intelligence.Status.CONFLICT)) return Issue.BUDGET;
        return trip.stops().stream().anyMatch(stop -> !stop.active()) ? Issue.MISSED : Issue.DETECTED;
    }

    private static boolean has(Intelligence.Assessment assessment, String rule, Intelligence.Status status) {
        return assessment.findings().stream().anyMatch(finding -> finding.id().equals(rule) && finding.status() == status);
    }

    private static TripSnapshot.Stop select(TripSnapshot trip, Intelligence.Assessment assessment, Issue issue, Long chosen) {
        if (chosen != null) return trip.stops().stream().filter(stop -> stop.id() == chosen).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Choose an activity from this trip."));
        if (issue == Issue.BUDGET) {
            return trip.stops().stream().filter(stop -> !stop.fixed() && stop.priority().equals("LOW") && stop.cost().signum() > 0)
                    .max(Comparator.comparing(TripSnapshot.Stop::cost).thenComparing(TripSnapshot.Stop::id)).orElse(null);
        }
        if (issue == Issue.MISSED) return trip.stops().stream().filter(stop -> !stop.active()).findFirst().orElse(null);
        if (issue == Issue.SCHEDULING && has(assessment, "journey-conflict", Intelligence.Status.CONFLICT)) {
            var conflict = trip.stops().stream().filter(stop -> stop.active() && !stop.fixed()
                    && trip.journeys().stream().anyMatch(journey -> ScheduleChecks.overlaps(stop, journey, trip))).findFirst();
            if (conflict.isPresent()) return conflict.get();
        }
        String rule = issue == Issue.WEATHER ? "outdoor-weather" : "activity-overlap";
        return assessment.findings().stream().filter(finding -> finding.id().equals(rule)
                        && (finding.status() == Intelligence.Status.CONFLICT || finding.status() == Intelligence.Status.WARNING))
                .findFirst().flatMap(finding -> trip.stops().stream().filter(stop -> finding.record() != null && stop.id() == finding.record()).findFirst())
                .orElse(null);
    }

    private static TripSnapshot.Stop place(TripSnapshot trip, TripSnapshot.Stop before, Issue issue, int delay,
                                           Map<LocalDate, Intelligence.WeatherSignal> weather) {
        int minute = before.start().getHour() * 60 + before.start().getMinute();
        for (int offset = issue == Issue.WEATHER ? 1 : 0; offset <= 3; offset++) {
            LocalDate date = before.day().plusDays(offset);
            if (date.isAfter(trip.end())) break;
            if (issue == Issue.WEATHER && weather.containsKey(date) && !weather.get(date).advisories().isEmpty()) continue;
            int earliest = offset == 0 ? minute + Math.max(15, delay) : minute;
            for (int start = earliest; start + before.duration().toMinutes() < 1440 && start <= earliest + 360; start += 15) {
                LocalTime time = LocalTime.ofSecondOfDay(start * 60L);
                var candidate = before.scheduled(date, time, time.plus(before.duration()));
                if (ScheduleChecks.validPlacement(trip, candidate, trip.stops())) return candidate;
            }
        }
        return null;
    }

    private Candidate evaluate(TripSnapshot trip, Map<LocalDate, Intelligence.WeatherSignal> weather,
                               TripSnapshot.Stop before, TripSnapshot.Stop after, ActivityService.Suggestion source,
                               boolean skip, String title, String explanation) {
        List<TripSnapshot.Stop> next = new ArrayList<>(trip.stops());
        next.removeIf(stop -> stop.id() == before.id());
        if (after != null) next.add(after);
        var simulated = new TripSnapshot(trip.id(), trip.version(), trip.zone(), trip.start(), trip.end(), trip.currency(),
                trip.reserve(), trip.destination(), next, trip.stays(), trip.journeys(), trip.ledger(), trip.interests(), trip.bounded());
        var projected = intelligence.assess(simulated, weather);
        BigDecimal savedEstimate = skip ? before.cost() : BigDecimal.ZERO;
        BigDecimal difference = (source == null ? BigDecimal.ZERO : source.cost()).subtract(savedEstimate);
        BigDecimal headroom = trip.ledger().totals().headroom().subtract(difference);
        long conflicts = projected.findings().stream().filter(finding -> finding.status() == Intelligence.Status.CONFLICT
                && !finding.id().equals("planned-budget")).count();
        if (headroom.signum() < 0) conflicts++;
        boolean match = after != null && trip.interests().contains(after.category());
        int financial = budget.baseline(trip.ledger(), trip.reserve()).shortfall().signum() > 0 && difference.signum() < 0 ? 3 : 0;
        double change = 0;
        boolean routeKnown = true;
        var affected = new java.util.LinkedHashSet<LocalDate>();
        affected.add(before.day());
        if (after != null) affected.add(after.day());
        for (var day : affected) {
            Double original = route.preview(trip, day).originalKm();
            Double proposed = route.preview(simulated, day).originalKm();
            if (original == null || proposed == null) routeKnown = false;
            else change += proposed - original;
        }
        int rank = 30 - (int) conflicts * 5 + (match ? 3 : 0) + financial + (!skip && source == null ? 2 : 0)
                + (routeKnown && change < -.005 ? 1 : 0);
        return new Candidate(title, explanation, before, after, source, skip, difference, headroom,
                !skip && source == null ? projected.readiness() : null, projected.coverage(), routeKnown ? change : null,
                conflicts, match, rank);
    }
}
