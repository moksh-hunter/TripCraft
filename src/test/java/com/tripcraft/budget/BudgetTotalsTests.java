package com.tripcraft.budget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tripcraft.trip.TripInputs;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class BudgetTotalsTests {
    @Test
    void zeroBudgetKeepsSignedBalancesAndLeavesPercentagesUndefined() {
        var totals = new BudgetTotals(BigDecimal.ZERO, new BigDecimal("20.50"), new BigDecimal("30.25"));
        assertThat(totals.headroom()).isEqualByComparingTo("-20.50");
        assertThat(totals.remaining()).isEqualByComparingTo("-30.25");
        assertThat(totals.estimatedUtilization()).isNull();
        assertThat(totals.actualUtilization()).isNull();
    }

    @Test
    void exactTotalsAreIndependentAndOnlyDisplayPercentagesRound() {
        var totals = new BudgetTotals(new BigDecimal("3"), new BigDecimal("5.45"), new BigDecimal("1.20"));
        assertThat(totals.headroom()).isEqualByComparingTo("-2.45");
        assertThat(totals.remaining()).isEqualByComparingTo("1.80");
        assertThat(totals.estimatedUtilization()).isEqualByComparingTo("181.7");
        assertThat(totals.actualUtilization()).isEqualByComparingTo("40.0");
        assertThat(TripInputs.amount(new BigDecimal("999999999999999.99"))).isEqualByComparingTo("999999999999999.99");
        assertThatThrownBy(() -> TripInputs.amount(new BigDecimal("0.001"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void journeyConversionRejectsBothDstGapsAndAmbiguity() {
        var zone = ZoneId.of("America/New_York");
        assertThatThrownBy(() -> TripInputs.utc(LocalDateTime.parse("2027-03-14T02:30"), zone))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TripInputs.utc(LocalDateTime.parse("2027-11-07T01:30"), zone))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TripInputs.utc(LocalDateTime.parse("2027-03-14T03:30:30"), zone))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("whole minute");
        assertThat(TripInputs.utc(LocalDateTime.parse("2027-03-14T03:30"), zone))
                .isEqualTo(LocalDateTime.parse("2027-03-14T07:30"));
    }
}
