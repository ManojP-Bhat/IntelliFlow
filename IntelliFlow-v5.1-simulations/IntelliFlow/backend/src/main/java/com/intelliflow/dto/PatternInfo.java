package com.intelliflow.dto;

/** One detected DSA pattern, with a student-friendly reason. */
public record PatternInfo(String name, String reason, String analysisType) {
}
