package com.intelliflow.exception;

/** Thrown for a specific, expected problem; GlobalExceptionHandler turns it into a clean JSON response. */
public class AnalysisException extends RuntimeException {
    public AnalysisException(String message) {
        super(message);
    }
    public AnalysisException(String message, Throwable cause) {
        super(message, cause);
    }
}
