package com.tripcraft.optimization;

import com.tripcraft.intelligence.ScheduleChecks;
import com.tripcraft.intelligence.TripSnapshot;
import com.tripcraft.map.Coordinates;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class RouteIQ {
    private static final int MAX_STOPS = 20;
    private static final int MAX_PASSES = 20;
    private static final long MIN_GAP = 0;
    private static final double MIN_GAIN = .005;

    public record Preview(LocalDate day, List<TripSnapshot.Stop> original, List<TripSnapshot.Stop> proposed,
                          Double originalKm, Double proposedKm, double savingsKm, double savingsPercent,
                          boolean improved, String explanation) { }

    public Preview preview(TripSnapshot trip, LocalDate day) {
        if (day == null || day.isBefore(trip.start()) || day.isAfter(trip.end())) {
            throw new IllegalArgumentException("Choose a day within the trip.");
        }
        List<TripSnapshot.Stop> original = trip.day(day);
        if (!trip.bounded() || original.size() > MAX_STOPS) return unchanged(day, original, null, "RouteIQ supports up to 20 active activities on a bounded day.");
        if (original.size() < 2) return unchanged(day, original, null, "Two active activities are needed for comparison.");
        if (original.stream().anyMatch(stop -> stop.point() == null)) {
            return unchanged(day, original, null, "Add missing coordinates in Map Explorer. Every active activity remains in the itinerary.");
        }
        if (new HashSet<>(original.stream().map(TripSnapshot.Stop::id).toList()).size() != original.size()) {
            return unchanged(day, original, null, "Repeated activity identifiers prevent a reliable proposal.");
        }
        var matrix = new Matrix(original, trip.destination());
        double baseline = distance(original, matrix, 0, 0);
        if (!valid(trip, original)) return unchanged(day, original, baseline, "Resolve overlapping activities or transportation conflicts first.");
        for (int index = 1; index < original.size(); index++) {
            if (original.get(index - 1).displayOrder() >= original.get(index).displayOrder()) {
                return unchanged(day, original, baseline, "Put the original itinerary in chronological display order before optimizing.");
            }
        }
        List<TripSnapshot.Stop> proposed = new ArrayList<>(original);
        for (int first = 0; first < original.size();) {
            if (original.get(first).fixed()) {
                first++;
                continue;
            }
            int after = first + 1;
            while (after < original.size() && !original.get(after).fixed()) after++;
            if (after - first >= 2) {
                long anchorIn = first == 0 ? 0 : original.get(first - 1).id();
                long anchorOut = after == original.size() ? 0 : original.get(after).id();
                var section = original.subList(first, after);
                var optimized = improve(section, matrix, anchorIn, anchorOut, trip);
                var scheduled = schedule(section, optimized);
                var candidate = new ArrayList<>(proposed);
                for (int offset = 0; offset < scheduled.size(); offset++) candidate.set(first + offset, scheduled.get(offset));
                if (valid(trip, candidate) && distance(candidate, matrix, 0, 0) < distance(proposed, matrix, 0, 0)) {
                    proposed = candidate;
                }
            }
            first = after;
        }
        double result = distance(proposed, matrix, 0, 0);
        double savings = baseline - result;
        if (savings < MIN_GAIN) {
            return unchanged(day, original, baseline, "No shorter feasible ordering was found with the current locations and fixed activities.");
        }
        return new Preview(day, original, List.copyOf(proposed), baseline, result, savings, savings / baseline * 100, true,
                "This proposal shortens the straight-line sequence. Check actual travel times before departure.");
    }

    private static List<TripSnapshot.Stop> improve(List<TripSnapshot.Stop> original, Matrix matrix, long start,
                                                   long end, TripSnapshot trip) {
        var remaining = new ArrayList<>(original);
        var ordered = new ArrayList<TripSnapshot.Stop>();
        long anchor = start;
        while (!remaining.isEmpty()) {
            long from = anchor;
            var next = remaining.stream().min(Comparator.<TripSnapshot.Stop>comparingDouble(stop -> matrix.get(from, stop.id()))
                    .thenComparing(stop -> !stop.priority().equals("HIGH"))
                    .thenComparing(stop -> !trip.interests().contains(stop.category())).thenComparingLong(TripSnapshot.Stop::id))
                    .orElseThrow();
            ordered.add(next);
            remaining.remove(next);
            anchor = next.id();
        }
        var best = distance(ordered, matrix, start, end) < distance(original, matrix, start, end)
                ? ordered : new ArrayList<>(original);
        double cost = distance(best, matrix, start, end);
        for (int pass = 0; pass < MAX_PASSES; pass++) {
            double nextCost = cost;
            int fromIndex = -1;
            int toIndex = -1;
            for (int left = 0; left < best.size() - 1; left++) {
                for (int right = left + 1; right < best.size(); right++) {
                    long before = left == 0 ? start : best.get(left - 1).id();
                    long first = best.get(left).id();
                    long last = best.get(right).id();
                    long after = right == best.size() - 1 ? end : best.get(right + 1).id();
                    double candidate = cost - matrix.get(before, first) - matrix.get(last, after)
                            + matrix.get(before, last) + matrix.get(first, after);
                    if (candidate < nextCost - 1e-9) {
                        nextCost = candidate;
                        fromIndex = left;
                        toIndex = right;
                    }
                }
            }
            if (fromIndex < 0) break;
            Collections.reverse(best.subList(fromIndex, toIndex + 1));
            cost = nextCost;
        }
        return best;
    }

    private static List<TripSnapshot.Stop> schedule(List<TripSnapshot.Stop> original, List<TripSnapshot.Stop> ordered) {
        List<TripSnapshot.Stop> timed = new ArrayList<>();
        LocalTime start = original.getFirst().start();
        for (int index = 0; index < ordered.size(); index++) {
            var stop = ordered.get(index);
            LocalTime end = start.plus(stop.duration());
            timed.add(stop.scheduled(stop.day(), start, end));
            if (index + 1 < ordered.size()) {
                long gap = Duration.between(original.get(index).end(), original.get(index + 1).start()).toMinutes();
                start = end.plusMinutes(Math.max(MIN_GAP, gap));
            }
        }
        return timed;
    }

    private static boolean valid(TripSnapshot trip, List<TripSnapshot.Stop> day) {
        return day.stream().allMatch(stop -> ScheduleChecks.validPlacement(trip, stop, day));
    }

    private static double distance(List<TripSnapshot.Stop> stops, Matrix matrix, long start, long end) {
        double km = 0;
        long previous = start;
        for (var stop : stops) {
            km += matrix.get(previous, stop.id());
            previous = stop.id();
        }
        return km + matrix.get(previous, end);
    }

    private static Preview unchanged(LocalDate day, List<TripSnapshot.Stop> original, Double km, String explanation) {
        return new Preview(day, original, original, km, km, 0, 0, false, explanation);
    }

    static final class Matrix {
        private final Map<Long, Integer> indexes = new HashMap<>();
        private final double[][] values;

        Matrix(List<TripSnapshot.Stop> stops, Coordinates destination) {
            var points = new ArrayList<Coordinates>();
            indexes.put(0L, 0);
            points.add(destination);
            for (var stop : stops) {
                indexes.put(stop.id(), points.size());
                points.add(stop.point());
            }
            values = new double[points.size()][points.size()];
            for (int left = 0; left < points.size(); left++) {
                for (int right = left + 1; right < points.size(); right++) {
                    if (points.get(left) != null && points.get(right) != null) {
                        values[left][right] = values[right][left] = points.get(left).kilometersTo(points.get(right));
                    }
                }
            }
        }

        double get(long left, long right) { return values[indexes.get(left)][indexes.get(right)]; }
    }
}
