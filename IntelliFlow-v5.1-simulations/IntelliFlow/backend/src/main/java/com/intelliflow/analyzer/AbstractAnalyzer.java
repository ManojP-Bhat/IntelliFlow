package com.intelliflow.analyzer;

import com.intelliflow.complexity.ComplexityEstimator;
import com.intelliflow.complexity.ComplexityResult;
import com.intelliflow.dsa.DsaPatternDetector;
import com.intelliflow.dto.LearningContent;
import com.intelliflow.dto.PatternInfo;
import com.intelliflow.dto.ReviewResult;
import com.intelliflow.dto.ScoreBreakdown;
import com.intelliflow.exception.AnalysisException;
import com.intelliflow.learning.LearningEngine;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The shared "pipeline" used by every language:
 *   clean code -> find functions -> language checks -> complexity -> DSA patterns
 *   -> issues / suggestions -> score -> learning content -> ReviewResult.
 * Subclasses only add the language-specific rules (syntaxChecks + languageReview).
 */
public abstract class AbstractAnalyzer implements LanguageAnalyzer {

    protected final Language language;
    private final ComplexityEstimator estimator;
    private final DsaPatternDetector detector;
    private final LearningEngine learningEngine;
    private final ScoreCalculator scoreCalculator;

    protected AbstractAnalyzer(Language language, ComplexityEstimator estimator, DsaPatternDetector detector,
                               LearningEngine learningEngine, ScoreCalculator scoreCalculator) {
        this.language = language;
        this.estimator = estimator;
        this.detector = detector;
        this.learningEngine = learningEngine;
        this.scoreCalculator = scoreCalculator;
    }

    @Override
    public Language getLanguage() {
        return language;
    }

    // --------------------------------------------------------------------- language hooks
    /** Basic validation (brackets, structure, missing imports ...). Add messages to "issues". */
    protected abstract void syntaxChecks(String raw, String clean, List<String> issues);

    /** Language-specific best-practice rules. */
    protected abstract void languageReview(String raw, String clean, List<FunctionInfo> fns,
                                           List<PatternInfo> patterns, List<String> issues, List<String> suggestions);

    /** Regex with ONE capture group that matches names of declared variables (used for the short-name check). */
    protected abstract String variableDeclarationRegex();

    /** True if the function has parameters that are arrays / strings / collections (needs input validation). */
    protected abstract boolean takesDataParameter(FunctionInfo f);

    /** Regex that matches any kind of input validation for this language. */
    protected abstract String validationRegex();

    // --------------------------------------------------------------------- main pipeline
    @Override
    public ReviewResult analyze(String code) {
        try {
            return doAnalyze(code);
        } catch (RuntimeException e) {
            throw new AnalysisException("Analyzer failed for " + language, e);
        }
    }

