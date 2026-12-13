package com.intelliflow.dto;

import java.util.List;

/** Optional AI-generated feedback. enabled=false means AI was off or failed (analysis still works). */
public record AiInsight(boolean enabled, String label, String message, List<String> suggestions) {
}
