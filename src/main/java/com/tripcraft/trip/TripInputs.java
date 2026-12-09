package com.tripcraft.trip;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

public final class TripInputs {
    private TripInputs() {
    }

    public static BigDecimal amount(BigDecimal value) {
        if (value == null || value.signum() < 0 || (long) value.precision() - value.scale() > 15
                || value.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Enter an amount with at most 15 whole digits and two decimal places.");
        }
        return value.setScale(2);
    }

    public static String text(String value, int max, boolean required) {
        String cleaned = value == null ? "" : value.strip();
        if (cleaned.length() > max || required && cleaned.isEmpty()) {
            throw new IllegalArgumentException("Check the required fields and their length limits.");
        }
        return cleaned;
    }

    public static LocalDate date(LocalDate value) {
        if (value == null || value.getYear() < 1000 || value.getYear() > 9999) {
            throw new IllegalArgumentException("Choose a date between the years 1000 and 9999.");
        }
        return value;
    }

    public static ZoneId zone(String value) {
        try {
            if (value != null && value.length() <= 64 && ZoneId.getAvailableZoneIds().contains(value)) {
                return ZoneId.of(value);
            }
        } catch (DateTimeException invalid) {
            throw new IllegalArgumentException("Enter a named IANA time zone.");
        }
        throw new IllegalArgumentException("Enter a named IANA time zone.");
    }

    public static LocalDateTime utc(LocalDateTime value, ZoneId zone) {
        if (value == null) {
            throw new IllegalArgumentException("Enter a valid local date and time.");
        }
        if (value.getSecond() != 0 || value.getNano() != 0) {
            throw new IllegalArgumentException("Enter schedule times to the nearest whole minute.");
        }
        date(value.toLocalDate());
        var offsets = zone.getRules().getValidOffsets(value);
        if (offsets.size() != 1) {
            throw new IllegalArgumentException("That local time is ambiguous or unavailable because of a clock change. Choose another time.");
        }
        LocalDateTime utc = value.atOffset(offsets.getFirst()).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
        date(utc.toLocalDate());
        return utc;
    }
}
