package com.solaradviser.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.solaradviser.common.TooManyRequestsException;
import com.solaradviser.config.AppProperties;

/**
 * Limits failed logins per (client IP + user name) within a time window.
 * In-memory: resets on restart and is per instance. Move to the database or Redis when running
 * more than one backend instance.
 */
@Service
public class LoginAttemptService {

    private record Failures(int count, Instant windowStart) {}

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();
    private final int maxFailures;
    private final Duration window;

    public LoginAttemptService(AppProperties props) {
        this.maxFailures = props.loginRateLimit().maxFailures();
        this.window = props.loginRateLimit().window();
    }

    public void checkAllowed(String key) {
        Failures f = failures.get(key);
        if (f == null) {
            return;
        }
        Instant windowEnd = f.windowStart().plus(window);
        Instant now = Instant.now();
        if (now.isAfter(windowEnd)) {
            failures.remove(key, f);
            return;
        }
        if (f.count() >= maxFailures) {
            long retryAfter = Math.max(1, Duration.between(now, windowEnd).toSeconds());
            throw new TooManyRequestsException("TOO_MANY_LOGIN_ATTEMPTS",
                    "Too many failed login attempts. Try again in " + Math.ceilDiv(retryAfter, 60) + " minute(s).",
                    retryAfter);
        }
    }

    public void recordFailure(String key) {
        Instant now = Instant.now();
        failures.compute(key, (k, f) -> (f == null || now.isAfter(f.windowStart().plus(window)))
                ? new Failures(1, now)
                : new Failures(f.count() + 1, f.windowStart()));
        if (failures.size() > CLEANUP_THRESHOLD) {
            failures.entrySet().removeIf(e -> now.isAfter(e.getValue().windowStart().plus(window)));
        }
    }

    public void reset(String key) {
        failures.remove(key);
    }
}
