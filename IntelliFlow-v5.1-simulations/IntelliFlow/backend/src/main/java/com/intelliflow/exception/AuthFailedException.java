package com.intelliflow.exception;

/** Thrown for a specific, expected problem; GlobalExceptionHandler turns it into a clean JSON response. */
public class AuthFailedException extends RuntimeException {
    public AuthFailedException(String message) {
        super(message);
    }
    public AuthFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
