package com.intelliflow.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.intelliflow.analyzer.AnalyzerFactory;
import com.intelliflow.analyzer.Language;
import com.intelliflow.dto.AnalyzeRequest;
import com.intelliflow.dto.ReviewResult;
import com.intelliflow.dto.ReviewSummaryDto;
import com.intelliflow.entity.CodeReview;
import com.intelliflow.exception.AnalysisException;
import com.intelliflow.exception.InvalidRequestException;
import com.intelliflow.exception.ResourceNotFoundException;
import com.intelliflow.repository.CodeReviewRepository;
import com.intelliflow.repository.ReviewSummaryView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The service layer for reviews:
 *   validate request -> pick analyzer by language -> analyze -> (optional) AI feedback -> save for logged-in users.
 */
@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);
    public static final int MAX_CODE_CHARS = 20000;

    private final AnalyzerFactory analyzerFactory;
    private final AiService aiService;
    private final CodeReviewRepository repository;
    private final AchievementService achievementService;
    private final ObjectMapper mapper;

    public ReviewService(AnalyzerFactory analyzerFactory, AiService aiService, CodeReviewRepository repository,
                         AchievementService achievementService, ObjectMapper mapper) {
        this.analyzerFactory = analyzerFactory;
        this.aiService = aiService;
        this.repository = repository;
        this.achievementService = achievementService;
        this.mapper = mapper;
    }

    /** userId is null for anonymous visitors (the review is returned but not saved). */
    public ReviewResult analyze(AnalyzeRequest request, Long userId) {
        if (request == null) throw new InvalidRequestException("Invalid request.");
        if (request.code() == null || request.code().isBlank()) throw new InvalidRequestException("Code cannot be empty.");
        if (request.code().length() > MAX_CODE_CHARS) {
            throw new InvalidRequestException("Code is too long (maximum " + MAX_CODE_CHARS + " characters).");
        }
        Language language = Language.from(request.language());

        ReviewResult result = analyzerFactory.get(language).analyze(request.code());
        String title = request.problemTitle() == null ? "" : request.problemTitle().trim();
        if (!title.isEmpty()) result.problemTitle = title.length() > 150 ? title.substring(0, 150) : title;

        // AI is optional twice over: the server must have a key, and the student must ask for it.
        result.aiInsight = request.wantsAi()
                ? aiService.review(language, request.code(), result)
                : aiService.skipped();

        if (userId != null) save(userId, request.code(), result);
        return result;
    }

    private void save(Long userId, String code, ReviewResult result) {
        CodeReview stored;
        try {
            result.createdAt = LocalDateTime.now();
            CodeReview e = new CodeReview();
            e.setUserId(userId);
            // fit(...) keeps every value inside its column size, so one long value can never block the whole save
            e.setLanguage(fit(result.language, 10));
            e.setProblemTitle(fit(result.problemTitle, 150));
            e.setCode(code);
            e.setFeedback(fit(result.summary, 2000));
            e.setComplexity(fit(result.timeComplexity, 100));
            e.setSpaceComplexity(fit(result.spaceComplexity, 100));
            e.setScore(result.score == null ? 0 : result.score);
            e.setDetectedPatterns(fit(result.detectedPatterns == null ? "" : String.join(",", result.detectedPatterns), 500));
            e.setResultJson(mapper.writeValueAsString(result));
            stored = repository.save(e);
        } catch (RuntimeException | JsonProcessingException ex) {
            // RuntimeException (not only DataAccessException): also covers TransactionSystemException,
            // PersistenceException, etc. The cause is always written to the backend log.
            log.error("Could not save review for user {}", userId, ex);
            result.id = null;
            result.saved = Boolean.FALSE;
            result.warning = "The analysis finished, but it could not be saved to your history (database problem). "
                    + "The reason is in the backend log (search for \"Could not save review\").";
            return;
        }

        // The row is committed at this point, so the review IS saved even if badges fail.
        result.id = stored.getId();
        result.createdAt = stored.getCreatedAt();
        result.saved = Boolean.TRUE;
        result.newAchievements = achievementService.checkAndAward(userId, result);
    }

    /** Cuts text to the column length (without splitting an emoji / surrogate pair in half). */
    private static String fit(String text, int max) {
        if (text == null || text.length() <= max) return text;
        int end = max;
        if (Character.isHighSurrogate(text.charAt(end - 1))) end--;
        return text.substring(0, end);
    }

    public List<ReviewSummaryDto> list(Long userId) {
        List<ReviewSummaryDto> out = new ArrayList<>();
        for (ReviewSummaryView v : repository.findByUserIdOrderByCreatedAtDesc(userId)) {
            List<String> patterns = v.getDetectedPatterns() == null || v.getDetectedPatterns().isBlank()
                    ? List.of() : Arrays.asList(v.getDetectedPatterns().split(","));
            out.add(new ReviewSummaryDto(v.getId(), v.getLanguage(), v.getProblemTitle(), v.getScore(),
                    v.getComplexity(), v.getSpaceComplexity(), patterns, v.getCreatedAt()));
        }
        return out;
    }

    public ReviewResult get(Long id, Long userId) {
        CodeReview e = repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found."));
        try {
            ReviewResult r = mapper.readValue(e.getResultJson(), ReviewResult.class);
            r.id = e.getId();
            r.createdAt = e.getCreatedAt();
            r.problemTitle = e.getProblemTitle();
            r.saved = Boolean.TRUE;
            r.newAchievements = new ArrayList<>();
            return r;
        } catch (JsonProcessingException | RuntimeException ex) {
            throw new AnalysisException("Stored review could not be read", ex);
        }
    }

    /** The original source code of a saved review (shown on the result page). */
    public String getCode(Long id, Long userId) {
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found.")).getCode();
    }
}
