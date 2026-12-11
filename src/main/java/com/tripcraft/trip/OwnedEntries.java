package com.tripcraft.trip;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@NoRepositoryBean
public interface OwnedEntries<T extends TripEntry> extends Repository<T, Long> {
    T save(T entry);

    void delete(T entry);

    Optional<T> findByIdAndTripId(long id, long trip);

    List<T> findByTripId(long trip, Sort sort);

    // Services authorize the trip before accessing a nested record.
    default T requireTrip(long trip, long id) {
        return findByIdAndTripId(id, trip)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
