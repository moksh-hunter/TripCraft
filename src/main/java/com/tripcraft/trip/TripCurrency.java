package com.tripcraft.trip;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Locale;
import java.util.Set;

public enum TripCurrency {
    INR("₹", 2),
    USD("$", 3);

    private static final Set<String> COUNTRIES = Set.of(Locale.getISOCountries());

    private final Currency unit = Currency.getInstance(name());
    private final String symbol;
    private final int groupSize;

    TripCurrency(String symbol, int groupSize) {
        this.symbol = symbol;
        this.groupSize = groupSize;
    }

    public static TripCurrency forCountry(String countryCode) {
        if (countryCode == null || !COUNTRIES.contains(countryCode)) {
            throw new IllegalArgumentException("Destination country must be an uppercase ISO 3166-1 alpha-2 code");
        }
        return "IN".equals(countryCode) ? INR : USD;
    }

    public String format(BigDecimal amount) {
        var rounded = amount.setScale(unit.getDefaultFractionDigits(), RoundingMode.HALF_UP);
        var plain = rounded.abs().toPlainString();
        int decimalPoint = plain.indexOf('.');
        String digits = plain.substring(0, decimalPoint);
        String decimals = rounded.stripTrailingZeros().scale() > 0 ? plain.substring(decimalPoint) : "";
        return (rounded.signum() < 0 ? "−" : "") + symbol + group(digits) + decimals;
    }

    private String group(String digits) {
        int end = Math.max(0, digits.length() - 3);
        var grouped = new StringBuilder(digits.substring(end));
        while (end > 0) {
            int start = Math.max(0, end - groupSize);
            grouped.insert(0, ',').insert(0, digits.substring(start, end));
            end = start;
        }
        return grouped.toString();
    }
}
