package com.intelliflow.service;

import com.intelliflow.dto.DashboardDto;
import com.intelliflow.dto.ReviewSummaryDto;
import com.intelliflow.repository.ReviewSummaryView;
import com.intelliflow.repository.CodeReviewRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final CodeReviewRepository repository;
    private final ReviewService reviewService;
    private final AchievementService achievementService;

    public DashboardService(CodeReviewRepository repository, ReviewService reviewService,
                            AchievementService achievementService) {
        this.repository = repository;
        this.reviewService = reviewService;
        this.achievementService = achievementService;
    }

    public DashboardDto build(Long userId) {
        List<ReviewSummaryView> all = repository.findByUserIdOrderByCreatedAtDesc(userId);   // newest first
        long java = 0, python = 0, cpp = 0;
        double sum = 0;
        Map<String, Long> patternCounts = new LinkedHashMap<>();
        for (ReviewSummaryView v : all) {
            switch (v.getLanguage()) {
                case "JAVA": java++; break;
                case "PYTHON": python++; break;
                case "CPP": cpp++; break;
                default: break;
            }
            sum += v.getScore() == null ? 0 : v.getScore();
            if (v.getDetectedPatterns() != null && !v.getDetectedPatterns().isBlank()) {
                for (String p : v.getDetectedPatterns().split(",")) {
                    String name = p.trim();
                    if (!name.isEmpty() && !name.equals("Array Traversal")) patternCounts.merge(name, 1L, Long::sum);
                }
            }
        }
        String most = "None yet";
        long best = 0;
        for (Map.Entry<String, Long> e : patternCounts.entrySet()) {
            if (e.getValue() > best) {
                best = e.getValue();
                most = e.getKey();
            }
        }
        double avg = all.isEmpty() ? 0 : Math.round(sum / all.size() * 10.0) / 10.0;

        List<Integer> trend = new ArrayList<>();                                    // oldest -> newest, last 10
        for (int i = Math.min(10, all.size()) - 1; i >= 0; i--) trend.add(all.get(i).getScore());

        List<ReviewSummaryDto> recent = reviewService.list(userId);
        if (recent.size() > 5) recent = new ArrayList<>(recent.subList(0, 5));

        return new DashboardDto(all.size(), java, python, cpp, avg, most, patternCounts, trend, recent,
                achievementService.list(userId));
    }
}
