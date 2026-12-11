package com.tripcraft.trip;

import com.tripcraft.account.UserAccountRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile({"mysql", "mysql-test"})
public class TripPersistence {
    private final TripRepository trips;
    private final UserAccountRepository accounts;
    private final TripScope scope;

    public TripPersistence(TripRepository trips, UserAccountRepository accounts, TripScope scope) {
        this.trips = trips;
        this.accounts = accounts;
        this.scope = scope;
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

    @Transactional(readOnly = true)
    public Page<View> list(long actor, boolean archived, Trip.Status status, String search, Order order, int page) {
        return trips.findOwned(actor, archived, status, search,
                PageRequest.of(Math.max(0, Math.min(page, 10000)), 8, order.sort)).map(View::from);
    }

    @Transactional(readOnly = true)
    public View detail(long actor, long id) {
        return View.from(scope.read(actor, id), scope.role(actor, id));
    }

    @Transactional
    public long create(long actor, Trip.Details details) {
        var owner = accounts.findById(actor).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return trips.save(new Trip(owner, details)).getId();
    }

    @Transactional
    public void edit(long actor, long id, Long version, Trip.Details details, Trip.Status status, boolean currencyConfirmed) {
        Trip trip = current(actor, id, version);
        if (status == null) {
            throw new IllegalArgumentException("Select a trip status.");
        }
        scope.validateEdit(trip, details);
        trip.edit(details, status, currencyConfirmed);
    }

    @Transactional
    public long duplicate(long actor, long id, Long version) {
        return trips.save(current(actor, id, version).duplicate()).getId();
    }

    @Transactional
    public void setArchived(long actor, long id, Long version, boolean archived) {
        Trip trip = current(actor, id, version);
        if (archived) {
            trip.archive(Instant.now());
        } else {
            trip.restore();
        }
    }

    private Trip current(long actor, long id, Long version) {
        Trip trip = scope.lock(actor, id);
        if (version == null || trip.version() != version) {
            throw new OptimisticLockingFailureException("Trip version changed");
        }
        return trip;
    }

    public enum Order {
        START(Sort.by("startDate", "id")), RECENT(Sort.by(Sort.Direction.DESC, "createdAt", "id")),
        TITLE(Sort.by("name", "id"));

        private final Sort sort;

        Order(Sort sort) {
            this.sort = sort;
        }
    }

    public record View(long id, String name, String destination, String country, String zone, LocalDate start,
                       LocalDate end, BigDecimal budget, TripCurrency currency, Trip.Status status, String notes,
                       long version, boolean archived, TripScope.Role role) {
        static View from(Trip trip) {
            return from(trip, TripScope.Role.OWNER);
        }

        static View from(Trip trip, TripScope.Role role) {
            return new View(trip.getId(), trip.getName(), trip.destination(), trip.getDestinationCountryCode(),
                    trip.zone(), trip.getStartDate(), trip.getEndDate(), trip.getBudget(), trip.getCurrencyCode(),
                    trip.status(), role.canManage() ? trip.notes() : "", trip.version(), trip.archived(), role);
        }

        public boolean canEdit() { return !archived && role.canWrite(); }
        public boolean isOwner() { return role.canManage(); }
        public String formattedBudget() { return currency.format(budget); }
        public long days() { return ChronoUnit.DAYS.between(start, end) + 1; }
    }
}
