package com.tripcraft.itinerary;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

record ActivityForm(@NotBlank @Size(max = 120) String title,
                    @NotNull @DateTimeFormat(iso = ISO.DATE) LocalDate day,
                    @NotNull @DateTimeFormat(iso = ISO.TIME) LocalTime start,
                    @NotNull @DateTimeFormat(iso = ISO.TIME) LocalTime end,
                    @NotNull Activity.Category category, @Size(max = 200) String location,
                    @Size(max = 2000) String notes, @NotNull Activity.Priority priority,
                    @NotNull Activity.State state, @NotNull BigDecimal cost, Long version) {
    static ActivityForm blank(LocalDate day) {
        return new ActivityForm("", day, null, null, Activity.Category.SIGHTSEEING, "", "",
                Activity.Priority.NORMAL, Activity.State.PLANNED, BigDecimal.ZERO, null);
    }

    ActivityForm privateNotes(String retained) {
        return new ActivityForm(title, day, start, end, category, location, retained, priority, state, cost, version);
    }
}
