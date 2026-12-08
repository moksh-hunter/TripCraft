package com.tripcraft.itinerary;

import com.tripcraft.trip.OwnedEntries;
import java.time.LocalDate;
import java.util.List;

interface ActivityRepository extends OwnedEntries<Activity> {
    List<Activity> findByTripIdAndTripOwnerIdAndActivityDayOrderByDisplayOrderAscIdAsc(
            long trip, long actor, LocalDate day);
}
