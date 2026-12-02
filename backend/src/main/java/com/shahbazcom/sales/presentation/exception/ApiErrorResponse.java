package com.shahbazcom.sales.presentation.exception;

import java.time.Instant;

/** Standard error envelope for every non-2xx response (see docs/API_SPECIFICATION.md). */
public record ApiErrorResponse(
        Instant timestamp, int status, String error, String message, String path) {

    public static ApiErrorResponse of(int status, String error, String message, String path) {
        return new ApiErrorResponse(Instant.now(), status, error, message, path);
    }
}
