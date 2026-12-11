package com.tripcraft.logistics;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

record JourneyForm(@NotNull Transportation.Mode mode, @NotBlank @Size(max = 150) String origin,
                   @NotBlank @Size(max = 150) String destination,
                   @NotNull @DateTimeFormat(iso = ISO.DATE_TIME) LocalDateTime departure,
                   @NotBlank @Size(max = 64) String departureZone,
                   @NotNull @DateTimeFormat(iso = ISO.DATE_TIME) LocalDateTime arrival,
                   @NotBlank @Size(max = 64) String arrivalZone, @Size(max = 120) String carrier,
                   @Size(max = 100) String reference, @NotNull BigDecimal cost, @NotNull BookingState state,
                   @Size(max = 2000) String notes, Long version) {
    static JourneyForm blank(String zone) {
        return new JourneyForm(Transportation.Mode.TRAIN, "", "", null, zone, null, zone, "", "",
                BigDecimal.ZERO, BookingState.PLANNED, "", null);
    }

    JourneyForm privateDetails(String retainedReference, String retainedNotes) {
        return new JourneyForm(mode, origin, destination, departure, departureZone, arrival, arrivalZone,
                carrier, retainedReference, cost, state, retainedNotes, version);
    }
}
