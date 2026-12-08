package com.tripcraft.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.springframework.security.authentication.BadCredentialsException;

final class LoginThrottle {
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final int MAX_KEYS = 4096;
    private final Map<String, Window> sources = new HashMap<>();
    private final Map<String, Window> identifiers = new HashMap<>();
    private final Clock clock;

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    synchronized void attempt(String source, String identifier) {
        Instant now = clock.instant();
        // Reserve before BCrypt so concurrent attempts cannot pass the same quota.
        take(sources, source, 40, now);
        take(identifiers, identifier, 8, now);
    }

    synchronized void authenticated(String identifier) {
        identifiers.remove(identifier);
    }

    private static void take(Map<String, Window> attempts, String key, int limit, Instant now) {
        Window current = attempts.get(key);
        if (current == null || !now.isBefore(current.expires())) {
            if (attempts.size() >= MAX_KEYS) {
                attempts.values().removeIf(window -> !now.isBefore(window.expires()));
                if (attempts.size() >= MAX_KEYS) {
                    throw new BadCredentialsException("Sign-in unavailable");
                }
            }
            current = new Window(now.plus(WINDOW), 0);
        }
        if (current.count() >= limit) {
            throw new BadCredentialsException("Sign-in unavailable");
        }
        attempts.put(key, new Window(current.expires(), current.count() + 1));
    }

    private record Window(Instant expires, int count) {
    }
}
