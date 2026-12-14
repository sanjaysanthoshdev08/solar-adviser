package com.solaradviser.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 100, message = "Full name must be at most 100 characters")
        String name,

        @NotBlank(message = "User name is required")
        @Size(min = 3, max = 30, message = "User name must be 3 to 30 characters")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$",
                message = "User name can only use letters, numbers, dots, dashes and underscores")
        String username,

        // BCrypt only uses the first 72 bytes, so longer passwords are rejected rather than silently truncated.
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
        String password,

        /** "Remember me": keep the session after the browser closes. Missing means true. */
        Boolean rememberMe) {

    public boolean remember() {
        return rememberMe == null || rememberMe;
    }
}
