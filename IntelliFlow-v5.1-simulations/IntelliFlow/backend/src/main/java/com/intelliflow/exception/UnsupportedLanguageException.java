package com.intelliflow.exception;

/** Thrown for a specific, expected problem; GlobalExceptionHandler turns it into a clean JSON response. */
public class UnsupportedLanguageException extends RuntimeException {
    public UnsupportedLanguageException(String message) {
        super(message);
    }
    public UnsupportedLanguageException(String message, Throwable cause) {
        super(message, cause);
    }
}
