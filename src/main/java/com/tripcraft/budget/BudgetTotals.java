package com.tripcraft.budget;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record BudgetTotals(BigDecimal budget, BigDecimal estimated, BigDecimal actual) {
    public BigDecimal remaining() {
        return budget.subtract(actual);
    }

    public BigDecimal headroom() {
        return budget.subtract(estimated);
    }

    public BigDecimal estimatedUtilization() {
        return utilization(estimated);
    }

    public BigDecimal actualUtilization() {
        return utilization(actual);
    }

    private BigDecimal utilization(BigDecimal amount) {
        return budget.signum() == 0 ? null
                : amount.movePointRight(2).divide(budget, 1, RoundingMode.HALF_UP);
    }
}
