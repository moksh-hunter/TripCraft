package com.tripcraft.intelligence;

import com.tripcraft.budget.SmartBudget;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

@Component
public class Intelligence {
    public enum Status { PASS, WARNING, CONFLICT, UNKNOWN, NOT_APPLICABLE }
    public enum Severity { INFO, CAUTION, CRITICAL }
    public enum Dimension {
        SCHEDULE(30, "Schedule"), BUDGET(25, "Budget"), LOGISTICS(20, "Logistics"),
        GEOGRAPHY(10, "Geography"), PREPARATION(15, "Preparation");

        private final int weight;
        private final String label;
        Dimension(int weight, String label) { this.weight = weight; this.label = label; }
        public String getLabel() { return label; }
    }

    public record Finding(String id, Dimension dimension, Severity severity, Status status, LocalDate day,
                          Long record, String explanation, String recommendation, String target, int weight) { }
    public record Rating(Dimension dimension, Integer readiness, int coverage) { }
    public record Assessment(Integer readiness, int coverage, List<Rating> dimensions, List<Finding> findings) { }
    public record WeatherSignal(boolean complete, List<String> advisories) {
        public WeatherSignal { advisories = List.copyOf(advisories); }
    }

    private record Input(TripSnapshot trip, Map<LocalDate, List<TripSnapshot.Stop>> days, Map<LocalDate, WeatherSignal> weather) { }
    private record Result(Status status, LocalDate day, Long record, String explanation) { }
    @FunctionalInterface private interface Strategy { Result evaluate(Input input); }
    private record Rule(String id, Dimension dimension, int weight, String action, String target, Strategy strategy) { }

    private final List<Rule> rules;

    public Intelligence(SmartBudget budget) {
        rules = List.of(
                new Rule("activity-overlap", Dimension.SCHEDULE, 5, "Review overlapping activities in the itinerary.", "itinerary", Intelligence::overlap),
                new Rule("travel-buffer", Dimension.SCHEDULE, 3, "Allow more time between locations or confirm local transport.", "map", Intelligence::buffer),
                new Rule("daily-workload", Dimension.SCHEDULE, 2, "Spread activities over more days.", "itinerary", Intelligence::workload),
                new Rule("recovery-breaks", Dimension.SCHEDULE, 2, "Leave at least 30 minutes after a long activity block.", "itinerary", Intelligence::breaks),
                new Rule("stay-coverage", Dimension.LOGISTICS, 4, "Add accommodation for uncovered overnight dates.", "accommodation", Intelligence::coverage),
                new Rule("stay-timing", Dimension.LOGISTICS, 2, "Review the stay’s arrival and departure times.", "accommodation", Intelligence::stayTiming),
                new Rule("journey-conflict", Dimension.LOGISTICS, 4, "Move the conflicting activity or review the journey.", "transportation", Intelligence::journeys),
                new Rule("location-completeness", Dimension.GEOGRAPHY, 4, "Add coordinates in Map Explorer.", "map", Intelligence::coordinates),
                new Rule("planned-budget", Dimension.BUDGET, 4, "Compare lower-cost assumptions in SmartBudget.", "smart-budget",
                        input -> compare(input.trip.ledger().totals().headroom(), "Planned costs", input.trip)),
                new Rule("actual-budget", Dimension.BUDGET, 5, "Review recorded spending and the plan in SmartBudget.", "smart-budget",
                        input -> compare(input.trip.ledger().totals().remaining(), "Recorded spending", input.trip)),
                new Rule("emergency-reserve", Dimension.BUDGET, 2, "Review spending after your reserve in SmartBudget.", "smart-budget",
                        input -> reserve(input.trip, budget)),
                new Rule("outdoor-weather", Dimension.PREPARATION, 4, "Check the forecast for the affected day and review outdoor plans.", "weather", Intelligence::weather),
                new Rule("preference-fit", Dimension.PREPARATION, 2, "Review the activity mix alongside your Travel DNA choices.", "recommendations", Intelligence::preferences),
                new Rule("planning-data", Dimension.PREPARATION, 3, "Add itinerary activities and fill in their locations.", "itinerary", Intelligence::preparation),
                new Rule("opening-hours", Dimension.PREPARATION, 1, "Check opening hours directly before travel.", "itinerary", Intelligence::hours));
    }

