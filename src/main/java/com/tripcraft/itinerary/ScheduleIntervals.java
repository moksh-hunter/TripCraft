package com.tripcraft.itinerary;

public final class ScheduleIntervals {
    private ScheduleIntervals() { }

    public static <T extends Comparable<? super T>> boolean overlap(T start, T end, T otherStart, T otherEnd) {
        return start.compareTo(otherEnd) < 0 && otherStart.compareTo(end) < 0;
    }
}
