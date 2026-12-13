package com.intelliflow.exception;

/** Thrown for a specific, expected problem; GlobalExceptionHandler turns it into a clean JSON response. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
    public ResourceNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
