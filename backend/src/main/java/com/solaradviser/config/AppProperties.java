package com.solaradviser.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed view of the "app.*" settings in application.yml (all fed by environment variables). */
@ConfigurationProperties("app")
public record AppProperties(Jwt jwt, Cors cors, Cookie cookie, LoginRateLimit loginRateLimit, Admin admin, Ocr ocr) {

    /** Folder with Tesseract language data (eng.traineddata) for reading photos of bills. */
    public record Ocr(String tessdataPath) {}

    /** User names that get the ADMIN role (ADMIN_USERNAMES, comma-separated). */
    public record Admin(List<String> usernames) {}

    public record Jwt(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Cookie(boolean secure) {}

    public record LoginRateLimit(int maxFailures, Duration window) {}
}
