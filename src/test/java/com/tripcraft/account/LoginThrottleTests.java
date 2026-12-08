package com.tripcraft.account;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;

class LoginThrottleTests {
    @Test
    void limitsAnIdentifierAcrossSourcesAndResetsAfterTheWindow() {
        var clock = new TestClock();
        var throttle = new LoginThrottle(clock);
        for (int i = 0; i < 8; i++) {
            throttle.attempt("source-" + i, "owner@example.test");
        }
        assertThatThrownBy(() -> throttle.attempt("source-8", "owner@example.test"))
                .isInstanceOf(BadCredentialsException.class);
        clock.now = clock.now.plusSeconds(600);
        assertThatCode(() -> throttle.attempt("source-8", "owner@example.test")).doesNotThrowAnyException();
    }

    @Test
    void limitsOneSourceAcrossIdentifiersAndClearsSuccessfulIdentifierOnly() {
        var throttle = new LoginThrottle(new TestClock());
        for (int i = 0; i < 40; i++) {
            throttle.attempt("shared-source", "account-" + i);
            throttle.authenticated("account-" + i);
        }
        assertThatThrownBy(() -> throttle.attempt("shared-source", "fresh-account"))
                .isInstanceOf(BadCredentialsException.class);
        assertThatCode(() -> throttle.attempt("other-source", "fresh-account")).doesNotThrowAnyException();
    }

    @Test
    void enforcesBcryptByteLimitForMultibytePasswords() {
        org.assertj.core.api.Assertions.assertThat(PasswordRules.acceptable("é".repeat(36))).isTrue();
        org.assertj.core.api.Assertions.assertThat(PasswordRules.acceptable("é".repeat(37))).isFalse();
    }

    private static final class TestClock extends Clock {
        private Instant now = Instant.EPOCH;
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
    }
}
