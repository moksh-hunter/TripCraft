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
        boolean owner = scope.role(actor, trip).canManage();
        return stays.findByTripId(trip, Sort.by("checkIn", "id")).stream()
                .map(row -> new Stay(row.getId(), owner ? row.form() : row.form().privateDetails("", ""),
                        row.nights(), row.estimatedTotal())).toList();
    }

    @Transactional(readOnly = true)
    List<Journey> journeys(long actor, long trip) {
        boolean owner = scope.role(actor, trip).canManage();
        return journeys.findByTripId(trip, Sort.by("departureUtc", "id")).stream()
                .map(row -> new Journey(row.getId(), owner ? row.form() : row.form().privateDetails("", ""))).toList();
    }

    @Transactional(readOnly = true)
    StayForm stay(long actor, long trip, long id) {
        scope.requireEditor(actor, trip);
        var form = stays.requireTrip(trip, id).form();
        return scope.role(actor, trip).canManage() ? form : form.privateDetails("", "");
    }

    @Transactional(readOnly = true)
    JourneyForm journey(long actor, long trip, long id) {
        scope.requireEditor(actor, trip);
        var form = journeys.requireTrip(trip, id).form();
        return scope.role(actor, trip).canManage() ? form : form.privateDetails("", "");
    }

    @Transactional
    void saveStay(long actor, long tripId, Long id, StayForm form) {
        var trip = scope.write(actor, tripId);
        boolean owner = trip.ownerId() == actor;
        if (id == null) {
            stays.save(new Accommodation(trip, owner ? form : form.privateDetails("", "")));
        } else {
            var row = stays.requireTrip(tripId, id);
            row.requireVersion(form.version());
            var current = row.form();
            row.apply(trip, owner ? form : form.privateDetails(current.reference(), current.notes()));
        }
    }

    @Transactional
    void saveJourney(long actor, long tripId, Long id, JourneyForm form) {
        var trip = scope.write(actor, tripId);
        boolean owner = trip.ownerId() == actor;
        if (id == null) {
            journeys.save(new Transportation(trip, owner ? form : form.privateDetails("", "")));
        } else {
            var row = journeys.requireTrip(tripId, id);
            row.requireVersion(form.version());
            var current = row.form();
            row.apply(trip, owner ? form : form.privateDetails(current.reference(), current.notes()));
        }
    }

    @Transactional
    void removeStay(long actor, long trip, long id, long version) {
        scope.manage(actor, trip);
        var row = stays.requireTrip(trip, id);
        row.requireVersion(version);
        links.detach(trip, id, BudgetLinks.Source.ACCOMMODATION);
        stays.delete(row);
    }

    @Transactional
    void removeJourney(long actor, long trip, long id, long version) {
        scope.manage(actor, trip);
        var row = journeys.requireTrip(trip, id);
        row.requireVersion(version);
        links.detach(trip, id, BudgetLinks.Source.TRANSPORTATION);
        journeys.delete(row);
    }

    record Stay(long id, StayForm form, long nights, BigDecimal estimate) { }
    record Journey(long id, JourneyForm form) { }
}
