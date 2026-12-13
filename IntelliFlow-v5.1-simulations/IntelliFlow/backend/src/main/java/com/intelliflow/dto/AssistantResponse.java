package com.intelliflow.dto;

import java.util.List;

/**
 * The assistant's answer.
 * source: "AI-generated" | "Knowledge base" | "Your review"
 * aiEnabled: whether the optional AI mode is switched on in this server
 * relatedConcept: a Learning Mode concept the student can open (may be null)
 */
public record AssistantResponse(String answer, String source, boolean aiEnabled,
                                String relatedConcept, List<String> followUps) {
}
