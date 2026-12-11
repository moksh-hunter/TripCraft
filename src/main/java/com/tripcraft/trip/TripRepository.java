package com.tripcraft.trip;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;

public interface TripRepository extends Repository<Trip, Long> {
    Trip save(Trip trip);

    Optional<Trip> findByIdAndOwnerId(long id, long ownerId);

    Optional<Trip> findById(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t where t.id = :id and t.owner.id = :actor")
    Optional<Trip> lockOwned(long id, long actor);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t where t.id = :id")
    Optional<Trip> lockTrip(long id);

    @Query("""
            select t from Trip t
            where t.owner.id = :owner
              and ((:archived = true and t.archivedAt is not null) or (:archived = false and t.archivedAt is null))
              and (:status is null or t.status = :status)
              and (:search = '' or locate(lower(:search), lower(t.name)) > 0
                   or locate(lower(:search), lower(t.destinationLabel)) > 0)
            """)
    Page<Trip> findOwned(long owner, boolean archived, Trip.Status status, String search, Pageable page);
}
