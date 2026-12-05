package com.tripcraft.showcase;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import com.tripcraft.trip.TripCurrency;

public record SampleItinerary(String title, String destination, LocalDate startDate, LocalDate endDate,
                              String description, String coverImage, String countryCode, BigDecimal budget,
                              List<Day> days, Stay stay, List<Journey> journeys, List<Payment> payments) {

    public SampleItinerary {
        TripCurrency.forCountry(countryCode);
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Trip end date must be on or after the start date");
        }
        days = List.copyOf(days);
        journeys = List.copyOf(journeys);
        payments = List.copyOf(payments);
    }

    public TripCurrency currency() {
        return TripCurrency.forCountry(countryCode);
    }

    public long durationDays() {
        return ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    public BigDecimal estimatedExpenses() {
        BigDecimal activities = days.stream()
                .flatMap(day -> day.activities().stream())
                .map(Activity::estimatedCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal transport = journeys.stream().map(Journey::fare).reduce(BigDecimal.ZERO, BigDecimal::add);
        return stay.estimatedCost().add(activities).add(transport);
    }

    public BigDecimal actualExpenses() {
        return payments.stream().map(Payment::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal remainingBudget() {
        return budget.subtract(actualExpenses());
    }

    public BigDecimal plannedHeadroom() {
        return budget.subtract(estimatedExpenses());
    }

    /** Returns the actual-spending percentage, or null when the budget is zero. */
    public BigDecimal utilizationPercent() {
        return percentOfBudget(actualExpenses());
    }

    /** Returns the estimated-spending percentage, or null when the budget is zero. */
    public BigDecimal estimatedUtilizationPercent() {
        return percentOfBudget(estimatedExpenses());
    }

    private BigDecimal percentOfBudget(BigDecimal amount) {
        if (budget.signum() == 0) {
            return null;
        }
        return amount.movePointRight(2).divide(budget, 2, RoundingMode.HALF_UP);
    }

    public record Day(LocalDate date, List<Activity> activities) {

        public Day {
            activities = List.copyOf(activities);
        }
    }

    public record Activity(LocalTime time, String title, String location, BigDecimal estimatedCost) {
    }

    public record Stay(String name, LocalDate checkIn, LocalDate checkOut, BigDecimal nightlyRate) {

        public Stay {
            if (checkOut.isBefore(checkIn)) {
                throw new IllegalArgumentException("Check-out must be on or after check-in");
            }
        }

        public long nights() {
            return ChronoUnit.DAYS.between(checkIn, checkOut);
        }

        public BigDecimal estimatedCost() {
            return nightlyRate.multiply(BigDecimal.valueOf(nights()));
        }
    }

    public record Journey(String mode, String origin, String destination, LocalDateTime departure,
                          LocalDateTime arrival, BigDecimal fare) {
    }

    public record Payment(String description, BigDecimal amount) {
    }
}
