package com.solaradviser.common;

import java.time.Instant;
import java.util.List;

/**
 * The single JSON error shape returned by every endpoint, e.g.
 * {"timestamp":"...","status":400,"error":"Bad Request","code":"VALIDATION_FAILED",
 *  "message":"...","path":"/api/v1/auth/register","fieldErrors":[{"field":"username","message":"..."}]}
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {}
}
