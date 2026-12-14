package com.solaradviser.contact;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import com.solaradviser.common.ApiException;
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

    /** A saved message as the admin page shows it. username is set when the sender was signed in. */
    public record Message(long id, String name, String phone, String email, String message, String username,
                          Instant createdAt, Instant handledAt) {}

    public enum Status {
        OPEN, HANDLED, ALL;

        public static Status from(String value) {
            try {
                return Status.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_STATUS", "status must be open, handled or all.");
            }
        }
    }

    private static final String SELECT_MESSAGE =
            "SELECT m.id, m.name, m.phone, m.email, m.message, u.username, m.created_at, m.handled_at "
                    + "FROM contact_messages m LEFT JOIN users u ON u.id = m.user_id ";

    private static final RowMapper<Message> MESSAGE_MAPPER = (rs, i) -> new Message(
            rs.getLong("id"), rs.getString("name"), rs.getString("phone"), rs.getString("email"),
            rs.getString("message"), rs.getString("username"), rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("handled_at") == null ? null : rs.getTimestamp("handled_at").toInstant());

    /** Newest first; at most 500 so the page stays fast. */
    public List<Message> list(Status status) {
        String where = switch (status) {
            case OPEN -> "WHERE m.handled_at IS NULL ";
            case HANDLED -> "WHERE m.handled_at IS NOT NULL ";
            case ALL -> "";
        };
        return jdbc.query(SELECT_MESSAGE + where + "ORDER BY m.created_at DESC, m.id DESC LIMIT 500", MESSAGE_MAPPER);
    }

    public Message setHandled(long id, boolean handled) {
        int changed = jdbc.update(
                "UPDATE contact_messages SET handled_at = CASE WHEN ? THEN coalesce(handled_at, now()) END WHERE id = ?",
                handled, id);
        if (changed == 0) {
            throw notFound();
        }
        return jdbc.queryForObject(SELECT_MESSAGE + "WHERE m.id = ?", MESSAGE_MAPPER, id);
    }

    public void delete(long id) {
        if (jdbc.update("DELETE FROM contact_messages WHERE id = ?", id) == 0) {
            throw notFound();
        }
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "MESSAGE_NOT_FOUND", "This message does not exist (any more).");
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
