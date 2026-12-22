package com.bank.onboarding.onboardingservice.features.accountopening.tracking;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Stops guessing: 5 failed lookups per client in 15 minutes → blocked until the window ends.
// In memory = fine for one server; can move to the API gateway later.
@Component
public class TrackingAttemptLimiter {

    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(Instant start, int failures) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public boolean isBlocked(String clientKey) {
        Window window = windows.get(clientKey);
        return window != null
                && !isExpired(window, Instant.now())
                && window.failures() >= MAX_FAILURES;
    }

    public void recordFailure(String clientKey) {
        Instant now = Instant.now();
        windows.compute(clientKey, (key, window) ->
                window == null || isExpired(window, now)
                        ? new Window(now, 1)
                        : new Window(window.start(), window.failures() + 1));

        // Keep memory small: drop old windows once the map gets big
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> isExpired(window, now));
        }
    }

    private boolean isExpired(Window window, Instant now) {
        return window.start().plus(WINDOW).isBefore(now);
    }
}
