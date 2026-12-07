package org.sid.beneficiaryservice.exceptions;

import org.springframework.http.HttpStatus;

import java.time.Instant;

/** Uniform JSON error body: {@code {"status":400,"error":"Bad Request","message":"...","timestamp":"..."}}. */
public record ApiError(int status, String error, String message, Instant timestamp) {

    public static ApiError of(HttpStatus status, String message) {
        return new ApiError(status.value(), status.getReasonPhrase(), message, Instant.now());
    }
}
