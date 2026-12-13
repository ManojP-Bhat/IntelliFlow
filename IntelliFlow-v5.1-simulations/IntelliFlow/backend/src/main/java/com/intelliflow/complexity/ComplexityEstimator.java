package com.intelliflow.complexity;

import com.intelliflow.analyzer.CodeUtils;
import com.intelliflow.analyzer.FunctionInfo;
import com.intelliflow.analyzer.Language;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Estimates time and space complexity with simple rules:
 *   - loop nesting depth (and halving loops)
 *   - recursion shape (one call, two calls, halving ...)
 *   - built-in sort calls
 *   - data structures that grow with the input
 * This is an ESTIMATE. It cannot prove complexity for arbitrary code.
 */
@Component
public class ComplexityEstimator {

    private static final Pattern SORT_JAVA = Pattern.compile("\\b(?:Arrays|Collections)\\.sort\\s*\\(|\\.sort\\s*\\(|\\.sorted\\s*\\(");
    private static final Pattern SORT_PY = Pattern.compile("\\bsorted\\s*\\(|\\.sort\\s*\\(");
    private static final Pattern SORT_CPP = Pattern.compile("\\b(?:std::)?(?:stable_)?sort\\s*\\(|\\.sort\\s*\\(");
    private static final Pattern HALVING_REC = Pattern.compile("/\\s*2\\b|>>\\s*1\\b|//\\s*2\\b|\\bmid\\b");
    private static final Pattern MID_INDEX = Pattern.compile("\\[\\s*mid\\s*\\]|\\.get\\(\\s*mid\\s*\\)|\\.at\\(\\s*mid\\s*\\)");
    private static final Pattern TREE_LIKE = Pattern.compile("(?:\\.|->)(?:left|right)\\b");
    private static final Pattern MEMO = Pattern.compile(
            "\\b(?:memo|dp|cache|memoize|lru_cache)\\b|@cache|computeIfAbsent|containsKey");
    private static final Pattern PIVOT = Pattern.compile("\\b(?:partition|pivot)\\b", Pattern.CASE_INSENSITIVE);

    public ComplexityResult estimate(Language lang, String clean, List<FunctionInfo> functions) {
        List<FunctionInfo> targets = new ArrayList<>();
        for (FunctionInfo f : functions) {
            if (!f.name().equals("main")) targets.add(f);
        }
        boolean wholeFile = targets.isEmpty();

        // loop complexity of every function (used to see if a recursive function calls a looping helper)
        Map<String, Complexity> loopMap = new HashMap<>();
        for (FunctionInfo f : targets) loopMap.put(f.name(), LoopScanner.scan(lang, f.body()));

        Complexity time = Complexity.CONSTANT;
        String timeReason = "No loops, recursion or sorting calls were found, so the work does not depend on the input size.";
        int maxLoopDepth = 0;

        if (wholeFile) {
            Complexity c = LoopScanner.scan(lang, clean);
            maxLoopDepth = c.getNPower() + c.getLogPower();
            if (c.rank() > time.rank()) {
                time = c;
                timeReason = loopReason(c, "the program");
            }
            if (sortPattern(lang).matcher(clean).find() && Complexity.N_LOG_N.rank() > time.rank()) {
                time = Complexity.N_LOG_N;
                timeReason = "A built-in sort is used, and sorting costs O(n log n).";
            }
        } else {
            for (FunctionInfo f : targets) {
                Complexity loop = loopMap.get(f.name());
                maxLoopDepth = Math.max(maxLoopDepth, loop.getNPower() + loop.getLogPower());
                Complexity c = loop;
                String why = loopReason(loop, "'" + f.name() + "'");

                if (sortPattern(lang).matcher(f.body()).find() && Complexity.N_LOG_N.rank() > c.rank()) {
                    c = Complexity.N_LOG_N;
                    why = "'" + f.name() + "' calls a built-in sort, which costs O(n log n).";
                }
                if (f.isRecursive()) {
                    boolean helperLoops = callsLoopingHelper(f, targets, loopMap);
                    Object[] rec = recursion(f, clean, loop.getNPower() > 0 || helperLoops);
                    Complexity rc = (Complexity) rec[0];
                    if (rc.rank() >= c.rank()) {
                        c = rc;
                        why = (String) rec[1];
                    }
                }
                if (c.rank() > time.rank()) {
                    time = c;
                    timeReason = why;
                }
            }
        }

        Object[] space = estimateSpace(lang, clean, targets, wholeFile);
        return new ComplexityResult(time, (Complexity) space[0], timeReason, (String) space[1], maxLoopDepth);
    }

    // ------------------------------------------------------------------ time helpers
    private String loopReason(Complexity c, String where) {
        int n = c.getNPower();
        int lg = c.getLogPower();
        if (n == 0 && lg == 0) return "No loops were found in " + where + ".";
        if (n == 0) return "A loop in " + where + " halves (or doubles) its range every step, so it runs about log n times.";
        if (n == 1 && lg == 0) return "A single loop in " + where + " goes through the input once.";
        if (n == 1) return "A loop over the input in " + where + " contains a halving loop, giving about n × log n steps.";
        return "Loops in " + where + " are nested " + n + " levels deep and each can run up to n times, giving about n^" + n + " steps.";
    }

