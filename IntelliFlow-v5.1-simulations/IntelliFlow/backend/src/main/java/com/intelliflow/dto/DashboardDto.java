package com.intelliflow.dto;

import java.util.List;
import java.util.Map;

public record DashboardDto(long totalReviews, long javaReviews, long pythonReviews, long cppReviews,
                           double averageScore, String mostUsedPattern,
                           Map<String, Long> patternCounts, List<Integer> scoreTrend,
                           List<ReviewSummaryDto> recentReviews, List<AchievementDto> achievements) {
}
