package com.intelliflow.dto;

import java.time.LocalDateTime;
import java.util.List;

/** One row of the "My Reviews" table. */
public record ReviewSummaryDto(Long id, String language, String problemTitle, Integer score,
                               String timeComplexity, String spaceComplexity,
                               List<String> detectedPatterns, LocalDateTime createdAt) {
}