    private Pattern sortPattern(Language lang) {
        switch (lang) {
            case PYTHON: return SORT_PY;
            case CPP: return SORT_CPP;
            default: return SORT_JAVA;
        }
    }

    private boolean callsLoopingHelper(FunctionInfo f, List<FunctionInfo> all, Map<String, Complexity> loopMap) {
        for (FunctionInfo g : all) {
            if (g.name().equals(f.name())) continue;
            Complexity c = loopMap.get(g.name());
            if (c != null && c.getNPower() >= 1 && CodeUtils.countSelfCalls(f.body(), g.name()) > 0) return true;
        }
        return false;
    }

    /** Returns {Complexity, reason} for a recursive function. */
    private Object[] recursion(FunctionInfo f, String wholeClean, boolean hasLoop) {
        String body = f.body();
        int calls = f.selfCalls();
        boolean halving = HALVING_REC.matcher(body).find();
        String who = "'" + f.name() + "'";

        if (PIVOT.matcher(wholeClean).find() && calls >= 2) {
            return new Object[]{Complexity.withLabel(Complexity.N_LOG_N, "O(n log n) average, O(n²) worst case"),
                    "Recursive " + who + " partitions around a pivot: n log n on average, but n² if the pivot is always bad."};
        }
        if (calls >= 2) {
            if (halving && MID_INDEX.matcher(body).find()) {
                return new Object[]{Complexity.LOG, "Recursive " + who + " searches only one half each time, so about log n calls."};
            }
            if (halving) {
                return hasLoop
                        ? new Object[]{Complexity.N_LOG_N, "Recursive " + who + " splits the input in half (log n levels) and does linear work per level."}
                        : new Object[]{Complexity.LINEAR, "Recursive " + who + " splits the input in half and visits every element once."};
            }
            if (TREE_LIKE.matcher(body).find()) {
                return new Object[]{Complexity.LINEAR, "Recursive " + who + " visits each tree node once."};
            }
            if (MEMO.matcher(wholeClean).find()) {
                return new Object[]{Complexity.LINEAR, "Recursive " + who + " makes several calls but appears to reuse stored results (memoization)."};
            }
            return new Object[]{Complexity.EXPONENTIAL, "Recursive " + who + " calls itself more than once without halving the input or storing results, so the number of calls can double each level."};
        }
        if (halving) {
            return new Object[]{Complexity.LOG, "Recursive " + who + " halves the problem on every call."};
        }
        if (hasLoop) {
            return new Object[]{Complexity.QUADRATIC, "Recursive " + who + " runs a loop on each of about n calls."};
        }
        return new Object[]{Complexity.LINEAR, "Recursive " + who + " makes about n calls, one per element / step."};
    }

    // ------------------------------------------------------------------ space
    private Object[] estimateSpace(Language lang, String clean, List<FunctionInfo> targets, boolean wholeFile) {
        String text;
        if (wholeFile) {
            text = clean;
        } else {
            StringBuilder sb = new StringBuilder();
            for (FunctionInfo f : targets) sb.append(f.body()).append('\n');
            text = sb.toString();
        }
        Complexity best = Complexity.CONSTANT;
        String why = "Only a few simple variables are used, so extra memory does not grow with the input.";

        List<Object[]> hits = new ArrayList<>();
        switch (lang) {
            case JAVA: javaSpace(text, hits); break;
            case CPP: cppSpace(text, hits); break;
            default: pythonSpace(text, hits); break;
        }
        for (Object[] h : hits) {
            if (((Complexity) h[0]).rank() > best.rank()) {
                best = (Complexity) h[0];
                why = (String) h[1];
            }
        }

        for (FunctionInfo f : targets) {
            if (!f.isRecursive()) continue;
            boolean halves = HALVING_REC.matcher(f.body()).find();
            boolean logDeep = halves && (f.selfCalls() == 1 || MID_INDEX.matcher(f.body()).find());
            Complexity rc = logDeep ? Complexity.LOG : Complexity.LINEAR;
            boolean quick = f.selfCalls() >= 2 && PIVOT.matcher(clean).find();
            if (quick) rc = Complexity.withLabel(Complexity.LOG, "O(log n) average, O(n) worst case");
            if (rc.rank() > best.rank()) {
                best = rc;
                why = quick ? "Recursion in '" + f.name() + "' goes about log n calls deep on average, but up to n deep if the pivot is always bad."
                        : rc == Complexity.LINEAR
                        ? "Recursion in '" + f.name() + "' keeps up to n calls on the call stack."
                        : "Recursion in '" + f.name() + "' goes only about log n calls deep.";
            }
        }
        return new Object[]{best, why};
    }

