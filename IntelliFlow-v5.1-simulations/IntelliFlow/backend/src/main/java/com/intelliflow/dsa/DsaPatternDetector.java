package com.intelliflow.dsa;

import com.intelliflow.analyzer.CodeUtils;
import com.intelliflow.analyzer.FunctionInfo;
import com.intelliflow.analyzer.Language;
import com.intelliflow.complexity.LoopScanner;
import com.intelliflow.dto.PatternInfo;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detects common DSA patterns with simple regular-expression rules.
 * Every result is labelled "Detected (rule-based)" - it is a strong hint, not a proof.
 */
@Component
public class DsaPatternDetector {

    public static final String LABEL = "Detected (rule-based)";

    private static final String LOOP = "\\b(?:for|while)\\b";
    private static final Pattern TWO_PTR_WHILE = Pattern.compile(
            "\\bwhile\\s*\\(?\\s*(\\w+)\\s*(?:<=|<)\\s*(\\w+)\\s*\\)?");
    private static final Pattern MERGE_PTR_WHILE = Pattern.compile(
            "\\bwhile\\s*\\(?\\s*(\\w+)\\s*<\\s*(\\w+)\\s*(?:&&|\\band\\b)\\s*(\\w+)\\s*<\\s*(\\w+)");
    private static final Pattern IF_EXIT_BRACE = Pattern.compile("if\\s*\\(([^\\n{;]*?)\\)\\s*\\{?\\s*(?:return|break)\\b");
    private static final Pattern IF_EXIT_PY = Pattern.compile("\\bif\\s+([^:\\n]*):\\s*(?:return|break)\\b");
    private static final Pattern FOREACH_BRACE = Pattern.compile("for\\s*\\(\\s*(?:final\\s+)?[\\w<>\\[\\]:,&*\\s]+?\\s+[&*]?(\\w+)\\s*:\\s*[^;)]+\\)");
    private static final Pattern FOREACH_PY = Pattern.compile("\\bfor\\s+(\\w+)\\s+in\\b");

    public List<PatternInfo> detect(Language lang, String c, List<FunctionInfo> fns) {
        List<PatternInfo> out = new ArrayList<>();
        boolean hasLoop = CodeUtils.find(LOOP, c);
        int nested = LoopScanner.scan(lang, c).getNPower();
        String noNew = c.replaceAll("new\\s+[\\w<>]+\\s*\\[[^\\]]*\\]", "NEWARR");

        // ---------- Binary Search (computed first because other rules use it)
        boolean libBinary = CodeUtils.find("\\b(?:binarySearch|binary_search|lower_bound|upper_bound|bisect(?:_left|_right)?)\\s*\\(", c);
        // low/high style variables are moved to mid (or mid +/- 1), or mid is used as an index in a recursive search
        boolean shrinkAssign = CodeUtils.find("\\b(?:low|high|left|right|lo|hi|l|r|start|end|begin|first|last)\\s*=\\s*mid\\b", c);
        boolean indexMid = CodeUtils.find("\\[\\s*mid\\s*\\]|\\.get\\(\\s*mid\\s*\\)|\\.at\\(\\s*mid\\s*\\)", c);
        boolean recursiveMid = fns.stream().anyMatch(FunctionInfo::isRecursive) && indexMid
                && CodeUtils.find("\\bmid\\s*[+-]\\s*1\\b", c);
        boolean midBinary = CodeUtils.find("\\bmid\\s*=", c) && (shrinkAssign || recursiveMid);
        boolean binary = libBinary || midBinary;

        // ---------- 1. Array Traversal
        boolean forEach = lang == Language.PYTHON ? CodeUtils.find(FOREACH_PY.pattern(), c)
                : CodeUtils.find(FOREACH_BRACE.pattern(), c);
        boolean indexing = CodeUtils.find("\\w+\\s*\\[\\s*[\\w+\\-*/ ]+\\s*\\]|\\.(?:get|charAt|at)\\(\\s*\\w+\\s*\\)", noNew);
        if (hasLoop && (forEach || indexing)) {
            add(out, "Array Traversal", "A loop visits the elements of an array / list / string one by one.");
        }

        // ---------- 2. Linear Search
        if (!binary && hasLoop && linearSearch(lang, c)) {
            add(out, "Linear Search", "A loop checks each element against a target and returns / breaks when it is found.");
        } else if (!binary && CodeUtils.find("\\.indexOf\\(|\\.contains\\(|\\bstd::find\\s*\\(|\\bfind\\s*\\(\\s*\\w+\\.begin|\\w+\\.index\\(", c)) {
            add(out, "Linear Search", "A built-in search (indexOf / contains / find / index) scans the collection from the start.");
        }

        // ---------- 3. Binary Search
        if (binary) {
            add(out, "Binary Search", libBinary
                    ? "A built-in binary search function is used (it needs a sorted collection)."
                    : "A middle index ('mid') is computed and half of the search range is discarded each step (low/high move to mid ± 1).");
        }

        // ---------- 4. Two Pointer
        String two = twoPointer(c);
        if (two != null) add(out, "Two Pointer", two);

        // ---------- 5. Sliding Window
        String sw = slidingWindow(c);
        if (sw != null) add(out, "Sliding Window", sw);

        // ---------- 6. Hashing
        String hash = hashing(lang, c);
        if (hash != null) add(out, "Hashing", hash);

        // ---------- 7. Sorting
        detectSorting(lang, c, fns, nested, out);

        // ---------- 8. Stack
        if (stack(lang, c)) add(out, "Stack", "Elements are pushed and popped from the same end (Last-In-First-Out).");

        // ---------- 9. Queue
        String q = queue(lang, c);
        if (q != null) add(out, "Queue", q);

        // ---------- 10. Recursion
        List<String> recNames = new ArrayList<>();
        for (FunctionInfo f : fns) if (f.isRecursive()) recNames.add("'" + f.name() + "'");
        if (!recNames.isEmpty()) {
            add(out, "Recursion", "Function " + String.join(", ", recNames)
                    + " calls itself to solve a smaller version of the same problem.");
        }

        // ---------- 11. Linked List
        String ll = linkedList(lang, c);
        if (ll != null) add(out, "Linked List", ll);

        // ---------- 12. Tree Traversal
        String tree = tree(c, !recNames.isEmpty(), q != null);
        if (tree != null) add(out, "Tree Traversal", tree);

        return out;
    }

