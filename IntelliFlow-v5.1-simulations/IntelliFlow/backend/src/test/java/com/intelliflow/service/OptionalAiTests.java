package com.intelliflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.intelliflow.analyzer.AnalyzerFactory;
import com.intelliflow.analyzer.Language;
import com.intelliflow.analyzer.LanguageAnalyzer;
import com.intelliflow.dto.AiInsight;
import com.intelliflow.dto.AnalyzeRequest;
import com.intelliflow.dto.ReviewResult;
import com.intelliflow.repository.CodeReviewRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * The student's "Include AI feedback (optional)" choice (no Spring context, no database, no API key).
 * Run with:  mvn test
 */
class OptionalAiTests {

    private static final String CODE = "class A { int f(int n) { return n; } }";

    private final AiService ai = mock(AiService.class);
    private final ReviewService reviews;

    OptionalAiTests() {
        LanguageAnalyzer analyzer = mock(LanguageAnalyzer.class);
        when(analyzer.getLanguage()).thenReturn(Language.JAVA);
        when(analyzer.analyze(anyString())).thenAnswer(inv -> new ReviewResult());
        when(ai.review(any(), anyString(), any()))
                .thenReturn(new AiInsight(true, "AI-generated", "Looks fine.", List.of()));
        when(ai.skipped()).thenCallRealMethod();
        reviews = new ReviewService(new AnalyzerFactory(List.of(analyzer)), ai,
                mock(CodeReviewRepository.class), mock(AchievementService.class), new ObjectMapper());
    }

    @Test
    void aiIsCalledWhenStudentTicksTheBox() {
        ReviewResult r = reviews.analyze(new AnalyzeRequest("JAVA", CODE, "", true), null);
        verify(ai).review(any(), anyString(), any());
        assertTrue(r.aiInsight.enabled());
    }

    @Test
    void aiIsSkippedWhenStudentUnticksTheBox() {
        ReviewResult r = reviews.analyze(new AnalyzeRequest("JAVA", CODE, "", false), null);
        verify(ai, never()).review(any(), anyString(), any());   // no API call at all
        assertFalse(r.aiInsight.enabled());
        assertTrue(r.aiInsight.message().contains("not requested"));
    }

    @Test
    void olderClientsWithoutTheFieldStillGetAi() {
        reviews.analyze(new AnalyzeRequest("JAVA", CODE, ""), null);
        verify(ai).review(any(), anyString(), any());
    }

    @Test
    void wantsAiDefaults() {
        assertTrue(new AnalyzeRequest("JAVA", CODE, "", null).wantsAi());
        assertTrue(new AnalyzeRequest("JAVA", CODE, "", true).wantsAi());
        assertFalse(new AnalyzeRequest("JAVA", CODE, "", false).wantsAi());
    }
}