    private static final String GROWS = "A collection / array whose size depends on the input is created, so extra memory grows with n.";
    private static final String TWO_D = "A 2-dimensional structure (n × n or n × m) is created, so extra memory grows like n².";

    private void javaSpace(String t, List<Object[]> hits) {
        Matcher m2 = Pattern.compile("new\\s+\\w+\\s*\\[([^\\]]*)\\]\\s*\\[").matcher(t);
        while (m2.find()) if (hasLetter(m2.group(1))) hits.add(new Object[]{Complexity.QUADRATIC, TWO_D});
        Matcher m1 = Pattern.compile("new\\s+[\\w<>]+\\s*\\[([^\\]]*)\\]").matcher(t);
        while (m1.find()) if (hasLetter(m1.group(1))) hits.add(new Object[]{Complexity.LINEAR, GROWS});
        if (CodeUtils.find("new\\s+(?:ArrayList|LinkedList|HashMap|HashSet|TreeMap|TreeSet|LinkedHashMap|LinkedHashSet|ArrayDeque|Stack|PriorityQueue|Vector|Hashtable|StringBuilder)\\b", t))
            hits.add(new Object[]{Complexity.LINEAR, "A collection (list / map / set / StringBuilder ...) is created and can grow with the input."});
        if (CodeUtils.find("\\.toCharArray\\(\\)|\\.split\\(|Arrays\\.copyOf|\\.clone\\(\\)|\\.toArray\\(", t))
            hits.add(new Object[]{Complexity.LINEAR, "A copy of the input (toCharArray / split / copyOf / clone) is made."});
    }

    private void cppSpace(String t, List<Object[]> hits) {
        if (CodeUtils.find("vector\\s*<\\s*vector|\\b(?:int|long|char|double|float|bool)\\s+\\w+\\s*\\[[^\\]]*[A-Za-z_][^\\]]*\\]\\s*\\[", t))
            hits.add(new Object[]{Complexity.QUADRATIC, TWO_D});
        Matcher c = Pattern.compile("\\b(?:std::)?(?:vector|map|unordered_map|set|unordered_set|stack|queue|priority_queue|deque|list|multiset|multimap|string)\\s*<").matcher(t);
        while (c.find()) {
            int open = c.end() - 1;
            int depth = 0, i = open;
            for (; i < t.length(); i++) {
                if (t.charAt(i) == '<') depth++;
                else if (t.charAt(i) == '>') { depth--; if (depth == 0) break; }
            }
            int after = CodeUtils.skipWs(t, i + 1);
            char ch = after < t.length() ? t.charAt(after) : ' ';
            if (ch != '&' && ch != '*') {                              // a reference is not new memory
                hits.add(new Object[]{Complexity.LINEAR, "An STL container (vector / map / set / queue ...) is created and can grow with the input."});
                break;
            }
        }
        if (CodeUtils.find("\\b(?:int|long|char|double|float|bool|string)\\s+\\w+\\s*\\[\\s*[^\\]\\d\\s][^\\]]*\\]", t))
            hits.add(new Object[]{Complexity.LINEAR, "An array whose size depends on a variable is declared."});
        Matcher nw = Pattern.compile("new\\s+\\w+\\s*\\[([^\\]]*)\\]").matcher(t);
        while (nw.find()) if (hasLetter(nw.group(1))) hits.add(new Object[]{Complexity.LINEAR, GROWS});
        if (CodeUtils.find("\\bmalloc\\s*\\(|\\bcalloc\\s*\\(", t))
            hits.add(new Object[]{Complexity.LINEAR, "Memory is allocated dynamically with malloc/calloc."});
    }

    private void pythonSpace(String t, List<Object[]> hits) {
        if (CodeUtils.find("\\[\\s*\\[[^\\[\\]]*\\]\\s*\\*\\s*\\w+\\s+for\\b|\\[\\s*\\[[^\\[\\]]*\\bfor\\b[^\\]]*\\]\\s*for\\b", t))
            hits.add(new Object[]{Complexity.QUADRATIC, TWO_D});
        if (CodeUtils.find("\\[\\s*\\w*\\s*\\]\\s*\\*\\s*[A-Za-z_]", t)
                || CodeUtils.find("\\b(?:list|dict|set|deque|defaultdict|Counter|sorted|reversed)\\s*\\(", t)
                || CodeUtils.find("=\\s*(?:\\[\\]|\\{\\}|set\\(\\))", t)
                || CodeUtils.find("[\\[{][^\\]}\\n]*\\bfor\\b", t)
                || CodeUtils.find("\\.split\\(", t)
                || CodeUtils.find("\\w\\[[^\\]\\[\\n]*:[^\\]\\[\\n]*\\]", t))
            hits.add(new Object[]{Complexity.LINEAR, "A list / dict / set / copy is created and can grow with the input."});
    }

    private static boolean hasLetter(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i)) || s.charAt(i) == '_') return true;
        return false;
    }
}
