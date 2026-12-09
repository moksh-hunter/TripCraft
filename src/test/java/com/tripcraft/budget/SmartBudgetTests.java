package com.tripcraft.budget;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SmartBudgetTests {
    private final SmartBudget engine = new SmartBudget();

    @Test
    void forecastCountsLinkedPaymentsOnceAndPreservesCurrentTotals() {
        var ledger = new BudgetLedger.Summary(new BudgetTotals(amount("600"), amount("100.10"), amount("55.05")),
                Map.of(BudgetLedger.Category.ACTIVITIES, new BudgetLedger.Line(amount("100.10"), amount("55.05"), amount("40.05"))));
        var assumptions = new SmartBudget.Assumptions(null, amount("25.25"), 3, null, null, null, amount("20"), null, null, amount("25"));
        var result = engine.preview(ledger, BigDecimal.ZERO, assumptions);
        assertThat(result.actual()).isEqualByComparingTo("55.05");
        assertThat(result.planned()).isEqualByComparingTo("195.85");
        assertThat(result.future()).isEqualByComparingTo("155.80");
        assertThat(result.projected()).isEqualByComparingTo("210.85");
        assertThat(result.reserve()).isEqualByComparingTo("150.00");
        assertThat(result.discretionary()).isEqualByComparingTo("239.15");
        assertThat(result.difference()).isEqualByComparingTo("95.75");
        assertThat(ledger.totals().headroom()).isEqualByComparingTo("499.90");
    }

    @Test
    void revisedEstimatesCannotCreateNegativeFutureSpendOrCreditAnotherCategory() {
        var ledger = new BudgetLedger.Summary(new BudgetTotals(BigDecimal.ZERO, amount("10.00"), amount("15.00")),
                Map.of(BudgetLedger.Category.ACTIVITIES, new BudgetLedger.Line(amount("10.00"), amount("15.00"), amount("10.00"))));
        var assumptions = new SmartBudget.Assumptions(null, null, null, null, amount("2.00"), null, amount("1.00"), null, null, null);
        var result = engine.preview(ledger, BigDecimal.ZERO, assumptions);
        assertThat(result.projected()).isEqualByComparingTo("16");
        assertThat(result.discretionary()).isEqualByComparingTo("-16");
        assertThat(result.shortfall()).isEqualByComparingTo("16");
        assertThat(ledger.totals().actualUtilization()).isNull();
    }

    @Test
    void validatesScaleAndReserveInvariants() {
        var ledger = new BudgetLedger.Summary(new BudgetTotals(amount("50"), BigDecimal.ZERO, BigDecimal.ZERO), Map.of());
        assertThatIllegalArgumentException().isThrownBy(() -> engine.preview(ledger, BigDecimal.ZERO,
                new SmartBudget.Assumptions(null, amount("2.00"), null, null, null, null, null, null, null, null)));
        assertThatIllegalArgumentException().isThrownBy(() -> engine.preview(ledger, BigDecimal.ZERO,
                new SmartBudget.Assumptions(amount("50.001"), null, null, null, null, null, null, null, null, null)));
        assertThatIllegalArgumentException().isThrownBy(() -> engine.preview(ledger, BigDecimal.ZERO,
                new SmartBudget.Assumptions(null, null, null, null, null, null, null, null, amount("55"), null)));
        assertThatIllegalArgumentException().isThrownBy(() -> engine.preview(ledger, BigDecimal.ZERO,
                new SmartBudget.Assumptions(null, null, null, null, null, null, null, null, amount("2"), amount("2"))));
    }

    private static BigDecimal amount(String value) { return new BigDecimal(value); }
}
