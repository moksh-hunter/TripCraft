package com.tripcraft.settlement;

import com.tripcraft.trip.TripInputs;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class GroupMoney {
    public enum Method { EQUAL, EXACT, PERCENTAGE, SELECTED }

    public record Portion(long user, BigDecimal input) { }
    public record Share(long user, BigDecimal amount) { }
    public record Repayment(long payer, long recipient, BigDecimal amount) { }
    private record Quota(long user, BigInteger floor, BigDecimal remainder) { }

    private GroupMoney() { }

    public static List<Share> split(BigDecimal amount, Method method, List<Portion> submitted) {
        amount = TripInputs.amount(amount);
        if (amount.signum() == 0 || method == null || submitted.isEmpty() || submitted.size() > 50
                || submitted.stream().map(Portion::user).distinct().count() != submitted.size()) {
            throw new IllegalArgumentException("Enter an expense above zero and choose distinct trip participants.");
        }
        var ordered = submitted.stream().sorted(Comparator.comparingLong(Portion::user)).toList();
        if (method == Method.EXACT) {
            var result = ordered.stream().map(item -> new Share(item.user(), TripInputs.amount(item.input()))).toList();
            BigDecimal total = result.stream().map(Share::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (total.compareTo(amount) != 0) throw new IllegalArgumentException("Exact shares must add up to the expense.");
            return result;
        }
        BigInteger minor = amount.unscaledValue();
        if (method == Method.PERCENTAGE) {
            return percentages(minor, ordered);
        }
        var quotient = minor.divideAndRemainder(BigInteger.valueOf(ordered.size()));
        List<Share> result = new ArrayList<>();
        for (int index = 0; index < ordered.size(); index++) {
            var share = index < quotient[1].intValueExact() ? quotient[0].add(BigInteger.ONE) : quotient[0];
            result.add(new Share(ordered.get(index).user(), new BigDecimal(share, 2)));
        }
        return List.copyOf(result);
    }

    private static List<Share> percentages(BigInteger minor, List<Portion> ordered) {
        BigDecimal percentTotal = BigDecimal.ZERO;
        BigInteger floorTotal = BigInteger.ZERO;
        List<Quota> quotas = new ArrayList<>();
        for (var item : ordered) {
            var percent = item.input();
            if (percent == null || percent.signum() < 0 || percent.compareTo(BigDecimal.valueOf(100)) > 0
                    || percent.stripTrailingZeros().scale() > 4) {
                throw new IllegalArgumentException("Enter percentages from 0 to 100 with at most four decimal places.");
            }
            percentTotal = percentTotal.add(percent);
            BigDecimal exact = new BigDecimal(minor).multiply(percent).movePointLeft(2);
            BigInteger floor = exact.setScale(0, RoundingMode.DOWN).toBigIntegerExact();
            floorTotal = floorTotal.add(floor);
            quotas.add(new Quota(item.user(), floor, exact.subtract(new BigDecimal(floor))));
        }
        if (percentTotal.compareTo(BigDecimal.valueOf(100)) != 0) {
            throw new IllegalArgumentException("Percentages must total exactly 100.");
        }
        quotas.sort(Comparator.comparing(Quota::remainder).reversed().thenComparingLong(Quota::user));
        int residue = minor.subtract(floorTotal).intValueExact();
        List<Share> result = new ArrayList<>();
        for (var quota : quotas) {
            var share = residue-- > 0 ? quota.floor().add(BigInteger.ONE) : quota.floor();
            result.add(new Share(quota.user(), new BigDecimal(share, 2)));
        }
        result.sort(Comparator.comparingLong(Share::user));
        return List.copyOf(result);
    }

    public static List<Repayment> suggestions(Map<Long, BigDecimal> balances) {
        if (balances.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add).signum() != 0) {
            throw new IllegalStateException("Group balances do not conserve the ledger total.");
        }
        List<Share> debtors = sorted(balances, -1);
        List<Share> creditors = sorted(balances, 1);
        var remaining = new LinkedHashMap<>(balances);
        List<Repayment> transfers = new ArrayList<>();
        for (int d = 0, c = 0; d < debtors.size() && c < creditors.size();) {
            long debtor = debtors.get(d).user();
            long creditor = creditors.get(c).user();
            var owed = remaining.get(debtor).negate();
            var due = remaining.get(creditor);
            var amount = owed.min(due);
            transfers.add(new Repayment(debtor, creditor, amount));
            remaining.put(debtor, amount.subtract(owed));
            remaining.put(creditor, due.subtract(amount));
            if (amount.compareTo(owed) == 0) d++;
            if (amount.compareTo(due) == 0) c++;
        }
        return List.copyOf(transfers);
    }

    private static List<Share> sorted(Map<Long, BigDecimal> balances, int sign) {
        return balances.entrySet().stream().filter(row -> row.getValue().signum() == sign)
                .map(row -> new Share(row.getKey(), row.getValue().abs()))
                .sorted(Comparator.comparing(Share::amount).reversed().thenComparingLong(Share::user)).toList();
    }
}
