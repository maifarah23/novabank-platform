package com.bank.onboarding.onboardingservice.features.accountopening.resume;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class ResumeOtpRequestLimiter {

    private static final int MAX_REQUESTS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(Instant start, int requests) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public boolean allowRequest(String clientKey, String endpointKey) {
        return allowRequest(clientKey, endpointKey, MAX_REQUESTS);
    }

    public boolean allowRequest(String clientKey, String endpointKey, int maxRequests) {
        Objects.requireNonNull(clientKey, "Client key is required");
        Objects.requireNonNull(endpointKey, "Endpoint key is required");
        if (clientKey.isBlank()) {
            throw new IllegalArgumentException("Client key must not be blank");
        }
        if (endpointKey.isBlank()) {
            throw new IllegalArgumentException("Endpoint key must not be blank");
        }

        Instant now = Instant.now();
        AtomicBoolean allowed = new AtomicBoolean();
        String bucketKey = endpointKey + "|" + clientKey;
        windows.compute(bucketKey, (key, window) -> {
            if (window == null || isExpired(window, now)) {
                allowed.set(true);
                return new Window(now, 1);
            }
            if (window.requests() >= maxRequests) {
                return window;
            }

            allowed.set(true);
            return new Window(window.start(), window.requests() + 1);
        });

        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> isExpired(window, now));
        }
        return allowed.get();
    }

    private boolean isExpired(Window window, Instant now) {
        return !window.start().plus(WINDOW).isAfter(now);
    }
}
