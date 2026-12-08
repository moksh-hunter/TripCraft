package com.tripcraft.logistics;

import com.tripcraft.budget.BudgetLinks;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
class LogisticsService {
    private final TripScope scope;
    private final AccommodationRepository stays;
    private final TransportationRepository journeys;
    private final BudgetLinks links;

    LogisticsService(TripScope scope, AccommodationRepository stays, TransportationRepository journeys, BudgetLinks links) {
        this.scope = scope;
        this.stays = stays;
        this.journeys = journeys;
        this.links = links;
    }

    @Transactional(readOnly = true)
    List<Stay> stays(long actor, long trip) {
        scope.read(actor, trip);
        return stays.findByTripIdAndTripOwnerId(trip, actor, Sort.by("checkIn", "id")).stream()
                .map(row -> new Stay(row.getId(), row.form(), row.nights(), row.estimatedTotal())).toList();
    }

    @Transactional(readOnly = true)
    List<Journey> journeys(long actor, long trip) {
        scope.read(actor, trip);
        return journeys.findByTripIdAndTripOwnerId(trip, actor, Sort.by("departureUtc", "id")).stream()
                .map(row -> new Journey(row.getId(), row.form())).toList();
    }

    @Transactional(readOnly = true)
    StayForm stay(long actor, long trip, long id) {
        return stays.requireOwned(actor, trip, id).form();
    }

    @Transactional(readOnly = true)
    JourneyForm journey(long actor, long trip, long id) {
        return journeys.requireOwned(actor, trip, id).form();
    }

    @Transactional
    void saveStay(long actor, long tripId, Long id, StayForm form) {
        var trip = scope.write(actor, tripId);
        if (id == null) {
            stays.save(new Accommodation(trip, form));
        } else {
            var row = stays.requireOwned(actor, tripId, id);
            row.requireVersion(form.version());
            row.apply(trip, form);
        }
    }

    @Transactional
    void saveJourney(long actor, long tripId, Long id, JourneyForm form) {
        var trip = scope.write(actor, tripId);
        if (id == null) {
            journeys.save(new Transportation(trip, form));
        } else {
            var row = journeys.requireOwned(actor, tripId, id);
            row.requireVersion(form.version());
            row.apply(trip, form);
        }
    }

    @Transactional
    void removeStay(long actor, long trip, long id, long version) {
        scope.write(actor, trip);
        var row = stays.requireOwned(actor, trip, id);
        row.requireVersion(version);
        links.detach(trip, id, BudgetLinks.Source.ACCOMMODATION);
        stays.delete(row);
    }

    @Transactional
    void removeJourney(long actor, long trip, long id, long version) {
        scope.write(actor, trip);
        var row = journeys.requireOwned(actor, trip, id);
        row.requireVersion(version);
        links.detach(trip, id, BudgetLinks.Source.TRANSPORTATION);
        journeys.delete(row);
    }

    record Stay(long id, StayForm form, long nights, BigDecimal estimate) { }
    record Journey(long id, JourneyForm form) { }
}
