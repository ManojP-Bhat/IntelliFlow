package com.intelliflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.intelliflow.assistant.AssistantKnowledge;
import com.intelliflow.assistant.RateLimiter;
import com.intelliflow.dto.AssistantContext;
import com.intelliflow.dto.AssistantRequest;
import com.intelliflow.dto.AssistantResponse;
import com.intelliflow.dto.ChatTurn;
import com.intelliflow.exception.InvalidRequestException;
import com.intelliflow.exception.TooManyRequestsException;
import com.intelliflow.learning.LearningEngine;
import com.intelliflow.service.AiService;
import com.intelliflow.service.AssistantService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests of the doubt assistant (no Spring context, no database, no AI key needed).
 * Run with:  mvn test
 */
class AssistantTests {

    private final AssistantKnowledge knowledge = new AssistantKnowledge(new LearningEngine());

    private static AssistantContext review(Integer score, String time) {
        return new AssistantContext("review", "JAVA", null, score, time, "O(1)",
                "A loop in 'search' halves its range every step, so it runs about log n times.",
                "Only a few simple variables are used.",
                List.of("Array Traversal", "Binary Search"),
                List.of("Input validation can be improved in 'search'."),
                List.of("Binary search only works on SORTED data."), null);
    }

    private AssistantService service(int limit) {
        AiService ai = new AiService("", "test-model", 5, new ObjectMapper());     // no key -> AI is off
        return new AssistantService(ai, knowledge, 200, limit, 10);
    }

    // ------------------------------------------------------------------ knowledge base
    @Test
    void conceptQuestionUsesTheLesson() {
        AssistantKnowledge.Answer a = knowledge.answer("Explain binary search with an example", null);
        assertTrue(a.matched());
        assertEquals("Binary Search", a.concept());
        assertEquals(AssistantKnowledge.SRC_KB, a.source());
        assertTrue(a.text().contains("dry run"));
        assertTrue(a.text().contains("arr = [2,5,8,12,16,23,38]"));
    }

    @Test
    void comparisonQuestionComparesTwoConcepts() {
        AssistantKnowledge.Answer a = knowledge.answer("What is the difference between stack and queue?", null);
        assertTrue(a.text().contains("Stack vs Queue"));
        assertTrue(a.text().contains("LIFO") || a.text().contains("Last-In-First-Out"));
    }

    @Test
    void faqAnswersBigO() {
        AssistantKnowledge.Answer a = knowledge.answer("What is Big-O notation?", null);
        assertTrue(a.matched());
        assertTrue(a.text().contains("Big-O notation"));
    }

    @Test
    void faqBeatsLessonWhenItIsMoreSpecific() {
        AssistantKnowledge.Answer a = knowledge.answer("Why do I get stack overflow error in recursion?", null);
        assertTrue(a.text().contains("base case"));
        assertTrue(a.text().contains("StackOverflowError"));
    }

    @Test
    void javaEqualsDoubtIsAnswered() {
        AssistantKnowledge.Answer a = knowledge.answer("what is the difference between == and equals in java", null);
        assertTrue(a.text().contains(".equals()"));
    }

    @Test
    void unrelatedQuestionIsNotMatched() {
        AssistantKnowledge.Answer a = knowledge.answer("What is the capital of France?", null);
        assertFalse(a.matched());
        assertTrue(a.text().contains("I can help with"));
    }

    @Test
    void greetingGetsAFriendlyReply() {
        assertTrue(knowledge.answer("hello", null).text().startsWith("Hello"));
    }

    // ------------------------------------------------------------------ review context
    @Test
    void complexityQuestionUsesTheStudentsReview() {
        AssistantKnowledge.Answer a = knowledge.answer("Why is my time complexity O(log n)?", review(96, "O(log n)"));
        assertEquals(AssistantKnowledge.SRC_REVIEW, a.source());
        assertTrue(a.text().contains("halves its range"));
        assertTrue(a.text().contains("estimate"));
    }

    @Test
    void improveQuestionListsIssuesAndSuggestions() {
        AssistantKnowledge.Answer a = knowledge.answer("How can I improve this code?", review(80, "O(n)"));
        assertEquals(AssistantKnowledge.SRC_REVIEW, a.source());
        assertTrue(a.text().contains("Input validation can be improved"));
        assertTrue(a.text().contains("SORTED"));
    }

    @Test
    void scoreQuestionExplainsTheScore() {
        AssistantKnowledge.Answer a = knowledge.answer("What does my score mean?", review(87, "O(n)"));
        assertTrue(a.text().contains("Your score: 87 / 100"));
        assertTrue(a.text().contains("35% Code Quality"));
    }

    @Test
    void patternQuestionListsDetectedPatterns() {
        AssistantKnowledge.Answer a = knowledge.answer("Which pattern did you detect in my code?", review(90, "O(log n)"));
        assertTrue(a.text().contains("Binary Search"));
        assertEquals("Binary Search", a.concept());
    }

    @Test
    void explicitConceptQuestionOnAReviewPageStillExplainsTheConcept() {
        AssistantKnowledge.Answer a = knowledge.answer("Explain hashing", review(90, "O(n)"));
        assertEquals("Hashing", a.concept());
        assertEquals(AssistantKnowledge.SRC_KB, a.source());
    }

    @Test
    void shortFollowUpOnAnOpenLessonUsesThatLesson() {
        AssistantContext lesson = new AssistantContext("concept", null, "Two Pointer", null, null, null, null, null, null, null, null, null);
        AssistantKnowledge.Answer a = knowledge.answer("show an example", lesson);
        assertEquals("Two Pointer", a.concept());
        assertTrue(a.text().contains("dry run"));
    }

    // ------------------------------------------------------------------ rate limiter
    @Test
    void rateLimiterBlocksAfterTheLimitAndRecoversAfterTheWindow() {
        RateLimiter r = new RateLimiter(3, 60_000);
        assertTrue(r.allow("a", 0));
        assertTrue(r.allow("a", 1));
        assertTrue(r.allow("a", 2));
        assertFalse(r.allow("a", 3));
        assertTrue(r.allow("b", 3));                   // another person is not affected
        assertTrue(r.allow("a", 61_000));              // window passed
    }

    // ------------------------------------------------------------------ service
    @Test
    void serviceValidatesTheQuestion() {
        AssistantService s = service(10);
        assertThrows(InvalidRequestException.class, () -> s.ask(new AssistantRequest("  ", null, null), "k"));
        assertThrows(InvalidRequestException.class, () -> s.ask(new AssistantRequest("x".repeat(201), null, null), "k"));
        assertThrows(InvalidRequestException.class, () -> s.ask(null, "k"));
    }

    @Test
    void serviceAnswersFromTheKnowledgeBaseWhenAiIsOff() {
        AssistantResponse r = service(10).ask(new AssistantRequest("Explain recursion", null, null), "k");
        assertFalse(r.aiEnabled());
        assertEquals("Knowledge base", r.source());
        assertEquals("Recursion", r.relatedConcept());
        assertFalse(r.followUps().isEmpty());
    }

    @Test
    void serviceLimitsHowFastAStudentCanAsk() {
        AssistantService s = service(2);
        s.ask(new AssistantRequest("What is recursion?", null, null), "same");
        s.ask(new AssistantRequest("What is recursion?", null, null), "same");
        assertThrows(TooManyRequestsException.class, () -> s.ask(new AssistantRequest("What is recursion?", null, null), "same"));
        s.ask(new AssistantRequest("What is recursion?", null, null), "someone-else");
    }
}
