package com.tripcraft.logistics;

import com.tripcraft.trip.Trip;
import com.tripcraft.trip.TripEntry;
import com.tripcraft.trip.TripInputs;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
class Accommodation extends TripEntry {
    enum Kind { HOTEL, HOSTEL, APARTMENT, GUESTHOUSE, CAMPING, OTHER }

    private String title;
    private String location;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Kind kind;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private LocalTime checkInTime;
    private LocalTime checkOutTime;
    @Column(precision = 19, scale = 4)
    private BigDecimal nightlyRate;
    private String bookingReference;
    private String notes;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private BookingState state;

    protected Accommodation() {
    }

    Accommodation(Trip trip, StayForm form) {
        super(trip);
        apply(trip, form);
    }

    void apply(Trip trip, StayForm form) {
        LocalDate arrival = TripInputs.date(form.checkIn());
        LocalDate departure = TripInputs.date(form.checkOut());
        if (!departure.isAfter(arrival)) {
            throw new IllegalArgumentException("Check-out must follow check-in by at least one night.");
        }
        if (arrival.isBefore(trip.getStartDate()) || departure.isAfter(trip.getEndDate().plusDays(1))) {
            throw new IllegalArgumentException("All occupied nights must be within this trip.");
        }
        if (form.checkInTime() != null) {
            TripInputs.utc(arrival.atTime(form.checkInTime()), trip.getZoneId());
        }
        if (form.checkOutTime() != null) {
            TripInputs.utc(departure.atTime(form.checkOutTime()), trip.getZoneId());
        }
        if (form.kind() == null || form.state() == null) {
            throw new IllegalArgumentException("Select an accommodation type and booking status.");
        }
        title = TripInputs.text(form.title(), 120, true);
        location = TripInputs.text(form.location(), 200, false);
        notes = TripInputs.text(form.notes(), 2000, false);
        bookingReference = TripInputs.text(form.reference(), 100, false);
        kind = form.kind();
        state = form.state();
        nightlyRate = TripInputs.amount(form.rate());
        checkIn = arrival;
        checkOut = departure;
        checkInTime = form.checkInTime();
        checkOutTime = form.checkOutTime();
    }

    StayForm form() {
        return new StayForm(title, location, kind, checkIn, checkOut, checkInTime, checkOutTime,
                nightlyRate.setScale(2), bookingReference, notes, state, getVersion());
    }

    long nights() {
        return ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    BigDecimal estimatedTotal() {
        return nightlyRate.multiply(BigDecimal.valueOf(nights()));
    }
}
