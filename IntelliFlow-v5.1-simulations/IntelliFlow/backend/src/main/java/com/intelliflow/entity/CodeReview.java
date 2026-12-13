package com.intelliflow.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Table: code_reviews.
 * Required columns from the project plan: id, user_id, language, code, feedback, complexity, score, created_at.
 * Extra columns (problem_title, space_complexity, detected_patterns, result_json) let the History page
 * and Dashboard work without re-running the analysis.
 */
@Entity
@Table(name = "code_reviews", indexes = @Index(name = "idx_review_user", columnList = "user_id"))
public class CodeReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 10)
    private String language;

    @Column(name = "problem_title", length = 150)
    private String problemTitle;

    @Lob
    @Column(name = "code", nullable = false, columnDefinition = "LONGTEXT")
    private String code;

    @Column(length = 2000)
    private String feedback;

    /** Time complexity text, e.g. "O(n)" */
    @Column(length = 100)
    private String complexity;

    @Column(name = "space_complexity", length = 100)
    private String spaceComplexity;

    @Column(nullable = false)
    private Integer score;

    /** Comma-separated pattern names, e.g. "Array Traversal,Hashing" */
    @Column(name = "detected_patterns", length = 500)
    private String detectedPatterns;

    /** The complete review as JSON, so a past review can be opened exactly as it was. */
    @Lob
    @Column(name = "result_json", columnDefinition = "LONGTEXT")
    private String resultJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getProblemTitle() { return problemTitle; }
    public void setProblemTitle(String problemTitle) { this.problemTitle = problemTitle; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getFeedback() { return feedback; }
    public void setFeedback(String feedback) { this.feedback = feedback; }
    public String getComplexity() { return complexity; }
    public void setComplexity(String complexity) { this.complexity = complexity; }
    public String getSpaceComplexity() { return spaceComplexity; }
    public void setSpaceComplexity(String spaceComplexity) { this.spaceComplexity = spaceComplexity; }
    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }
    public String getDetectedPatterns() { return detectedPatterns; }
    public void setDetectedPatterns(String detectedPatterns) { this.detectedPatterns = detectedPatterns; }
    public String getResultJson() { return resultJson; }
    public void setResultJson(String resultJson) { this.resultJson = resultJson; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