    private ReviewResult doAnalyze(String code) {
        String raw = code.replace("\r\n", "\n").replace('\r', '\n');
        String clean = CodeUtils.clean(raw, language);
        List<FunctionInfo> fns = CodeUtils.findFunctions(clean, language);

        Set<String> issues = new LinkedHashSet<>();
        Set<String> suggestions = new LinkedHashSet<>();
        List<String> issueList = new ArrayList<>();
        List<String> suggList = new ArrayList<>();

        syntaxChecks(raw, clean, issueList);
        ComplexityResult cx = estimator.estimate(language, clean, fns);
        List<PatternInfo> patterns = detector.detect(language, clean, fns);

        commonReview(raw, clean, fns, cx, patterns, issueList, suggList);
        languageReview(raw, clean, fns, patterns, issueList, suggList);
        issues.addAll(issueList);
        suggestions.addAll(suggList);

        // ---- readability metrics
        String[] lines = raw.split("\n", -1);
        int nonBlank = 0, longLines = 0;
        for (String l : lines) {
            if (!l.isBlank()) nonBlank++;
            if (l.length() > 120) longLines++;
        }
        int commentLines = CodeUtils.countCommentLines(raw, language);
        int longest = 0;
        for (FunctionInfo f : fns) longest = Math.max(longest, f.lineCount());
        List<String> shortNames = shortNames(clean);

        int readability = 100;
        if (nonBlank >= 10 && commentLines == 0) readability -= 10;
        readability -= Math.min(15, 3 * longLines);
        readability -= Math.min(12, 4 * shortNames.size());
        if (longest > 40) readability -= 8;
        if (cx.maxLoopDepth() >= 3) readability -= 5;

        ScoreBreakdown score = scoreCalculator.calculate(issues.size(), suggestions.size(), cx.time(), readability, patterns);

        // ---- result object
        ReviewResult r = new ReviewResult();
        r.language = language.name();
        r.score = score.overall();
        r.scoreBreakdown = score;
        r.scoreExplanation = ScoreCalculator.EXPLANATION;
        r.timeComplexity = cx.time().label();
        r.spaceComplexity = cx.space().label();
        r.timeComplexityReason = cx.timeReason();
        r.spaceComplexityReason = cx.spaceReason();
        r.complexityNote = "Complexity is an estimated analysis and may require manual verification. "
                + "Calls between your own methods are not multiplied, the main() method is ignored, and nested loops that walk a graph (BFS / DFS) may really be O(V + E).";
        r.patternDetails = patterns;
        for (PatternInfo p : patterns) r.detectedPatterns.add(p.name());
        r.issues = new ArrayList<>(issues);
        r.suggestions = new ArrayList<>(suggestions);

        List<String> fnNames = new ArrayList<>();
        for (FunctionInfo f : fns) if (!f.name().equals("main")) fnNames.add(f.name());
        r.problemTitle = LearningEngine.titleFor(patterns, fnNames, language.getLabel());
        r.summary = buildSummary(r, patterns);

        r.metrics.put("totalLines", lines.length);
        r.metrics.put("codeLines", nonBlank);
        r.metrics.put("commentLines", commentLines);
        r.metrics.put("functions", fns.size());
        r.metrics.put("maxLoopDepth", cx.maxLoopDepth());
        r.metrics.put("recursive", fns.stream().anyMatch(FunctionInfo::isRecursive));

        r.analysisTypes.put("Syntax check", "Basic & rule-based (not a compiler - use javac / python / g++ for real errors)");
        r.analysisTypes.put("Time & space complexity", "Estimated (rule-based)");
        r.analysisTypes.put("DSA patterns", "Detected (rule-based)");
        r.analysisTypes.put("Issues & suggestions", "Rule-based");
        r.analysisTypes.put("Learning content", "Pre-written by IntelliFlow");
        r.analysisTypes.put("AI feedback", "AI-generated (optional, only when an API key is configured)");

        LearningContent base = learningEngine.forPatterns(patterns);
        r.learning = base.withAboutThisCode(describe(r, fns, patterns, nonBlank));
        return r;
    }

    // --------------------------------------------------------------------- common review rules
    private void commonReview(String raw, String clean, List<FunctionInfo> fns, ComplexityResult cx,
                              List<PatternInfo> patterns, List<String> issues, List<String> suggestions) {
        String[] lines = raw.split("\n", -1);
        int nonBlank = 0, longLines = 0;
        for (String l : lines) {
            if (!l.isBlank()) nonBlank++;
            if (l.length() > 120) longLines++;
        }
        int commentLines = CodeUtils.countCommentLines(raw, language);
        if (nonBlank >= 10 && commentLines == 0) {
            suggestions.add("Add a few comments (or a docstring / Javadoc) that explain WHY the code does something, not only what it does.");
        }
        if (longLines > 0) {
            suggestions.add(longLines + " line(s) are longer than 120 characters. Break them into shorter lines for readability.");
        }
        List<String> shortNames = shortNames(clean);
        if (!shortNames.isEmpty()) {
            suggestions.add("Use descriptive names instead of single-letter variables (" + String.join(", ", shortNames)
                    + "). For example 'left' / 'right' or 'target' tell the reader more than 'l', 'r' or 't'.");
        }
        int longest = 0;
        String longestName = "";
        for (FunctionInfo f : fns) {
            if (f.lineCount() > longest) {
                longest = f.lineCount();
                longestName = f.name();
            }
        }
        if (longest > 40) {
            suggestions.add("Method '" + longestName + "' is " + longest + " lines long. Split it into smaller methods that each do one job.");
        }
        long nonMain = fns.stream().filter(f -> !f.name().equals("main")).count();
        if (nonMain == 0 && nonBlank > 25) {
            suggestions.add("All the logic is in one place. Move the main work into a separate, well-named method so it can be reused and tested.");
        }

        // loops
        if (cx.maxLoopDepth() >= 3) {
            issues.add("Loops are nested " + cx.maxLoopDepth() + " levels deep. This is slow for large inputs and hard to read - look for a better algorithm or split the loops into methods.");
        } else if (cx.time().getNPower() >= 2 && !hasPattern(patterns, "Sorting") && !hasPattern(patterns, "Hashing")) {
            suggestions.add("Nested loops give about O(n²) work. Check whether a HashMap / set, sorting + two pointers, or a prefix sum could solve it in O(n) or O(n log n).");
        }

        // recursion
        for (FunctionInfo f : fns) {
            if (f.isRecursive() && !DsaPatternDetector.hasBaseCase(f)) {
                issues.add("Recursive method '" + f.name() + "' has no obvious base case (if / return), so it may never stop and cause a stack overflow.");
            }
        }
        if (cx.time().isExponential()) {
            suggestions.add("The recursion repeats the same sub-problems. Add memoization (store results in an array / map) or use dynamic programming to reduce O(2ⁿ) to O(n).");
        }

        // pattern-specific advice
        if (hasPattern(patterns, "Linear Search")) {
            suggestions.add("Linear search checks every element. If the data is sorted (or you search many times), binary search or a HashSet is much faster.");
        }
        if (hasPattern(patterns, "Bubble Sort")) {
            suggestions.add("Bubble sort is O(n²). Use the built-in sort or Merge Sort for real data, or at least add an early-exit flag when no swap happens.");
        }
        if (hasPattern(patterns, "Binary Search")) {
            suggestions.add("Binary search only works on SORTED data. Make sure the input is sorted (or sort it first).");
        }

        // input validation (checked per function)
        List<String> unchecked = new ArrayList<>();
        for (FunctionInfo f : fns) {
            if (!f.name().equals("main") && takesDataParameter(f) && !CodeUtils.find(validationRegex(), f.body())) {
                unchecked.add("'" + f.name() + "'");
            }
        }
        if (!unchecked.isEmpty()) {
            String shown = String.join(", ", unchecked.subList(0, Math.min(3, unchecked.size())));
            issues.add("Input validation can be improved in " + shown
                    + ": handle null / empty input before using the array, string or collection.");
        }
    }