    /** Helper used by analyzers: does a recursive function look like it has a stopping condition? */
    public static boolean hasBaseCase(FunctionInfo f) {
        return CodeUtils.find("\\bif\\b|\\?|\\bswitch\\b|\\bcase\\b|\\belif\\b", f.body());
    }

    // ------------------------------------------------------------------------- individual rules
    private boolean linearSearch(Language lang, String c) {
        Set<String> loopVars = new LinkedHashSet<>();
        Matcher fe = (lang == Language.PYTHON ? FOREACH_PY : FOREACH_BRACE).matcher(c);
        while (fe.find()) loopVars.add(fe.group(1));
        Matcher m = (lang == Language.PYTHON ? IF_EXIT_PY : IF_EXIT_BRACE).matcher(c);
        while (m.find()) {
            String cond = m.group(1);
            if (!(cond.contains("==") || cond.contains(".equals("))) continue;
            boolean indexed = cond.contains("[") || cond.contains(".get(") || cond.contains("charAt(") || cond.contains(".at(");
            boolean usesLoopVar = false;
            for (String v : loopVars) if (CodeUtils.find("\\b" + Pattern.quote(v) + "\\b", cond)) usesLoopVar = true;
            if (indexed || usesLoopVar) return true;
        }
        return false;
    }

    private String twoPointer(String c) {
        Matcher w = TWO_PTR_WHILE.matcher(c);
        while (w.find()) {
            String a = w.group(1), b = w.group(2);
            if (a.equals(b) || isNumber(a) || isNumber(b)) continue;
            String tail = c.substring(w.end(), Math.min(c.length(), w.end() + 1200));
            if (increments(a, tail) && decrements(b, tail)) {
                return "Two indices ('" + a + "' and '" + b + "') move towards each other inside a while loop: one goes up, the other goes down.";
            }
        }
        Matcher mg = MERGE_PTR_WHILE.matcher(c);
        while (mg.find()) {
            String a = mg.group(1), b = mg.group(3);
            String tail = c.substring(mg.end(), Math.min(c.length(), mg.end() + 1200));
            if (!a.equals(b) && increments(a, tail) && increments(b, tail)) {
                return "Two indices ('" + a + "' and '" + b + "') walk through two sequences at the same time (like merging two sorted lists).";
            }
        }
        if (CodeUtils.find("\\bslow\\b", c) && CodeUtils.find("\\bfast\\b", c)) {
            return "A 'slow' and a 'fast' pointer move through the structure at different speeds.";
        }
        if (CodeUtils.find("for\\s*\\([^;]*;\\s*\\w+\\s*<=?\\s*\\w+\\s*;[^)]*(?:\\+\\+[^)]*--|--[^)]*\\+\\+)", c)) {
            return "A for-loop moves one index up and another index down at the same time.";
        }
        return null;
    }

    private boolean increments(String v, String tail) {
        String q = Pattern.quote(v);
        return CodeUtils.find("\\b" + q + "\\s*(?:\\+\\+|\\+=\\s*1\\b)|\\+\\+\\s*" + q + "\\b|\\b" + q + "\\s*=\\s*" + q + "\\s*\\+\\s*1\\b", tail);
    }

