package com.tripcraft.logistics;

import com.tripcraft.trip.Trip;
import com.tripcraft.trip.TripEntry;
import com.tripcraft.trip.TripInputs;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
class Transportation extends TripEntry {
    enum Mode { FLIGHT, TRAIN, BUS, TAXI, RENTAL_VEHICLE, PERSONAL_VEHICLE, WALKING, OTHER }

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Mode mode;
    private String origin;
    private String destination;
    private LocalDateTime departureUtc;
    private LocalDateTime arrivalUtc;
    private String departureZone;
    private String arrivalZone;
    private String carrier;
    private String bookingReference;
    @Column(precision = 19, scale = 4)
    private BigDecimal estimatedCost;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private BookingState state;
    private String notes;

    protected Transportation() {
    }

    Transportation(Trip trip, JourneyForm form) {
        super(trip);
        apply(trip, form);
    }

    void apply(Trip trip, JourneyForm form) {
        ZoneId departureZoneId = TripInputs.zone(form.departureZone());
        ZoneId arrivalZoneId = TripInputs.zone(form.arrivalZone());
        LocalDateTime departure = TripInputs.utc(form.departure(), departureZoneId);
        LocalDateTime arrival = TripInputs.utc(form.arrival(), arrivalZoneId);
        if (!arrival.isAfter(departure)) {
            throw new IllegalArgumentException("Arrival must occur after departure across the selected time zones.");
        }
        var tripStart = trip.getStartDate().atStartOfDay(trip.getZoneId()).toInstant();
        var tripEnd = trip.getEndDate().plusDays(1).atStartOfDay(trip.getZoneId()).toInstant();
        if (departure.toInstant(ZoneOffset.UTC).isBefore(tripStart) || arrival.toInstant(ZoneOffset.UTC).isAfter(tripEnd)) {
            throw new IllegalArgumentException("Departure and arrival must fit within the trip time window.");
        }
        if (form.mode() == null || form.state() == null) {
            throw new IllegalArgumentException("Select a transport mode and booking status.");
        }
        origin = TripInputs.text(form.origin(), 150, true);
        destination = TripInputs.text(form.destination(), 150, true);
        carrier = TripInputs.text(form.carrier(), 120, false);
        bookingReference = TripInputs.text(form.reference(), 100, false);
        notes = TripInputs.text(form.notes(), 2000, false);
        mode = form.mode();
        state = form.state();
        estimatedCost = TripInputs.amount(form.cost());
        departureUtc = departure;
        arrivalUtc = arrival;
        departureZone = departureZoneId.getId();
        arrivalZone = arrivalZoneId.getId();
    }

    JourneyForm form() {
        return new JourneyForm(mode, origin, destination, local(departureUtc, departureZone), departureZone,
                local(arrivalUtc, arrivalZone), arrivalZone, carrier, bookingReference, estimatedCost.setScale(2),
                state, notes, getVersion());
    }

    private static LocalDateTime local(LocalDateTime utc, String zone) {
        return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(ZoneId.of(zone)).toLocalDateTime();
    }
}