    public Assessment assess(TripSnapshot trip, Map<LocalDate, WeatherSignal> weather) {
        var days = new TreeMap<LocalDate, List<TripSnapshot.Stop>>();
        trip.stops().stream().filter(TripSnapshot.Stop::active).map(TripSnapshot.Stop::day).distinct()
                .forEach(day -> days.put(day, trip.day(day)));
        Input input = new Input(trip, days, weather);
        List<Finding> findings = new ArrayList<>();
        for (Rule rule : rules) {
            boolean budgetOnly = rule.dimension == Dimension.BUDGET;
            var result = trip.bounded() || budgetOnly ? rule.strategy.evaluate(input)
                    : value(Status.UNKNOWN, "This trip exceeds the bounded planning record limit.");
            var severity = switch (result.status) {
                case CONFLICT -> Severity.CRITICAL;
                case WARNING -> Severity.CAUTION;
                default -> Severity.INFO;
            };
            findings.add(new Finding(rule.id, rule.dimension, severity, result.status, result.day, result.record,
                    result.explanation, rule.action, rule.target, rule.weight));
        }
        return score(List.copyOf(findings));
    }

    static Assessment score(List<Finding> findings) {
        var all = new EnumMap<Dimension, Integer>(Dimension.class);
        var measured = new EnumMap<Dimension, Integer>(Dimension.class);
        var earned = new EnumMap<Dimension, Integer>(Dimension.class);
        for (Finding item : findings) {
            if (item.status == Status.NOT_APPLICABLE) continue;
            all.merge(item.dimension, item.weight, Integer::sum);
            if (item.status != Status.UNKNOWN) {
                measured.merge(item.dimension, item.weight, Integer::sum);
                earned.merge(item.dimension, item.weight * switch (item.status) {
                    case PASS -> 2;
                    case WARNING -> 1;
                    default -> 0;
                }, Integer::sum);
            }
        }
        int dimensionWeight = 0;
        double coverage = 0;
        double observedWeight = 0;
        double points = 0;
        List<Rating> dimensions = new ArrayList<>();
        for (var dimension : Dimension.values()) {
            int available = all.getOrDefault(dimension, 0);
            if (available == 0) continue;
            int observed = measured.getOrDefault(dimension, 0);
            double fraction = (double) observed / available;
            dimensionWeight += dimension.weight;
            coverage += dimension.weight * fraction;
            Integer rating = null;
            if (observed > 0) {
                double condition = earned.getOrDefault(dimension, 0) / (2.0 * observed);
                points += dimension.weight * fraction * condition;
                observedWeight += dimension.weight * fraction;
                rating = percent(condition);
            }
            dimensions.add(new Rating(dimension, rating, percent(fraction)));
        }
        double coverageRatio = dimensionWeight == 0 ? 0 : coverage / dimensionWeight;
        Integer readiness = coverageRatio >= .80 && observedWeight > 0 ? percent(points / observedWeight) : null;
        if (readiness != null && readiness == 100 && coverageRatio < 1) readiness = 99;
        return new Assessment(readiness, percent(coverageRatio), List.copyOf(dimensions), findings);
    }

    private static int percent(double fraction) { return (int) Math.round(fraction * 100); }

    private static Result overlap(Input input) {
        if (input.days.isEmpty()) return value(Status.UNKNOWN, "There are no active activities to assess.");
        for (var stops : input.days.values()) {
            for (int index = 1; index < stops.size(); index++) {
                var previous = stops.get(index - 1);
                var next = stops.get(index);
                if (ScheduleChecks.overlaps(previous, next)) return at(Status.CONFLICT, next, previous.title() + " overlaps " + next.title() + ".");
            }
        }
        return value(Status.PASS, "No scheduled activity overlaps were found.");
    }

