package com.solaradviser.auth.dto;

/** Returned by register, login and refresh. The refresh token travels separately in an httpOnly cookie. */
public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
}
