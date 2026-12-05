package com.tripcraft.showcase;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SampleItineraryServiceTests {

    private final SampleItinerary trip = new SampleItineraryService().getItinerary();

    @Test
    void itineraryCoversEachTravelDayAndTwoNights() {
        var arrival = LocalDate.of(2027, 2, 12);

        assertThat(trip.destination()).isEqualTo("Jaipur");
        assertThat(trip.startDate()).isEqualTo(arrival);
        assertThat(trip.endDate()).isEqualTo(arrival.plusDays(2));
        assertThat(trip.durationDays()).isEqualTo(3);
        assertThat(trip.stay().nights()).isEqualTo(2);
        assertThat(trip.days()).extracting(day -> day.date())
                .containsExactly(arrival, arrival.plusDays(1), arrival.plusDays(2));
        assertThat(trip.days()).allSatisfy(day -> {
            assertThat(day.activities()).isNotEmpty();
            assertThat(day.activities()).extracting(activity -> activity.time()).isSorted();
        });
    }

    @Test
    void readOnlySampleProtectsBothDaysAndActivities() {
        assertThatThrownBy(() -> trip.days().removeFirst())
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> trip.days().getFirst().activities().removeFirst())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void spendingAndRemainingBudgetUseActualExpenses() {
        assertThat(trip.countryCode()).isEqualTo("IN");
        assertThat(trip.currency().name()).isEqualTo("INR");
        assertThat(trip.stay().estimatedCost()).isEqualByComparingTo("5000");
        assertThat(trip.plannedHeadroom()).isEqualByComparingTo("9000");
        assertThat(trip.estimatedUtilizationPercent()).isEqualByComparingTo("40");
        assertThat(trip.budget()).isEqualByComparingTo("15000");
        assertThat(trip.estimatedExpenses()).isEqualByComparingTo("6000");
        assertThat(trip.actualExpenses()).isEqualByComparingTo("4500");
        assertThat(trip.remainingBudget()).isEqualByComparingTo("10500");
        assertThat(trip.utilizationPercent()).isEqualByComparingTo("30");
    }
}
