package com.tripcraft.showcase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.tripcraft.showcase.SampleItinerary.Activity;
import com.tripcraft.showcase.SampleItinerary.Day;
import com.tripcraft.showcase.SampleItinerary.Journey;
import com.tripcraft.showcase.SampleItinerary.Payment;
import com.tripcraft.showcase.SampleItinerary.Stay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class SampleItineraryBoundaryTests {

    @ParameterizedTest
    @CsvSource({
            "2027-02-12,2027-02-12,1",
            "2027-01-31,2027-02-02,3",
            "2027-12-31,2028-01-02,3",
            "2028-02-28,2028-03-01,3"
    })
    void countsTripDatesInclusivelyAndCheckoutExclusively(LocalDate start, LocalDate end, long days) {
        var stay = new Stay("Guesthouse", start, end, new BigDecimal("12.35"));
        var trip = new SampleItinerary("Sample", "Jaipur", start, end, "Preview", "/images/jaipur.jpg",
                "USD", BigDecimal.ZERO, List.of(), stay, List.of(), List.of());

        assertThat(trip.durationDays()).isEqualTo(days);
        assertThat(stay.nights()).isEqualTo(days - 1);
        assertThat(stay.estimatedCost()).isEqualByComparingTo(days == 1 ? "0.00" : "24.70");
    }

    @Test
    void rejectsReversedTripAndStayDates() {
        var start = LocalDate.of(2027, 2, 12);
        var earlier = start.minusDays(1);
        var stay = new Stay("Guesthouse", start, start, BigDecimal.ZERO);

        assertThatIllegalArgumentException().isThrownBy(() -> new SampleItinerary("Sample", "Jaipur",
                start, earlier, "Preview", "/images/jaipur.jpg", "USD", BigDecimal.ZERO,
                List.of(), stay, List.of(), List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new Stay("Guesthouse", start, earlier, BigDecimal.ZERO));
    }

    @Test
    void roundsPercentageTieUpWithoutRoundingPayment() {
        var start = LocalDate.of(2027, 2, 12);
        var stay = new Stay("Guesthouse", start, start, BigDecimal.ZERO);
        var trip = new SampleItinerary("Sample", "Jaipur", start, start, "Preview", "/images/jaipur.jpg",
                "USD", new BigDecimal("32.00"), List.of(), stay, List.of(),
                List.of(new Payment("Ticket", new BigDecimal("1.00"))));

        assertThat(trip.utilizationPercent()).isEqualByComparingTo("3.13");
        assertThat(trip.actualExpenses()).isEqualByComparingTo("1.00");
    }

    @Test
    void sumsIndependentCostsAndPaymentsExactlyAtTheBudgetLimit() {
        var start = LocalDate.of(2027, 2, 12);
        var stay = new Stay("Guesthouse", start, start, BigDecimal.ZERO);
        var activities = new ArrayList<>(List.of(new Activity(LocalTime.of(9, 0), "Walk", "Old city", BigDecimal.ZERO),
                new Activity(LocalTime.of(10, 0), "Visit", "Museum", new BigDecimal("0.10")),
                new Activity(LocalTime.of(11, 0), "Tour", "Palace", new BigDecimal("0.20"))));
        var days = new ArrayList<>(List.of(new Day(start, activities), new Day(start.plusDays(1), List.of())));
        var journeys = new ArrayList<>(List.of(
                new Journey("Train", "Delhi", "Jaipur", start.atTime(6, 0), start.atTime(10, 0), new BigDecimal("0.40")),
                new Journey("Shuttle", "Station", "Guesthouse", start.atTime(10, 0), start.atTime(11, 0), BigDecimal.ZERO)));
        var payments = new ArrayList<>(List.of(new Payment("Tour", new BigDecimal("0.20")),
                new Payment("Travel", new BigDecimal("0.50"))));
        var trip = new SampleItinerary("Sample", "Jaipur", start, start.plusDays(1), "Preview",
                "/images/jaipur.jpg", "USD", new BigDecimal("0.70"), days, stay, journeys, payments);

        activities.clear();
        days.clear();
        journeys.clear();
        payments.clear();

        assertThat(trip.days()).hasSize(2);
        assertThat(trip.days().getFirst().activities()).hasSize(3);
        assertThat(trip.journeys()).hasSize(2);
        assertThat(trip.payments()).hasSize(2);
        assertThat(trip.estimatedExpenses()).isEqualByComparingTo("0.70");
        assertThat(trip.actualExpenses()).isEqualByComparingTo("0.70");
        assertThat(trip.plannedHeadroom()).isEqualByComparingTo("0");
        assertThat(trip.remainingBudget()).isEqualByComparingTo("0");
        assertThat(trip.estimatedUtilizationPercent()).isEqualByComparingTo("100.00");
        assertThat(trip.utilizationPercent()).isEqualByComparingTo("100.00");
    }
}
