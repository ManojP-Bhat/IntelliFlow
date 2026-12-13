package com.intelliflow.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The structured code-review result returned to the frontend.
 * Public fields are used on purpose to keep this beginner-friendly and short;
 * Jackson converts them to / from JSON automatically.
 */
public class ReviewResult {
    public Long id;                       // set only when the review was saved (logged-in user)
    public String language;
    public String problemTitle;
    public Integer score;
    public ScoreBreakdown scoreBreakdown;
    public String scoreExplanation;
    public String summary;

    public String timeComplexity;
    public String spaceComplexity;
    public String timeComplexityReason;
    public String spaceComplexityReason;
    public String complexityNote;

    public List<String> detectedPatterns = new ArrayList<>();
    public List<PatternInfo> patternDetails = new ArrayList<>();
    public List<String> issues = new ArrayList<>();
    public List<String> suggestions = new ArrayList<>();

    /** Tells the student which parts are Detected / Estimated / Rule-based / AI-generated. */
    public Map<String, String> analysisTypes = new LinkedHashMap<>();
    /** Simple facts about the code (lines, functions, loop depth ...). */
    public Map<String, Object> metrics = new LinkedHashMap<>();

    public LearningContent learning;
    public AiInsight aiInsight;

    public LocalDateTime createdAt;
    public Boolean saved = Boolean.FALSE;
    public String warning;
    public List<AchievementDto> newAchievements = new ArrayList<>();
}
