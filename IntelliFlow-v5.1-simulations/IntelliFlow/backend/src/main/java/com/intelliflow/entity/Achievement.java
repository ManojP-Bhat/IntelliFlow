package com.intelliflow.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Table: achievements (id, user_id, badge, earned_at). A student can earn each badge only once. */
@Entity
@Table(name = "achievements",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_badge", columnNames = {"user_id", "badge"}))
public class Achievement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 60)
    private String badge;

    @Column(name = "earned_at", nullable = false, updatable = false)
    private LocalDateTime earnedAt;

    @PrePersist
    void onCreate() {
        earnedAt = LocalDateTime.now();
    }

    public Achievement() {
    }

    public Achievement(Long userId, String badge) {
        this.userId = userId;
        this.badge = badge;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getBadge() { return badge; }
    public LocalDateTime getEarnedAt() { return earnedAt; }
}
