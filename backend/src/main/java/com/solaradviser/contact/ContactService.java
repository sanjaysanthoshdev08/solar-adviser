package com.solaradviser.contact;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.solaradviser.common.TooManyRequestsException;

@Service
public class ContactService {

    /** Returned to the website after a message is saved. */
    public record Saved(long id, Instant createdAt) {}

    // Simple spam guard: at most this many messages per client IP within the window.
    // In-memory: resets on restart and is per instance.
    private static final int MAX_PER_WINDOW = 5;
    private static final Duration WINDOW = Duration.ofMinutes(10);

    private final JdbcTemplate jdbc;
    private final Map<String, Deque<Instant>> recent = new ConcurrentHashMap<>();

    public ContactService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Saved save(ContactRequest req, Long userId, String clientIp) {
        checkRate(clientIp);
        return jdbc.queryForObject(
                "INSERT INTO contact_messages (name, phone, email, message, user_id) VALUES (?, ?, ?, ?, ?) "
                        + "RETURNING id, created_at",
                (rs, i) -> new Saved(rs.getLong("id"), rs.getTimestamp("created_at").toInstant()),
                req.name().trim(), trimToNull(req.phone()), trimToNull(req.email()), req.message().trim(), userId);
    }

    private void checkRate(String clientIp) {
        Instant now = Instant.now();
        Deque<Instant> times = recent.computeIfAbsent(clientIp, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst().isBefore(now.minus(WINDOW))) {
                times.pollFirst();
            }
            if (times.size() >= MAX_PER_WINDOW) {
                long retryAfter = Math.max(1, Duration.between(now, times.peekFirst().plus(WINDOW)).toSeconds());
                throw new TooManyRequestsException("TOO_MANY_MESSAGES",
                        "You have sent several messages already. Please try again in a few minutes.", retryAfter);
            }
            times.addLast(now);
        }
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
