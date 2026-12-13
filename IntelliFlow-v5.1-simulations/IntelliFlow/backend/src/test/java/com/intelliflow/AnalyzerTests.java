package com.intelliflow;

import com.intelliflow.analyzer.*;
import com.intelliflow.complexity.ComplexityEstimator;
import com.intelliflow.config.TokenService;
import com.intelliflow.dsa.DsaPatternDetector;
import com.intelliflow.dto.ReviewResult;
import com.intelliflow.exception.InvalidRequestException;
import com.intelliflow.exception.UnsupportedLanguageException;
import com.intelliflow.learning.LearningEngine;
import com.intelliflow.service.ChartService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Plain unit tests (no Spring context, no database needed).
 * Run with:  mvn test   (or right-click the class in IntelliJ -> Run)
 */
class AnalyzerTests {

    private final ComplexityEstimator estimator = new ComplexityEstimator();
    private final DsaPatternDetector detector = new DsaPatternDetector();
    private final LearningEngine learning = new LearningEngine();
    private final ScoreCalculator scorer = new ScoreCalculator();

    private ReviewResult analyze(Language lang, String code) {
        LanguageAnalyzer analyzer;
        switch (lang) {
            case PYTHON: analyzer = new PythonAnalyzer(estimator, detector, learning, scorer); break;
            case CPP: analyzer = new CppAnalyzer(estimator, detector, learning, scorer); break;
            default: analyzer = new JavaAnalyzer(estimator, detector, learning, scorer);
        }
        return analyzer.analyze(code);
    }

    // ------------------------------------------------------------------ Java
    @Test
    void javaBinarySearchIsLogarithmic() {
        ReviewResult r = analyze(Language.JAVA, """
                public class Search {
                    public static int search(int[] arr, int target) {
                        if (arr == null || arr.length == 0) return -1;
                        int low = 0;
                        int high = arr.length - 1;
                        while (low <= high) {
                            int mid = low + (high - low) / 2;
                            if (arr[mid] == target) return mid;
                            else if (arr[mid] < target) low = mid + 1;
                            else high = mid - 1;
                        }
                        return -1;
                    }
                }
                """);
        assertEquals("O(log n)", r.timeComplexity);
        assertEquals("O(1)", r.spaceComplexity);
        assertTrue(r.detectedPatterns.contains("Binary Search"));
        assertEquals("Binary Search", r.learning.concept());
        assertTrue(r.score >= 80);
    }

    @Test
    void javaBubbleSortIsQuadratic() {
        ReviewResult r = analyze(Language.JAVA, """
                public class Sorter {
                    public static void sort(int[] arr) {
                        int n = arr.length;
                        for (int i = 0; i < n - 1; i++) {
                            for (int j = 0; j < n - i - 1; j++) {
                                if (arr[j] > arr[j + 1]) {
                                    int temp = arr[j]; arr[j] = arr[j + 1]; arr[j + 1] = temp;
                                }
                            }
                        }
                    }
                }
                """);
        assertEquals("O(n²)", r.timeComplexity);
        assertTrue(r.detectedPatterns.contains("Bubble Sort"));
    }

    @Test
    void javaNaiveFibonacciIsExponential() {
        ReviewResult r = analyze(Language.JAVA, """
                public class Fib {
                    static int fib(int n) {
                        if (n <= 1) return n;
                        return fib(n - 1) + fib(n - 2);
                    }
                }
                """);
        assertEquals("O(2ⁿ)", r.timeComplexity);
        assertTrue(r.detectedPatterns.contains("Recursion"));
    }

    @Test
    void javaHashMapTwoSumIsLinearWithHashing() {
        ReviewResult r = analyze(Language.JAVA, """
                import java.util.*;
                public class TwoSum {
                    public static int[] twoSum(int[] nums, int target) {
                        Map<Integer, Integer> seen = new HashMap<>();
                        for (int i = 0; i < nums.length; i++) {
                            int need = target - nums[i];
                            if (seen.containsKey(need)) return new int[]{seen.get(need), i};
                            seen.put(nums[i], i);
                        }
                        return new int[0];
                    }
                }
                """);
        assertEquals("O(n)", r.timeComplexity);
        assertEquals("O(n)", r.spaceComplexity);
        assertTrue(r.detectedPatterns.contains("Hashing"));
    }

    @Test
    void javaMergeSortIsNotMistakenForBinarySearch() {
        ReviewResult r = analyze(Language.JAVA, """
                public class MergeSort {
                    static void mergeSort(int[] arr, int left, int right) {
                        if (left >= right) return;
                        int mid = left + (right - left) / 2;
                        mergeSort(arr, left, mid);
                        mergeSort(arr, mid + 1, right);
                        merge(arr, left, mid, right);
                    }
                    static void merge(int[] arr, int left, int mid, int right) {
                        int[] temp = new int[right - left + 1];
                        int i = left, j = mid + 1, k = 0;
                        while (i <= mid && j <= right) {
                            if (arr[i] <= arr[j]) temp[k++] = arr[i++]; else temp[k++] = arr[j++];
                        }
                        while (i <= mid) temp[k++] = arr[i++];
                        while (j <= right) temp[k++] = arr[j++];
                        for (int p = 0; p < temp.length; p++) arr[left + p] = temp[p];
                    }
                }
                """);
        assertEquals("O(n log n)", r.timeComplexity);
        assertTrue(r.detectedPatterns.contains("Merge Sort"));
        assertFalse(r.detectedPatterns.contains("Binary Search"));
    }