    private static Result buffer(Input input) {
        TripSnapshot.Stop missing = null;
        boolean applicable = false;
        for (var stops : input.days.values()) {
            for (int index = 1; index < stops.size(); index++) {
                var from = stops.get(index - 1);
                var next = stops.get(index);
                applicable = true;
                if (from.point() == null || next.point() == null) {
                    missing = next;
                    continue;
                }
                double km = from.point().kilometersTo(next.point());
                long reference = Math.max(15, (long) Math.ceil(15 * km));
                long gap = Duration.between(from.end(), next.start()).toMinutes();
                if (gap >= 0 && gap < reference) {
                    return at(Status.WARNING, next, "A " + gap + "-minute gap is below the " + reference
                            + "-minute walking planning reference. Check local transport.");
                }
            }
        }
        if (missing != null) return at(Status.UNKNOWN, missing, "Coordinates are missing for at least one activity transfer.");
        return value(applicable ? Status.PASS : Status.NOT_APPLICABLE,
                applicable ? "Known transfers meet the walking planning reference." : "No consecutive activities to compare.");
    }

    private static Result workload(Input input) {
        for (var entry : input.days.entrySet()) {
            long minutes = entry.getValue().stream().mapToLong(stop -> stop.duration().toMinutes()).sum();
            if (minutes > 480) return new Result(Status.WARNING, entry.getKey(), null, "The day contains " + minutes + " scheduled minutes.");
        }
        return value(input.days.isEmpty() ? Status.NOT_APPLICABLE : Status.PASS, "No scheduled day exceeds eight hours of activities.");
    }

    private static Result breaks(Input input) {
        for (var stops : input.days.values()) {
            LocalTime beginning = null;
            LocalTime end = null;
            for (var stop : stops) {
                if (beginning == null || Duration.between(end, stop.start()).toMinutes() >= 30) beginning = stop.start();
                if (end == null || stop.end().isAfter(end)) end = stop.end();
                if (Duration.between(beginning, end).toMinutes() > 240) return at(Status.WARNING, stop, "The activity block exceeds four hours without a 30-minute break.");
            }
        }
        return value(input.days.isEmpty() ? Status.NOT_APPLICABLE : Status.PASS, "No extended activity block needs a break.");
    }

    private static Result coverage(Input input) {
        LocalDate needed = input.trip.start();
        if (needed.equals(input.trip.end())) return value(Status.NOT_APPLICABLE, "The trip has no overnight dates.");
        for (var stay : input.trip.stays()) {
            if (stay.in().isAfter(needed)) break;
            if (stay.out().isAfter(needed)) needed = stay.out();
            if (!needed.isBefore(input.trip.end())) return value(Status.PASS, "Every required overnight date has a saved stay.");
        }
        return new Result(Status.WARNING, needed, null, "No saved stay covers the night starting " + needed + ".");
    }

    private static Result stayTiming(Input input) {
        if (input.trip.stays().isEmpty()) return value(Status.NOT_APPLICABLE, "No stays are scheduled.");
        boolean unknown = false;
        for (var stay : input.trip.stays()) {
            unknown |= stay.inTime() == null || stay.outTime() == null;
            for (var date : Set.of(stay.in(), stay.out())) {
                LocalTime time = date.equals(stay.in()) ? stay.inTime() : stay.outTime();
                if (time == null) continue;
                for (var stop : input.days.getOrDefault(date, List.of())) {
                    if (!time.isBefore(stop.start()) && time.isBefore(stop.end())) {
                        return new Result(Status.WARNING, date, stay.id(), stay.title() + " check-in or checkout falls during " + stop.title() + ".");
                    }
                }
            }
        }
        return unknown ? value(Status.UNKNOWN, "Some stays do not have check-in or checkout times.")
                : value(Status.PASS, "Saved stay times do not overlap a scheduled activity.");
    }

