package com.tripcraft.trip;

import java.util.Optional;
import org.springframework.data.repository.Repository;

public interface TripRepository extends Repository<Trip, Long> {
    Trip save(Trip trip);

    Optional<Trip> findByIdAndOwnerId(long id, long ownerId);
}
