package com.intelliflow.analyzer;

import com.intelliflow.complexity.Complexity;
import com.intelliflow.dto.PatternInfo;
import com.intelliflow.dto.ScoreBreakdown;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * A SIMPLE teaching score. It is not an industry-standard metric.
 * Overall = 35% Code Quality + 25% Complexity + 20% Readability + 20% DSA Usage.
 */
@Component
public class ScoreCalculator {

    public static final String EXPLANATION =
            "Overall = 35% Code Quality + 25% Complexity + 20% Readability + 20% DSA Usage. "
                    + "Code Quality starts at 100 and loses points for each issue (-12) and suggestion (-2). "
                    + "Complexity rewards lower estimated Big-O (O(log n) and O(n) score high, O(n²) and above score lower). "
                    + "Readability checks comments, short variable names, long lines and long functions. "
                    + "DSA Usage rewards recognised DSA patterns. "
                    + "This is a simple custom rubric for learning - not an industry-standard metric.";

    public ScoreBreakdown calculate(int issueCount, int suggestionCount, Complexity time, int readability,
                                    List<PatternInfo> patterns) {
        int quality = clamp(100 - 12 * issueCount - 2 * suggestionCount, 35, 100);
        int complexity = complexityScore(time);
        int read = clamp(readability, 40, 100);
        int dsa = dsaScore(patterns);
        int overall = (int) Math.round(0.35 * quality + 0.25 * complexity + 0.20 * read + 0.20 * dsa);
        return new ScoreBreakdown(quality, complexity, read, dsa, clamp(overall, 0, 100));
    }

    private int complexityScore(Complexity c) {
        if (c.isExponential()) return 25;
        switch (c.getNPower()) {
            case 0: return 100;
            case 1: return c.getLogPower() > 0 ? 85 : 90;
            case 2: return 65;
            case 3: return 45;
            default: return 30;
        }
    }

    private int dsaScore(List<PatternInfo> patterns) {
        int meaningful = 0;
        boolean traversalOnly = false;
        for (PatternInfo p : patterns) {
            if (p.name().equals("Array Traversal")) traversalOnly = true;
            else meaningful++;
        }
        if (meaningful >= 2) return 95;
        if (meaningful == 1) return 85;
        return traversalOnly ? 70 : 60;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
