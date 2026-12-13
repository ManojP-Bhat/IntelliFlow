package com.intelliflow.repository;

import java.time.LocalDateTime;

/** A "projection": loads only these columns (not the big code / JSON columns) for list pages. */
public interface ReviewSummaryView {
    Long getId();
    String getLanguage();
    String getProblemTitle();
    Integer getScore();
    String getComplexity();
    String getSpaceComplexity();
    String getDetectedPatterns();
    LocalDateTime getCreatedAt();
}
