package com.tripcraft.itinerary;

import com.tripcraft.trip.OwnedEntries;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;

interface ActivityRepository extends OwnedEntries<Activity> {
    @Query("""
            select a from Activity a, Trip target
            where target.id=:trip and target.owner.id=:owner
              and a.trip.owner.id=:owner and a.trip.id<>:trip
              and lower(a.trip.destinationLabel)=lower(target.destinationLabel)
              and a.trip.destinationCountryCode=target.destinationCountryCode
              and a.state<>:excluded
            order by a.id desc
            """)
    List<Activity> suggestionSources(long owner, long trip, Activity.State excluded, Pageable limit);

    @Query("""
            select count(a) from Activity a where a.trip.id=:trip and a.trip.owner.id=:owner
              and lower(a.title)=lower(:title) and a.category=:category and lower(a.location)=lower(:location)
            """)
    long duplicateSuggestions(long owner, long trip, String title, Activity.Category category, String location);
    List<Activity> findByTripIdAndTripOwnerIdAndActivityDayOrderByDisplayOrderAscIdAsc(
            long trip, long actor, LocalDate day);
}
