package com.solaradviser.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.solaradviser.common.ApiException;
import com.solaradviser.config.AppProperties;

/**
 * Opaque refresh tokens, stored as SHA-256 hashes. Each refresh rotates the token; presenting an
 * already-used token is treated as theft and revokes every session of that user.
 */
@Service
public class RefreshTokenService {

    /** persistent = "Remember me": the cookie survives closing the browser. */
    public record IssuedToken(String value, Instant expiresAt, boolean persistent) {}

    /** What a successfully consumed token belonged to. */
    public record Consumed(long userId, boolean persistent) {}

    private record StoredToken(long id, long userId, Instant expiresAt, Instant revokedAt, boolean persistent) {}

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final AppProperties props;

    public RefreshTokenService(JdbcTemplate jdbc, AppProperties props) {
        this.jdbc = jdbc;
        this.props = props;
    }

    public IssuedToken issue(long userId, boolean persistent) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = Instant.now().plus(props.jwt().refreshTokenTtl());
        jdbc.update("INSERT INTO refresh_tokens (user_id, token_hash, expires_at, persistent) VALUES (?, ?, ?, ?)",
                userId, hash(value), Timestamp.from(expiresAt), persistent);
        return new IssuedToken(value, expiresAt, persistent);
    }

    /** Validates and consumes the token. Returns the user it belonged to and whether it was persistent. */
    @Transactional(noRollbackFor = ApiException.class)
    public Consumed consume(String value) {
        StoredToken token = findForUpdate(value);
        if (token == null) {
            throw invalid();
        }
        if (token.revokedAt() != null) {
            revokeAllForUser(token.userId());
            throw invalid();
        }
        if (token.expiresAt().isBefore(Instant.now())) {
            throw invalid();
        }
        jdbc.update("UPDATE refresh_tokens SET revoked_at = now() WHERE id = ?", token.id());
        return new Consumed(token.userId(), token.persistent());
    }

    public void revoke(String value) {
        jdbc.update("UPDATE refresh_tokens SET revoked_at = now() WHERE token_hash = ? AND revoked_at IS NULL",
                hash(value));
    }

    public void revokeAllForUser(long userId) {
        jdbc.update("UPDATE refresh_tokens SET revoked_at = now() WHERE user_id = ? AND revoked_at IS NULL", userId);
    }

    private StoredToken findForUpdate(String value) {
        // FOR UPDATE: two parallel refreshes with the same token cannot both succeed.
        List<StoredToken> rows = jdbc.query(
                "SELECT id, user_id, expires_at, revoked_at, persistent FROM refresh_tokens WHERE token_hash = ? FOR UPDATE",
                (rs, i) -> new StoredToken(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getTimestamp("expires_at").toInstant(),
                        rs.getTimestamp("revoked_at") == null ? null : rs.getTimestamp("revoked_at").toInstant(),
                        rs.getBoolean("persistent")),
                hash(value));
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Session expired. Please log in again.");
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