    private static Result journeys(Input input) {
        if (input.trip.journeys().isEmpty()) return value(Status.NOT_APPLICABLE, "No journeys are scheduled.");
        TripSnapshot.Journey previous = null;
        boolean unknown = false;
        for (var journey : input.trip.journeys()) {
            LocalDate day = journey.departure().atOffset(java.time.ZoneOffset.UTC).atZoneSameInstant(input.trip.zone()).toLocalDate();
            if (previous != null && journey.departure().isBefore(previous.arrival())) {
                return new Result(Status.CONFLICT, day, journey.id(), "Two saved journeys overlap.");
            }
            previous = journey;
            for (var stops : input.days.values()) {
                for (var stop : stops) {
                    try {
                        if (ScheduleChecks.overlaps(stop, journey, input.trip))
                            return new Result(Status.CONFLICT, stop.day(), journey.id(), stop.title() + " overlaps " + journey.label() + ".");
                    } catch (IllegalArgumentException invalid) {
                        unknown = true;
                    }
                }
            }
        }
        return unknown ? value(Status.UNKNOWN, "At least one activity time could not be converted to the trip timeline.")
                : value(Status.PASS, "Saved journeys do not conflict with activities or each other.");
    }

    private static Result coordinates(Input input) {
        if (input.days.isEmpty()) return value(Status.UNKNOWN, "No itinerary locations can be checked.");
        for (var stops : input.days.values()) {
            for (var stop : stops) if (stop.point() == null) return at(Status.UNKNOWN, stop, "At least one itinerary activity lacks map coordinates.");
        }
        return value(Status.PASS, "All active activities have saved coordinates.");
    }

    private static Result compare(BigDecimal balance, String label, TripSnapshot trip) {
        if (balance.signum() < 0) return value(Status.CONFLICT, label + " exceed the budget by "
                + trip.currency() + " " + balance.abs().setScale(2).toPlainString() + ".");
        return value(Status.PASS, label + " fit within the current budget.");
    }

    private static Result reserve(TripSnapshot trip, SmartBudget budget) {
        if (trip.reserve().signum() == 0) return value(Status.NOT_APPLICABLE, "No emergency reserve is configured.");
        return budget.baseline(trip.ledger(), trip.reserve()).discretionary().signum() < 0
                ? value(Status.WARNING, "Projected spending would use part or all of the emergency reserve.")
                : value(Status.PASS, "The forecast fits within the budget after the reserve allocation.");
    }

    private static Result weather(Input input) {
        TripSnapshot.Stop unknown = null;
        boolean outdoors = false;
        for (var stops : input.days.values()) {
            for (var stop : stops) {
                if (!stop.category().equals("OUTDOORS")) continue;
                outdoors = true;
                var weather = input.weather.get(stop.day());
                if (weather != null && !weather.advisories.isEmpty()) return at(Status.WARNING, stop, String.join(" ", weather.advisories));
                if (weather == null || !weather.complete) unknown = stop;
            }
        }
        if (unknown != null) return at(Status.UNKNOWN, unknown, "No fresh, complete destination forecast is available for an outdoor day.");
        return value(outdoors ? Status.PASS : Status.NOT_APPLICABLE,
                outdoors ? "Fresh cached forecasts triggered no outdoor planning advisory." : "No outdoor activities are scheduled.");
    }

    private static Result preferences(Input input) {
        if (input.trip.interests().isEmpty() || input.days.isEmpty())
            return value(Status.NOT_APPLICABLE, "Choose activity interests and add activities to compare them.");
        boolean match = input.days.values().stream().flatMap(List::stream).anyMatch(stop -> input.trip.interests().contains(stop.category()));
        return value(match ? Status.PASS : Status.WARNING,
                match ? "At least one scheduled activity matches your selected interests." : "No scheduled activity matches your selected categories.");
    }

    private static Result preparation(Input input) {
        return input.days.isEmpty() ? value(Status.UNKNOWN, "The itinerary is empty.")
                : value(Status.PASS, "The trip has scheduled activities and a destination.");
    }

    private static Result hours(Input input) {
        return value(input.days.isEmpty() ? Status.NOT_APPLICABLE : Status.UNKNOWN, "Opening hours require independent confirmation.");
    }

    private static Result value(Status status, String text) { return new Result(status, null, null, text); }

    private static Result at(Status status, TripSnapshot.Stop stop, String text) {
        return new Result(status, stop.day(), stop.id(), text);
    }
}
