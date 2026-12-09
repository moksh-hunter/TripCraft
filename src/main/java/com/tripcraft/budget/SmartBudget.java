package com.tripcraft.budget;

import com.tripcraft.trip.TripInputs;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class SmartBudget {
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    public record Assumptions(BigDecimal budget, BigDecimal nightlyRate, Integer nights, BigDecimal transportation,
                              BigDecimal activities, BigDecimal additional, BigDecimal food, BigDecimal contingency,
                              BigDecimal fixedReserve, BigDecimal percentReserve) { }

    public record Row(BudgetLedger.Category category, BigDecimal recorded, BigDecimal plan, BigDecimal scenario,
                      BigDecimal credited, BigDecimal future) { }

    public record Forecast(BigDecimal budget, BigDecimal reserve, BigDecimal actual, BigDecimal planned,
                           BigDecimal future, BigDecimal projected, BigDecimal discretionary, BigDecimal shortfall,
                           BigDecimal difference, List<Row> categories) { }

    public Forecast preview(BudgetLedger.Summary base, BigDecimal previousReserve, Assumptions draft) {
        BigDecimal budget = draft.budget() == null ? base.totals().budget() : TripInputs.amount(draft.budget());
        BigDecimal reserve = reserve(budget, previousReserve, draft.fixedReserve(), draft.percentReserve());
        if ((draft.nightlyRate() == null) != (draft.nights() == null)
                || draft.nights() != null && (draft.nights() < 0 || draft.nights() > 365)) {
            throw new IllegalArgumentException("Provide both the nightly rate and a night count from 0 to 365.");
        }
        BigDecimal accommodation = draft.nights() == null ? null
                : TripInputs.amount(TripInputs.amount(draft.nightlyRate()).multiply(BigDecimal.valueOf(draft.nights())));
        BigDecimal plan = ZERO;
        BigDecimal future = ZERO;
        BigDecimal baselineFuture = ZERO;
        List<Row> rows = new ArrayList<>();
        for (var category : BudgetLedger.Category.values()) {
            var line = base.line(category);
            BigDecimal revised = switch (category) {
                case ACCOMMODATION -> replacement(accommodation, line.estimate());
                case TRANSPORTATION -> replacement(draft.transportation(), line.estimate());
                case ACTIVITIES -> replacement(draft.activities(), line.estimate());
                case FOOD -> line.estimate().add(optional(draft.food()));
                case EMERGENCY -> line.estimate().add(optional(draft.contingency()));
                case MISCELLANEOUS -> line.estimate().add(optional(draft.additional()));
                case SHOPPING -> line.estimate();
            };
            BigDecimal credited = line.linkedCredit().min(revised);
            var remaining = revised.subtract(credited);
            plan = plan.add(revised);
            future = future.add(remaining);
            baselineFuture = baselineFuture.add(line.estimate().subtract(line.linkedCredit()));
            rows.add(new Row(category, line.actual(), line.estimate(), revised, credited, remaining));
        }
        BigDecimal actual = base.totals().actual();
        BigDecimal projected = actual.add(future);
        BigDecimal discretionary = budget.subtract(reserve).subtract(projected);
        return new Forecast(budget, reserve, actual, plan, future, projected, discretionary, discretionary.negate().max(ZERO),
                future.subtract(baselineFuture), List.copyOf(rows));
    }

    public Forecast baseline(BudgetLedger.Summary ledger, BigDecimal reserve) {
        return preview(ledger, reserve, new Assumptions(null, null, null, null, null, null, null, null, null, null));
    }

    private static BigDecimal reserve(BigDecimal budget, BigDecimal previous, BigDecimal fixed, BigDecimal percentage) {
        if (fixed != null && percentage != null) {
            throw new IllegalArgumentException("Choose either a fixed reserve or a reserve percentage.");
        }
        BigDecimal value = fixed == null ? previous : TripInputs.amount(fixed);
        if (percentage != null) {
            percentage = TripInputs.amount(percentage);
            if (percentage.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new IllegalArgumentException("Use a reserve percentage between 0 and 100.");
            }
            value = budget.multiply(percentage).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
        }
        if (value.compareTo(budget) > 0) {
            throw new IllegalArgumentException("The reserve must fit within the scenario budget.");
        }
        return value;
    }

    private static BigDecimal optional(BigDecimal value) {
        return replacement(value, ZERO);
    }

    private static BigDecimal replacement(BigDecimal value, BigDecimal baseline) {
        return value == null ? baseline : TripInputs.amount(value);
    }
}
