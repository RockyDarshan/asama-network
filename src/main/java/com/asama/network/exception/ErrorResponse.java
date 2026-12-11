package com.asama.network.exception;

import org.springframework.http.HttpStatus;

import java.time.Instant;

/** Uniform error body for every failure (also written by ApiKeyAuthFilter, which runs before controller advice). */
public record ErrorResponse(Instant timestamp, int status, String error, String message, String path) {
    public static ErrorResponse of(HttpStatus status, String message, String path) {
        return new ErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(), message, path);
    }
}
