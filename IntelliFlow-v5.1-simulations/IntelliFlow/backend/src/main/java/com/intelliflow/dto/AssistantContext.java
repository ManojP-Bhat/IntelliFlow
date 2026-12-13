package com.intelliflow.dto;

import java.util.List;

/**
 * What the student is looking at when the doubt is asked.
 *   type = "review"  -> a review result (language, scores, patterns, issues ...)
 *   type = "concept" -> a Learning Mode lesson (concept)
 *   type = null      -> a general question
 * All fields are optional.
 */
public record AssistantContext(String type, String language, String concept, Integer score,
                               String timeComplexity, String spaceComplexity,
                               String timeReason, String spaceReason,
                               List<String> patterns, List<String> issues, List<String> suggestions,
                               String code) {
}
