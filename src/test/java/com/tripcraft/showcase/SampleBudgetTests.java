package com.tripcraft.showcase;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.tripcraft.showcase.SampleItinerary.Activity;
import com.tripcraft.showcase.SampleItinerary.Day;

import static org.assertj.core.api.Assertions.assertThat;

class SampleBudgetTests {

    private final SampleItinerary sample = new SampleItineraryService().getItinerary();

    @Test
    void estimateIncludesEachSourceAndPaymentsStaySeparate() {
        var paidTour = new Activity(LocalTime.of(9, 0), "Guided walk", "Old city", new BigDecimal("15.25"));
        var trip = withBudgetAndDays("300.00", List.of(new Day(sample.startDate(), List.of(paidTour))));

        assertThat(trip.stay().estimatedCost()).isEqualByComparingTo("100.00");
        assertThat(trip.estimatedExpenses()).isEqualByComparingTo("135.25");
        assertThat(trip.actualExpenses()).isEqualByComparingTo("90.00");
        assertThat(trip.plannedHeadroom()).isEqualByComparingTo("164.75");
        assertThat(trip.remainingBudget()).isEqualByComparingTo("210.00");
        assertThat(trip.estimatedUtilizationPercent()).isEqualByComparingTo("45.08");
        assertThat(trip.utilizationPercent()).isEqualByComparingTo("30.00");
    }

    @Test
    void zeroBudgetLeavesPercentagesUndefinedAndPreservesAmounts() {
        var trip = withBudgetAndDays("0", sample.days());

        assertThat(trip.utilizationPercent()).isNull();
        assertThat(trip.estimatedUtilizationPercent()).isNull();
        assertThat(trip.remainingBudget()).isEqualByComparingTo("-90.00");
        assertThat(trip.plannedHeadroom()).isEqualByComparingTo("-120.00");
    }

    @Test
    void overBudgetShowsUncappedPercentagesAndNegativeBalances() {
        var trip = withBudgetAndDays("80.00", sample.days());

        assertThat(trip.remainingBudget()).isEqualByComparingTo("-10.00");
        assertThat(trip.plannedHeadroom()).isEqualByComparingTo("-40.00");
        assertThat(trip.utilizationPercent()).isEqualByComparingTo("112.50");
        assertThat(trip.estimatedUtilizationPercent()).isEqualByComparingTo("150.00");
    }

    private SampleItinerary withBudgetAndDays(String budget, List<Day> days) {
        return new SampleItinerary(sample.title(), sample.destination(), sample.startDate(), sample.endDate(),
                sample.description(), sample.coverImage(), sample.currency(), new BigDecimal(budget),
                days, sample.stay(), sample.journeys(), sample.payments());
    }
}
