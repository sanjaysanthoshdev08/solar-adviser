package com.solaradviser.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed view of the "app.*" settings in application.yml (all fed by environment variables). */
@ConfigurationProperties("app")
public record AppProperties(Jwt jwt, Cors cors, Cookie cookie, LoginRateLimit loginRateLimit) {

    public record Jwt(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Cookie(boolean secure) {}

    public record LoginRateLimit(int maxFailures, Duration window) {}
}
