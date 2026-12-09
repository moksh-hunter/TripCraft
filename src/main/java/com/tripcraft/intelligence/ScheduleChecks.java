package com.tripcraft.intelligence;

import com.tripcraft.itinerary.ScheduleIntervals;
import com.tripcraft.trip.TripInputs;
import java.time.LocalDateTime;
import java.util.List;

public final class ScheduleChecks {
    private ScheduleChecks() { }

    public static boolean overlaps(TripSnapshot.Stop left, TripSnapshot.Stop right) {
        return left.day().equals(right.day()) && ScheduleIntervals.overlap(left.start(), left.end(), right.start(), right.end());
    }

    public static boolean overlaps(TripSnapshot.Stop stop, TripSnapshot.Journey journey, TripSnapshot trip) {
        LocalDateTime start = TripInputs.utc(stop.day().atTime(stop.start()), trip.zone());
        LocalDateTime end = TripInputs.utc(stop.day().atTime(stop.end()), trip.zone());
        return ScheduleIntervals.overlap(start, end, journey.departure(), journey.arrival());
    }

    public static boolean validPlacement(TripSnapshot trip, TripSnapshot.Stop candidate, List<TripSnapshot.Stop> otherStops) {
        if (candidate.day().isBefore(trip.start()) || candidate.day().isAfter(trip.end()) || !candidate.end().isAfter(candidate.start())) {
            return false;
        }
        try {
            TripInputs.utc(candidate.day().atTime(candidate.start()), trip.zone());
            TripInputs.utc(candidate.day().atTime(candidate.end()), trip.zone());
            return otherStops.stream().noneMatch(other -> other.active() && other.id() != candidate.id() && overlaps(candidate, other))
                    && trip.journeys().stream().noneMatch(journey -> overlaps(candidate, journey, trip));
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }
}
