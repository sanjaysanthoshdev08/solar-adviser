package com.solaradviser.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "User name is required")
        @Size(max = 30)
        String username,

        @NotBlank(message = "Password is required")
        @Size(max = 72)
        String password,

        /** "Remember me": keep the session after the browser closes. Missing means true. */
        Boolean rememberMe) {

    public boolean remember() {
        return rememberMe == null || rememberMe;
    }
}
