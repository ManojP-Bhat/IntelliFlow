package com.intelliflow.dto;

/**
 * Body of POST /api/reviews/analyze.
 * "language" is a String on purpose, so we can return a clean
 * "Unsupported language" message instead of a JSON parsing error.
 * "useAi" is the student's choice for this review: false = skip the optional AI feedback.
 * null (older clients) means "use AI if the server has it switched on".
 */
public record AnalyzeRequest(String language, String code, String problemTitle, Boolean useAi) {

    /** Request without an AI choice (AI is used if it is configured). */
    public AnalyzeRequest(String language, String code, String problemTitle) {
        this(language, code, problemTitle, null);
    }

    public boolean wantsAi() {
        return !Boolean.FALSE.equals(useAi);
    }
}
