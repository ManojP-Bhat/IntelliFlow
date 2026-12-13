package com.intelliflow.dto;

import java.time.LocalDateTime;

public record AchievementDto(String badge, String description, LocalDateTime earnedAt) {
}
