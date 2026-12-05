package com.tripcraft.trip;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
public class TripPersistence {
    private final TripRepository trips;

    public TripPersistence(TripRepository trips) {
        this.trips = trips;
    }

    @Transactional(readOnly = true)
    public Optional<Summary> findOwnedTrip(long tripId, long ownerId) {
        return trips.findByIdAndOwnerId(tripId, ownerId)
                .map(trip -> new Summary(trip.getId(), trip.getName(), trip.getStartDate(),
                        trip.getEndDate(), trip.getCurrencyCode(), trip.getBudget()));
    }

    public record Summary(long id, String name, LocalDate startDate, LocalDate endDate,
                          TripCurrency currency, BigDecimal budget) {
    }
}
