package com.solaradviser.auth;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.solaradviser.admin.AdminAccounts;
import com.solaradviser.auth.dto.AuthResponse;
import com.solaradviser.auth.dto.LoginRequest;
import com.solaradviser.auth.dto.RegisterRequest;
import com.solaradviser.auth.dto.UserResponse;
import com.solaradviser.common.ApiException;
import com.solaradviser.user.Role;
import com.solaradviser.user.User;
import com.solaradviser.user.UserRepository;

@Service
public class AuthService {

    /** Result of a successful authentication: the JSON body plus the refresh token for the cookie. */
    public record AuthResult(AuthResponse response, RefreshTokenService.IssuedToken refreshToken) {}

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenService accessTokens;
    private final RefreshTokenService refreshTokens;
    private final LoginAttemptService loginAttempts;
    private final AdminAccounts adminAccounts;
    // Compared against when the user name is unknown, so response time does not reveal which user names exist.
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, AccessTokenService accessTokens,
                       RefreshTokenService refreshTokens, LoginAttemptService loginAttempts,
                       AdminAccounts adminAccounts) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.loginAttempts = loginAttempts;
        this.adminAccounts = adminAccounts;
        this.dummyHash = passwordEncoder.encode("timing-equaliser-not-a-real-password");
    }

    @Transactional
    public AuthResult register(RegisterRequest req) {
        String username = normalizeUsername(req.username());
        if (req.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_TOO_LONG", "Password is too long.");
        }
        if (users.existsByUsername(username)) {
            throw usernameTaken();
        }
        User user;
        try {
            user = users.insert(username, req.name().trim(), passwordEncoder.encode(req.password()),
                    adminAccounts.isAdmin(username) ? Role.ADMIN : Role.USER);
        } catch (DuplicateKeyException e) {
            throw usernameTaken(); // lost a race with a concurrent registration
        }
        return issueTokens(user, req.remember());
    }

    @Transactional
    public AuthResult login(LoginRequest req, String clientIp) {
        String username = normalizeUsername(req.username());
        String attemptKey = clientIp + "|" + username;
        loginAttempts.checkAllowed(attemptKey);

        Optional<User> user = users.findByUsername(username);
        boolean passwordOk = passwordEncoder.matches(req.password(), user.map(User::passwordHash).orElse(dummyHash));
        if (user.isEmpty() || !passwordOk) {
            loginAttempts.recordFailure(attemptKey);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "User name or password is incorrect.");
        }
        if (!user.get().enabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "This account is disabled.");
        }
        loginAttempts.reset(attemptKey);
        return issueTokens(user.get(), req.remember());
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Session expired. Please log in again.");
        }
        RefreshTokenService.Consumed consumed = refreshTokens.consume(refreshToken);
        User user = users.findById(consumed.userId())
                .filter(User::enabled)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN",
                        "Session expired. Please log in again."));
        // The new session keeps the "Remember me" choice of the one it replaces.
        return issueTokens(user, consumed.persistent());
    }

    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokens.revoke(refreshToken);
        }
    }

    public UserResponse me(long userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "User no longer exists."));
    }

    private AuthResult issueTokens(User user, boolean persistent) {
        AuthResponse body = new AuthResponse(accessTokens.create(user), "Bearer", accessTokens.ttlSeconds(),
                UserResponse.from(user));
        return new AuthResult(body, refreshTokens.issue(user.id(), persistent));
    }

    private static ApiException usernameTaken() {
        return new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "This user name is already taken.");
    }

    private static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
