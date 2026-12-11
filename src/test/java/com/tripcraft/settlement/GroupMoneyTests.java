package com.tripcraft.settlement;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GroupMoneyTests {
    @Test
    void equalAndSelectedUseStableMinorUnitRemainders() {
        var people = List.of(portion(8, null), portion(3, null), portion(6, null));
        var expected = List.of(share(3, "33.34"), share(6, "33.33"), share(8, "33.33"));
        assertThat(GroupMoney.split(money("100.00"), GroupMoney.Method.EQUAL, people)).isEqualTo(expected);
        assertThat(GroupMoney.split(money("100.00"), GroupMoney.Method.SELECTED, people.reversed())).isEqualTo(expected);
    }

    @Test
    void exactAndPercentagePreserveTheTotal() {
        assertThat(GroupMoney.split(money("3.01"), GroupMoney.Method.EXACT,
                List.of(portion(1, "1.00"), portion(2, "2.01")))).containsExactly(share(1, "1.00"), share(2, "2.01"));
        assertThat(GroupMoney.split(money("0.02"), GroupMoney.Method.PERCENTAGE,
                List.of(portion(3, "33.3334"), portion(2, "33.3333"), portion(1, "33.3333"))))
                .containsExactly(share(1, "0.01"), share(2, "0.00"), share(3, "0.01"));
    }

    @Test
    void rejectsInvalidAmountDuplicateMembersAndInvalidSums() {
        assertThatIllegalArgumentException().isThrownBy(() -> GroupMoney.split(BigDecimal.ZERO, GroupMoney.Method.EQUAL, List.of(portion(1, null))));
        assertThatIllegalArgumentException().isThrownBy(() -> GroupMoney.split(BigDecimal.ONE, GroupMoney.Method.EQUAL, List.of(portion(1, null), portion(1, null))));
        assertThatIllegalArgumentException().isThrownBy(() -> GroupMoney.split(BigDecimal.ONE, GroupMoney.Method.PERCENTAGE, List.of(portion(1, "99.99"))));
        assertThatIllegalArgumentException().isThrownBy(() -> GroupMoney.split(BigDecimal.ONE, GroupMoney.Method.EXACT, List.of(portion(1, "1.01"))));
    }

    @Test
    void greedyTransfersClearBalancedDebtsWithDeterministicTies() {
        var recorded = Map.of(1L, money("-10"), 2L, money("-10"), 3L, money("15"), 4L, money("5"));
        var suggestions = GroupMoney.suggestions(recorded);
        assertThat(suggestions).containsExactly(new GroupMoney.Repayment(1, 3, money("10")),
                new GroupMoney.Repayment(2, 3, money("5")), new GroupMoney.Repayment(2, 4, money("5")));
        var remaining = new LinkedHashMap<>(recorded);
        for (var payment : suggestions) {
            remaining.merge(payment.payer(), payment.amount(), BigDecimal::add);
            remaining.merge(payment.recipient(), payment.amount().negate(), BigDecimal::add);
        }
        assertThat(remaining.values()).allMatch(value -> value.signum() == 0);
        assertThat(GroupMoney.suggestions(remaining)).isEmpty();
        assertThatIllegalStateException().isThrownBy(() -> GroupMoney.suggestions(Map.of(1L, BigDecimal.ONE)));
    }

    private static GroupMoney.Portion portion(long user, String amount) {
        return new GroupMoney.Portion(user, amount == null ? null : money(amount));
    }

    private static GroupMoney.Share share(long user, String amount) {
        return new GroupMoney.Share(user, money(amount));
    }

    private static BigDecimal money(String text) { return new BigDecimal(text); }
}
