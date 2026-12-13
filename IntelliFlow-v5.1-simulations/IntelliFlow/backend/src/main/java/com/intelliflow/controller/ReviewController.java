package com.intelliflow.controller;

import com.intelliflow.config.CurrentUser;
import com.intelliflow.dto.AnalyzeRequest;
import com.intelliflow.dto.ReviewResult;
import com.intelliflow.dto.ReviewSummaryDto;
import com.intelliflow.service.ReviewService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * POST /api/reviews/analyze   analyze code (anyone; saved only when logged in)
 * GET  /api/reviews           my review history        (login required)
 * GET  /api/reviews/{id}      one saved review         (login required)
 * GET  /api/reviews/{id}/code the source code of it    (login required)
 */
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/analyze")
    public ReviewResult analyze(@RequestBody AnalyzeRequest request) {
        return reviewService.analyze(request, CurrentUser.idOrNull());
    }

    @GetMapping
    public List<ReviewSummaryDto> myReviews() {
        return reviewService.list(CurrentUser.require());
    }

    @GetMapping("/{id}")
    public ReviewResult getReview(@PathVariable Long id) {
        return reviewService.get(id, CurrentUser.require());
    }

    @GetMapping("/{id}/code")
    public Map<String, String> getCode(@PathVariable Long id) {
        return Map.of("code", reviewService.getCode(id, CurrentUser.require()));
    }
}
