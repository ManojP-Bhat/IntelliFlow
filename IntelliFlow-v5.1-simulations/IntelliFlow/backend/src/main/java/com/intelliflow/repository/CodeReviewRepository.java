package com.intelliflow.repository;

import com.intelliflow.entity.CodeReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CodeReviewRepository extends JpaRepository<CodeReview, Long> {
    List<ReviewSummaryView> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<CodeReview> findByIdAndUserId(Long id, Long userId);
}