    @Test
    void javaUnbalancedBraceIsReported() {
        ReviewResult r = analyze(Language.JAVA, "public class A { void f() { int x = 1; }");
        assertTrue(r.issues.stream().anyMatch(s -> s.startsWith("Syntax")));
    }

    @Test
    void javaStringEqualsOperatorIsReported() {
        ReviewResult r = analyze(Language.JAVA, """
                public class A { boolean f(String s) { return s == "abc"; } }
                """);
        assertTrue(r.issues.stream().anyMatch(s -> s.contains(".equals")));
    }

    // ------------------------------------------------------------------ Python
    @Test
    void pythonBinarySearchIsLogarithmic() {
        ReviewResult r = analyze(Language.PYTHON, """
                def binary_search(nums, target):
                    if not nums:
                        return -1
                    low, high = 0, len(nums) - 1
                    while low <= high:
                        mid = (low + high) // 2
                        if nums[mid] == target:
                            return mid
                        elif nums[mid] < target:
                            low = mid + 1
                        else:
                            high = mid - 1
                    return -1
                """);
        assertEquals("O(log n)", r.timeComplexity);
        assertTrue(r.detectedPatterns.contains("Binary Search"));
    }

    @Test
    void pythonMissingColonIsReported() {
        ReviewResult r = analyze(Language.PYTHON, "def f(x)\n    return x\n");
        assertTrue(r.issues.stream().anyMatch(s -> s.contains("missing a ':'")));
    }

    @Test
    void pythonNestedLoopsAreQuadratic() {
        ReviewResult r = analyze(Language.PYTHON, """
                def pairs(items):
                    out = 0
                    for a in items:
                        for b in items:
                            out += 1
                    return out
                """);
        assertEquals("O(n²)", r.timeComplexity);
    }

    // ------------------------------------------------------------------ C++
    @Test
    void cppBinarySearchIsLogarithmic() {
        ReviewResult r = analyze(Language.CPP, """
                #include <vector>
                int search(const std::vector<int>& arr, int target) {
                    int low = 0, high = (int)arr.size() - 1;
                    while (low <= high) {
                        int mid = low + (high - low) / 2;
                        if (arr[mid] == target) return mid;
                        if (arr[mid] < target) low = mid + 1;
                        else high = mid - 1;
                    }
                    return -1;
                }
                """);
        assertEquals("O(log n)", r.timeComplexity);
        assertTrue(r.detectedPatterns.contains("Binary Search"));
    }

    @Test
    void cppMissingIncludeIsReported() {
        ReviewResult r = analyze(Language.CPP, """
                int main() {
                    std::vector<int> v;
                    return 0;
                }
                """);
        assertTrue(r.issues.stream().anyMatch(s -> s.contains("#include <vector>")));
    }

    // ------------------------------------------------------------------ shared behaviour
    @Test
    void scoreIsAlwaysBetween0And100() {
        for (Language l : Language.values()) {
            ReviewResult r = analyze(l, "x");
            assertTrue(r.score >= 0 && r.score <= 100);
            assertNotNull(r.learning);
            assertNotNull(r.complexityNote);
        }
    }

    @Test
    void languageParsingAcceptsFriendlyNames() {
        assertEquals(Language.CPP, Language.from("c++"));
        assertEquals(Language.JAVA, Language.from(" java "));
        assertEquals(Language.PYTHON, Language.from("PY"));
        assertThrows(UnsupportedLanguageException.class, () -> Language.from("ruby"));
        assertThrows(UnsupportedLanguageException.class, () -> Language.from(""));
    }

    @Test
    void learningEngineKnowsTheCoreConcepts() {
        for (String c : List.of("Binary Search", "Two Pointer", "Sliding Window", "Hashing", "Recursion", "Tree Traversal")) {
            assertNotNull(learning.find(c), c);
        }
        assertNull(learning.find("No Such Concept"));
    }

    @Test
    void chartServiceRejectsUnknownAlgorithm() {
        ChartService charts = new ChartService();
        assertThrows(InvalidRequestException.class, () -> charts.compare(List.of("Magic Sort")));
        assertNotNull(charts.growth().get("points"));
    }

    @Test
    void tokenCannotBeTampered() {
        TokenService tokens = new TokenService("a-test-secret-that-is-long-enough-1234567890", 1);
        String token = tokens.create(42L);
        assertEquals(42L, tokens.validate(token));
        assertNull(tokens.validate(token + "x"));
        assertNull(tokens.validate("garbage"));
        assertNull(new TokenService("another-secret-another-secret-123456789", 1).validate(token));
    }
}