    private boolean decrements(String v, String tail) {
        String q = Pattern.quote(v);
        return CodeUtils.find("\\b" + q + "\\s*(?:--|-=\\s*1\\b)|--\\s*" + q + "\\b|\\b" + q + "\\s*=\\s*" + q + "\\s*-\\s*1\\b", tail);
    }

    private String slidingWindow(String c) {
        if (CodeUtils.find("(?i)\\bwindow\\w*", c)) {
            return "A 'window' of consecutive elements is kept and moved across the data.";
        }
        if (CodeUtils.find(LOOP, c) && CodeUtils.find(
                "\\b(\\w+)\\s*\\+=\\s*[^;\\n]*\\[[^\\]\\n]+\\][\\s\\S]{0,300}?\\b\\1\\s*-=\\s*[^;\\n]*\\[[^\\]\\n]+\\]", c)) {
            return "A running total is updated by adding the new element and subtracting the element that leaves the window.";
        }
        boolean leftMoves = CodeUtils.find("\\b(?:left|start|l|lo)\\s*(?:\\+\\+|\\+=\\s*1\\b)", c);
        boolean rightLoop = CodeUtils.find("\\bfor\\b\\s*\\(?[^\\n{:]*\\b(?:right|end|r|j)\\b", c);
        if (leftMoves && rightLoop) {
            return "The right end of a window moves in a for-loop while the left end is moved forward when needed (variable-size window).";
        }
        return null;
    }

    private String hashing(Language lang, String c) {
        switch (lang) {
            case JAVA:
                if (CodeUtils.find("\\b(?:HashMap|HashSet|Hashtable|LinkedHashMap|LinkedHashSet|ConcurrentHashMap)\\b", c))
                    return "A hash-based collection (HashMap / HashSet) gives O(1) average lookup by key.";
                break;
            case CPP:
                if (CodeUtils.find("\\bunordered_(?:map|set|multimap|multiset)\\b", c))
                    return "An unordered_map / unordered_set (hash table) gives O(1) average lookup by key.";
                break;
            default:
                if (CodeUtils.find("\\b(?:dict|set|Counter|defaultdict|OrderedDict)\\s*\\(|=\\s*\\{\\s*\\}|\\{[^{}\\n]*:[^{}\\n]*\\}", c))
                    return "A dict / set / Counter (hash table) gives O(1) average lookup by key.";
        }
        return null;
    }

    private void detectSorting(Language lang, String c, List<FunctionInfo> fns, int nested, List<PatternInfo> out) {
        String libRegex = lang == Language.PYTHON ? "\\bsorted\\s*\\(|\\.sort\\s*\\("
                : lang == Language.CPP ? "\\b(?:std::)?(?:stable_)?sort\\s*\\(|\\.sort\\s*\\("
                : "\\b(?:Arrays|Collections)\\.sort\\s*\\(|\\.sort\\s*\\(|\\.sorted\\s*\\(";
        boolean lib = CodeUtils.find(libRegex, c);
        List<String[]> manual = new ArrayList<>();

        boolean bubble = nested >= 2 && CodeUtils.find(
                "\\[\\s*(\\w+)\\s*\\]\\s*[<>]=?\\s*\\w+\\s*\\[\\s*\\1\\s*\\+\\s*1\\s*\\]|\\[\\s*(\\w+)\\s*-\\s*1\\s*\\]\\s*[<>]=?\\s*\\w+\\s*\\[\\s*\\2\\s*\\]", c);
        boolean selection = nested >= 2 && CodeUtils.find("\\b(?:minIdx|min_idx|minIndex|min_index|minPos|min_pos|minPosition)\\b", c);
        boolean insertion = CodeUtils.find("\\bkey\\s*=\\s*\\w+\\s*\\[", c) && CodeUtils.find("\\bwhile\\b[^\\n]*>\\s*key", c);
        boolean merge = false, quick = false;
        for (FunctionInfo f : fns) {
            if (f.selfCalls() >= 2) {
                boolean halving = CodeUtils.find("\\bmid\\b|/\\s*2\\b|//\\s*2\\b|>>\\s*1\\b", f.body());
                boolean midIndex = CodeUtils.find("\\[\\s*mid\\s*\\]", f.body());
                boolean mergeName = f.name().toLowerCase().contains("merge")
                        || fns.stream().anyMatch(g -> g.name().toLowerCase().contains("merge"));
                if (halving && !midIndex && (mergeName || f.name().toLowerCase().contains("sort"))) merge = true;
                if (CodeUtils.find("(?i)\\b(?:partition|pivot)\\b", c)) quick = true;
            }
        }
        if (merge) quick = false;

        if (bubble) manual.add(new String[]{"Bubble Sort", "Neighbouring elements are compared inside nested loops and swapped when they are in the wrong order."});
        else if (selection) manual.add(new String[]{"Selection Sort", "The index of the smallest remaining element is found in an inner loop and moved to its place."});
        else if (insertion) manual.add(new String[]{"Insertion Sort", "Each element ('key') is inserted into the already-sorted part on its left."});
        if (merge) manual.add(new String[]{"Merge Sort", "The array is split in halves recursively and the sorted halves are merged."});
        if (quick) manual.add(new String[]{"Quick Sort", "The array is partitioned around a pivot and both parts are sorted recursively."});

        if (lib || !manual.isEmpty()) {
            String why = lib && manual.isEmpty() ? "A built-in sort function is used (usually O(n log n))."
                    : "The code sorts data: " + manual.get(0)[0] + " logic was recognised.";
            add(out, "Sorting", why);
            for (String[] m : manual) add(out, m[0], m[1]);
        }
    }

