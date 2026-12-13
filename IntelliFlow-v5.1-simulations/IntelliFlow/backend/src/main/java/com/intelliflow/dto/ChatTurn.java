package com.intelliflow.dto;

/** One earlier message of the assistant conversation. role is "user" or "assistant". */
public record ChatTurn(String role, String content) {
}