    // --------------------------------------------------------------------- helpers for subclasses
    protected static boolean hasPattern(List<PatternInfo> patterns, String name) {
        for (PatternInfo p : patterns) if (p.name().equals(name)) return true;
        return false;
    }

    /** Adds "message" to "target" when "regex" is found in "text". */
    protected static void ifFound(String regex, String text, List<String> target, String message) {
        if (CodeUtils.find(regex, text)) target.add(message);
    }

    private List<String> shortNames(String clean) {
        Set<String> allowed = Set.of("i", "j", "k", "n", "m", "x", "y", "a", "b", "e", "_");
        Set<String> found = new LinkedHashSet<>();
        Matcher m = Pattern.compile(variableDeclarationRegex()).matcher(clean);
        while (m.find()) {
            String name = m.group(1);
            if (name.length() == 1 && !allowed.contains(name)) found.add(name);
        }
        return new ArrayList<>(found);
    }

    private String buildSummary(ReviewResult r, List<PatternInfo> patterns) {
        List<String> names = new ArrayList<>();
        for (PatternInfo p : patterns) if (!p.name().equals("Array Traversal")) names.add(p.name());
        String what;
        if (!names.isEmpty()) what = "The solution uses " + String.join(", ", names) + ".";
        else if (hasPattern(patterns, "Array Traversal")) what = "The solution walks through a collection with a loop.";
        else what = "No specific DSA pattern was recognised in this code.";
        String quality = r.score >= 85 ? "Excellent" : r.score >= 70 ? "Good" : r.score >= 55 ? "Fair" : "Needs improvement";
        return quality + " (" + r.score + "/100). " + what + " Estimated time complexity is " + r.timeComplexity
                + " and space complexity is " + r.spaceComplexity + ". Found " + r.issues.size() + " issue(s) and "
                + r.suggestions.size() + " suggestion(s).";
    }

    private String describe(ReviewResult r, List<FunctionInfo> fns, List<PatternInfo> patterns, int codeLines) {
        List<String> names = new ArrayList<>();
        for (FunctionInfo f : fns) names.add(f.name());
        StringBuilder sb = new StringBuilder("Your " + language.getLabel() + " code has " + codeLines + " non-empty line(s)");
        if (names.isEmpty()) sb.append(" and no separate methods.");
        else sb.append(" and defines " + names.size() + " method(s): " + String.join(", ", names) + ".");
        Object depth = r.metrics.get("maxLoopDepth");
        if (depth instanceof Integer && (Integer) depth > 0) sb.append(" Its deepest loop nesting is ").append(depth).append(".");
        if (!patterns.isEmpty()) sb.append(" Patterns detected: ").append(String.join(", ", r.detectedPatterns)).append(".");
        sb.append(" Estimated time complexity: ").append(r.timeComplexity).append(" - ").append(r.timeComplexityReason);
        sb.append(" Estimated space complexity: ").append(r.spaceComplexity).append(" - ").append(r.spaceComplexityReason);
        return sb.toString();
    }
}
