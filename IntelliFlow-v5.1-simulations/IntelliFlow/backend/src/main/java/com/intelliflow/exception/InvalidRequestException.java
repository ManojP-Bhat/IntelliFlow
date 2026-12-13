package com.intelliflow.exception;

/** Thrown for a specific, expected problem; GlobalExceptionHandler turns it into a clean JSON response. */
public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message);
    }
    public InvalidRequestException(String message, Throwable cause) {
        super(message, cause);
    }
}
