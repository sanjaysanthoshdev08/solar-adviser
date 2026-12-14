package com.solaradviser.user;

import java.time.Instant;

public record User(
        long id,
        String username,
        String name,
        String passwordHash,
        Role role,
        boolean enabled,
        Instant createdAt) {
}
