package com.asama.network.exception;

import org.springframework.http.HttpStatus;

/** One exception type carrying an HTTP status; GlobalExceptionHandler turns it into a JSON error. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }
}
