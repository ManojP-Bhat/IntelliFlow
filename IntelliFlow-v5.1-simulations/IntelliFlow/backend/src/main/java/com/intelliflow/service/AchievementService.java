package com.intelliflow.service;

import com.intelliflow.dto.AchievementDto;
import com.intelliflow.dto.ReviewResult;
import com.intelliflow.entity.Achievement;
import com.intelliflow.repository.AchievementRepository;
import com.intelliflow.repository.CodeReviewRepository;
import com.intelliflow.repository.ReviewSummaryView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Awards simple badges (First Review, Polyglot, High Scorer, Dedicated Learner, Pattern Spotter). */
@Service
public class AchievementService {

    private static final Logger log = LoggerFactory.getLogger(AchievementService.class);

    public static final Map<String, String> BADGES = new LinkedHashMap<>();
    static {
        BADGES.put("First Review", "Submitted your first code for review.");
        BADGES.put("Polyglot", "Reviewed code in Java, Python and C++.");
        BADGES.put("High Scorer", "Scored 90 or more on a review.");
        BADGES.put("Dedicated Learner", "Completed 10 reviews.");
        BADGES.put("Pattern Spotter", "Found 5 different DSA patterns in your code.");
    }

    private final AchievementRepository achievements;
    private final CodeReviewRepository reviews;

    public AchievementService(AchievementRepository achievements, CodeReviewRepository reviews) {
        this.achievements = achievements;
        this.reviews = reviews;
    }

    /** Call after a review was saved. Returns only the badges earned just now. */
    public List<AchievementDto> checkAndAward(Long userId, ReviewResult latest) {
        List<AchievementDto> earned = new ArrayList<>();
        try {
            List<ReviewSummaryView> all = reviews.findByUserIdOrderByCreatedAtDesc(userId);
            Set<String> languages = new HashSet<>();
            Set<String> patterns = new HashSet<>();
            for (ReviewSummaryView v : all) {
                languages.add(v.getLanguage());
                if (v.getDetectedPatterns() != null && !v.getDetectedPatterns().isBlank()) {
                    for (String p : v.getDetectedPatterns().split(",")) patterns.add(p.trim());
                }
            }
            if (!all.isEmpty()) award(userId, "First Review", earned);
            if (languages.size() >= 3) award(userId, "Polyglot", earned);
            if (latest.score != null && latest.score >= 90) award(userId, "High Scorer", earned);
            if (all.size() >= 10) award(userId, "Dedicated Learner", earned);
            if (patterns.size() >= 5) award(userId, "Pattern Spotter", earned);
        } catch (RuntimeException e) {
            log.warn("Could not check achievements: {}", e.toString());
        }
        return earned;
    }

    public List<AchievementDto> list(Long userId) {
        List<AchievementDto> out = new ArrayList<>();
        for (Achievement a : achievements.findByUserIdOrderByEarnedAtDesc(userId)) {
            out.add(new AchievementDto(a.getBadge(), BADGES.getOrDefault(a.getBadge(), ""), a.getEarnedAt()));
        }
        return out;
    }

    private void award(Long userId, String badge, List<AchievementDto> earned) {
        if (achievements.existsByUserIdAndBadge(userId, badge)) return;
        Achievement a = achievements.save(new Achievement(userId, badge));
        earned.add(new AchievementDto(badge, BADGES.get(badge), a.getEarnedAt()));
    }
}
