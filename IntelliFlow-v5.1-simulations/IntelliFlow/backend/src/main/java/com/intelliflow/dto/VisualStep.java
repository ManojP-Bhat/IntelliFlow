package com.intelliflow.dto;

/** One box in the Input -> Processing -> Steps -> Output learning diagram. */
public record VisualStep(String stage, String description) {
}
