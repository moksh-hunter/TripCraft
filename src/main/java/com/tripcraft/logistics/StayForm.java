package com.tripcraft.logistics;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

record StayForm(@NotBlank @Size(max = 120) String title, @Size(max = 200) String location,
                @NotNull Accommodation.Kind kind,
                @NotNull @DateTimeFormat(iso = ISO.DATE) LocalDate checkIn,
                @NotNull @DateTimeFormat(iso = ISO.DATE) LocalDate checkOut,
                @DateTimeFormat(iso = ISO.TIME) LocalTime checkInTime,
                @DateTimeFormat(iso = ISO.TIME) LocalTime checkOutTime,
                @NotNull BigDecimal rate, @Size(max = 100) String reference,
                @Size(max = 2000) String notes, @NotNull BookingState state, Long version) {
    static StayForm blank(LocalDate start) {
        return new StayForm("", "", Accommodation.Kind.HOTEL, start, null, null, null, BigDecimal.ZERO,
                "", "", BookingState.PLANNED, null);
    }

    StayForm privateDetails(String retainedReference, String retainedNotes) {
        return new StayForm(title, location, kind, checkIn, checkOut, checkInTime, checkOutTime,
                rate, retainedReference, retainedNotes, state, version);
    }
}
