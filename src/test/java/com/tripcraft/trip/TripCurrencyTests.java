package com.tripcraft.trip;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class TripCurrencyTests {

    @ParameterizedTest
    @CsvSource({"IN,INR", "JP,USD", "IT,USD", "AE,USD", "GB,USD", "US,USD", "SG,USD"})
    void selectsCurrencyFromIsoCountry(String code, TripCurrency expected) {
        assertThat(TripCurrency.forCountry(code)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "in", "IND", "ZZ"})
    void rejectsInvalidOrMissingCountry(String code) {
        assertThatIllegalArgumentException().isThrownBy(() -> TripCurrency.forCountry(code));
    }

    @ParameterizedTest
    @CsvSource({
            "INR,500,₹500", "INR,15000,'₹15,000'", "INR,125000.5,'₹1,25,000.50'",
            "INR,10000000.01,'₹1,00,00,000.01'", "INR,-10500.50,'−₹10,500.50'",
            "INR,0,₹0", "USD,500,$500", "USD,125000.25,'$125,000.25'",
            "USD,-1500,'−$1,500'", "USD,0,$0"
    })
    void formatsAmountsWithoutUsingBrowserLocale(TripCurrency currency, String amount, String label) {
        assertThat(currency.format(new BigDecimal(amount))).isEqualTo(label);
    }
}
