package com.intelliflow.dto;

import java.util.List;

/** Body of POST /api/assistant/ask. */
public record AssistantRequest(String question, AssistantContext context, List<ChatTurn> history) {
}