    private boolean stack(Language lang, String c) {
        switch (lang) {
            case JAVA:
                return CodeUtils.find("\\bStack\\s*<|new\\s+Stack\\b", c)
                        || (CodeUtils.find("\\.push\\(", c) && CodeUtils.find("\\.pop\\(", c));
            case CPP:
                return CodeUtils.find("\\bstack\\s*<", c)
                        || (CodeUtils.find("\\.push\\(", c) && CodeUtils.find("\\.pop\\(", c) && CodeUtils.find("\\.top\\(", c));
            default:
                return CodeUtils.find("\\bstack\\b|\\bstk\\b", c)
                        || (CodeUtils.find("\\.append\\(", c) && CodeUtils.find("\\.pop\\(\\s*\\)", c));
        }
    }

    private String queue(Language lang, String c) {
        String why = "Elements are added at the back and removed from the front (First-In-First-Out).";
        switch (lang) {
            case JAVA:
                if (CodeUtils.find("\\bPriorityQueue\\s*<", c)) return "A PriorityQueue always gives the element with the highest priority first.";
                if (CodeUtils.find("\\bQueue\\s*<|\\.(?:offer|poll)\\(|\\.(?:addLast|pollFirst)\\(", c)) return why;
                break;
            case CPP:
                if (CodeUtils.find("\\bpriority_queue\\s*<", c)) return "A priority_queue always gives the element with the highest priority first.";
                if (CodeUtils.find("\\bqueue\\s*<|\\bdeque\\s*<|\\.pop_front\\(", c)) return why;
                break;
            default:
                if (CodeUtils.find("\\bheapq\\b", c)) return "A heap (heapq) works as a priority queue: the smallest element comes out first.";
                if (CodeUtils.find("\\bpopleft\\s*\\(|\\bdeque\\s*\\(|\\bqueue\\b|\\.pop\\(\\s*0\\s*\\)", c)) return why;
        }
        return null;
    }

    private String linkedList(Language lang, String c) {
        boolean nodeClass = CodeUtils.find("\\b\\w*Node\\b", c);
        boolean next = CodeUtils.find("\\bnext\\b", c);
        if (nodeClass && next) {
            boolean reverse = CodeUtils.find("\\bprev\\w*\\b", c) && CodeUtils.find("(?:\\.|->)next\\s*=", c);
            return "Nodes are linked together using a 'next' reference" + (reverse ? " and the links are re-pointed (list reversal)." : ".");
        }
        if (lang == Language.JAVA && CodeUtils.find("\\bLinkedList\\s*<", c)) return "java.util.LinkedList (a doubly linked list) is used.";
        if (lang == Language.CPP && CodeUtils.find("\\blist\\s*<", c)) return "std::list (a doubly linked list) is used.";
        return null;
    }

    private String tree(String c, boolean recursive, boolean queueUsed) {
        boolean members = CodeUtils.find("(?:\\.|->)left\\b", c) && CodeUtils.find("(?:\\.|->)right\\b", c);
        boolean nodeFields = CodeUtils.find("\\bTreeNode\\b|\\bBinaryTree\\b", c) && CodeUtils.find("\\bleft\\b", c) && CodeUtils.find("\\bright\\b", c);
        if (!members && !nodeFields) return null;
        Matcher m = Pattern.compile("(?i)\\b(inorder|preorder|postorder|level_?order)\\w*").matcher(c);
        String kind = m.find() ? m.group(1).toLowerCase() + " traversal" : null;
        if (kind == null) kind = queueUsed && !recursive ? "level-order (BFS) traversal" : recursive ? "recursive (depth-first) traversal" : "traversal";
        return "Tree nodes with left / right children are visited using " + kind + ".";
    }

    private static boolean isNumber(String s) {
        return !s.isEmpty() && Character.isDigit(s.charAt(0));
    }

    private static void add(List<PatternInfo> out, String name, String reason) {
        for (PatternInfo p : out) if (p.name().equals(name)) return;
        out.add(new PatternInfo(name, reason, LABEL));
    }
}
