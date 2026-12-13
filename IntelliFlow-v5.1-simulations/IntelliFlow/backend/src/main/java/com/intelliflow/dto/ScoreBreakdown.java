package com.intelliflow.dto;

/** Part scores (0-100) and the overall score. */
public record ScoreBreakdown(int codeQuality, int complexity, int readability, int dsaUsage, int overall) {
}
