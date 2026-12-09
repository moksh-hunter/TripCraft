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

    Optional<T> findByIdAndTripIdAndTripOwnerId(long id, long trip, long actor);

    List<T> findByTripIdAndTripOwnerId(long trip, long actor, Sort sort);

    default T requireOwned(long actor, long trip, long id) {
        return findByIdAndTripIdAndTripOwnerId(id, trip, actor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
