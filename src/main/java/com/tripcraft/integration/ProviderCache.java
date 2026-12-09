package com.tripcraft.integration;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.function.Supplier;
import org.springframework.web.client.RestClientResponseException;

public final class ProviderCache<K, V> {
    public enum State { AVAILABLE, STALE, DISABLED, RATE_LIMITED, UNAVAILABLE }

    public record Result<V>(State state, V value, Instant fetchedAt) {
        public static <V> Result<V> disabled() {
            return new Result<>(State.DISABLED, null, null);
        }

        public static <V> Result<V> unavailable() {
            return new Result<>(State.UNAVAILABLE, null, null);
        }
    }

    private final Clock clock;
    private final Duration interval;
    private final Duration fresh;
    private final Duration retention;
    private final int dailyLimit;
    private final LinkedHashMap<K, Result<V>> cache = new LinkedHashMap<>(16, .75f, true);
    private Instant next = Instant.EPOCH;
    private Instant reset = Instant.EPOCH;
    private int requests;
    private boolean busy;

    public ProviderCache(Clock clock, Duration interval, Duration fresh, Duration retention, int dailyLimit) {
        this.clock = clock;
        this.interval = interval;
        this.fresh = fresh;
        this.retention = retention;
        this.dailyLimit = dailyLimit;
    }

    public Result<V> fetch(K key, Supplier<V> request) {
        Result<V> previous;
        synchronized (this) {
            Instant now = clock.instant();
            previous = cache.get(key);
            if (previous != null && previous.fetchedAt().plus(fresh).isAfter(now)) {
                return previous;
            }
            if (!now.isBefore(reset)) {
                reset = now.plus(Duration.ofDays(1));
                requests = 0;
            }
            if (busy || now.isBefore(next) || requests >= dailyLimit) {
                return fallback(previous, State.RATE_LIMITED);
            }
            busy = true;
            requests++;
            next = now.plus(interval);
        }
        try {
            V value = request.get();
            if (value == null) {
                return fallback(previous, State.UNAVAILABLE);
            }
            var result = new Result<>(State.AVAILABLE, value, clock.instant());
            synchronized (this) {
                if (!retention.isZero()) {
                    cache.put(key, result);
                    if (cache.size() > 128) {
                        cache.pollFirstEntry();
                    }
                }
            }
            return result;
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 429 || error.getStatusCode().value() == 503) {
                var headers = error.getResponseHeaders();
                synchronized (this) {
                    Instant retry = retryAt(headers == null ? null : headers.getFirst("Retry-After"), clock.instant());
                    if (retry.isAfter(next)) {
                        next = retry;
                    }
                }
                return fallback(previous, error.getStatusCode().value() == 429 ? State.RATE_LIMITED : State.UNAVAILABLE);
            }
            return fallback(previous, State.UNAVAILABLE);
        } catch (org.springframework.web.client.RestClientException | IllegalArgumentException invalid) {
            return fallback(previous, State.UNAVAILABLE);
        } finally {
            synchronized (this) {
                busy = false;
            }
        }
    }

    public synchronized V freshValue(K key) {
        var current = cache.get(key);
        return current != null && current.fetchedAt().plus(fresh).isAfter(clock.instant()) ? current.value() : null;
    }

    private Result<V> fallback(Result<V> previous, State failure) {
        return previous != null && previous.fetchedAt().plus(retention).isAfter(clock.instant())
                ? new Result<>(State.STALE, previous.value(), previous.fetchedAt())
                : new Result<>(failure, null, null);
    }

    private static Instant retryAt(String header, Instant now) {
        if (header != null) {
            try {
                return now.plusSeconds(Math.clamp(Long.parseLong(header), 1, 86400));
            } catch (NumberFormatException ignored) {
                try {
                    var date = ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                    return date.isAfter(now.plusSeconds(86400)) ? now.plusSeconds(86400) : date;
                } catch (java.time.DateTimeException invalid) {
                    // Fall back to the ordinary cooldown for malformed headers.
                }
            }
        }
        return now.plusSeconds(60);
    }
}
