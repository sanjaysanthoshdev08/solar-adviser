package com.solaradviser.auth.dto;

import java.time.Instant;

import com.solaradviser.user.User;

public record UserResponse(long id, String username, String name, String role, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.id(), user.username(), user.name(), user.role().name(), user.createdAt());
    }
}
