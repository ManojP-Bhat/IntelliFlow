package com.intelliflow.exception;

/** Thrown when a caller asks the assistant too many questions in a short time (HTTP 429). */
public class TooManyRequestsException extends RuntimeException {
    public TooManyRequestsException(String message) {
        super(message);
    }
}
