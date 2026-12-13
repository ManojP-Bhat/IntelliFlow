package com.intelliflow.complexity;

import com.intelliflow.analyzer.CodeUtils;
import com.intelliflow.analyzer.Language;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.regex.Pattern;

/**
 * Finds how deeply loops are nested and whether a loop "halves" its work (logarithmic).
 * Result is a Complexity such as O(n), O(n²) or O(log n).
 * This is a simple rule-based scanner, not a full parser.
 */
public final class LoopScanner {

    private LoopScanner() {
    }

    /** Signs that a loop shrinks / grows by a constant factor: i *= 2, n /= 2, n >>= 1, low = mid + 1 ... */
    private static final Pattern HALVING = Pattern.compile(
            "(?:\\*=|/=|//=)\\s*[2-9]\\d*"
                    + "|(?:>>=|<<=)\\s*\\d+"
                    + "|\\b(\\w+)\\s*=\\s*\\1\\s*(?:\\*|//|/|>>|<<)\\s*[1-9]"
                    + "|\\b(?:low|high|left|right|lo|hi|l|r|start|end|begin|first|last)\\s*=\\s*mid\\b");

    private static boolean halving(String text) {
        return HALVING.matcher(text).find();
    }

    public static Complexity scan(Language lang, String code) {
        return lang == Language.PYTHON ? scanPython(code) : scanBrace(code);
    }

    // ------------------------------------------------------------------ Java / C++ (braces)
    private static Complexity scanBrace(String s) {
        int n = s.length();
        int i = 0;
        Deque<Integer> stack = new ArrayDeque<>();
        int curN = 0, curLog = 0, inN = 0, inLog = 0, pending = 0;
        int[] best = {0, 0};

        while (i < n) {
            char c = s.charAt(i);
            if (Character.isLetter(c) || c == '_') {
                int st = i;
                while (i < n && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_')) i++;
                String w = s.substring(st, i);
                if (st > 0 && s.charAt(st - 1) == '.') continue;      // obj.for / obj.while is not a loop
                if (w.equals("for") || w.equals("while")) {
                    int j = CodeUtils.skipWs(s, i);
                    if (j < n && s.charAt(j) == '(') {
                        int close = CodeUtils.matchParen(s, j);
                        if (close < 0) break;
                        String header = s.substring(j + 1, close);
                        int k = CodeUtils.skipWs(s, close + 1);
                        if (k < n && s.charAt(k) == '{') {
                            int end = CodeUtils.matchBrace(s, k);
                            String block = s.substring(k, end < 0 ? n : end + 1);
                            boolean log = w.equals("for") ? halving(header) : halving(header + "\n" + ownText(block));
                            pending = log ? 2 : 1;
                        } else if (k < n && s.charAt(k) == ';') {
                            // "do { } while (x);" tail or an empty loop - nothing to count
                        } else {
                            int semi = s.indexOf(';', k);
                            String stmt = s.substring(k, semi < 0 ? n : semi);
                            boolean log = halving(header + "\n" + (w.equals("for") ? "" : stmt));
                            if (log) inLog++; else inN++;
                            update(best, curN + inN, curLog + inLog);
                        }
                        i = close + 1;
                    }
                } else if (w.equals("do")) {
                    int k = CodeUtils.skipWs(s, i);
                    if (k < n && s.charAt(k) == '{') {
                        int end = CodeUtils.matchBrace(s, k);
                        pending = halving(ownText(s.substring(k, end < 0 ? n : end + 1))) ? 2 : 1;
                    }
                }
                continue;
            }
            if (c == '{') {
                stack.push(pending);
                if (pending == 1) curN++;
                else if (pending == 2) curLog++;
                if (pending != 0) update(best, curN + inN, curLog + inLog);
                pending = 0;
            } else if (c == '}') {
                if (!stack.isEmpty()) {
                    int t = stack.pop();
                    if (t == 1) curN--;
                    else if (t == 2) curLog--;
                }
            } else if (c == ';') {
                inN = 0;
                inLog = 0;
            }
            i++;
        }
        return Complexity.of(best[0], best[1]);
    }

    /** The text of a loop block without the blocks of loops nested inside it. */
    private static String ownText(String block) {
        StringBuilder sb = new StringBuilder();
        int n = block.length();
        int i = 1;                                                    // skip the opening '{'
        while (i < n) {
            char c = block.charAt(i);
            if (Character.isLetter(c) || c == '_') {
                int st = i;
                while (i < n && (Character.isLetterOrDigit(block.charAt(i)) || block.charAt(i) == '_')) i++;
                String w = block.substring(st, i);
                if (w.equals("for") || w.equals("while")) {
                    int j = CodeUtils.skipWs(block, i);
                    if (j < n && block.charAt(j) == '(') {
                        int close = CodeUtils.matchParen(block, j);
                        int k = close < 0 ? n : CodeUtils.skipWs(block, close + 1);
                        if (k < n && block.charAt(k) == '{') {
                            int end = CodeUtils.matchBrace(block, k);
                            i = end < 0 ? n : end + 1;
                            continue;
                        }
                    }
                }
                sb.append(w);
                continue;
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ Python (indentation)
    private static Complexity scanPython(String s) {
        String[] lines = s.split("\n", -1);
        int m = lines.length;
        int[] ind = new int[m];
        boolean[] blank = new boolean[m];
        for (int i = 0; i < m; i++) {
            blank[i] = lines[i].isBlank();
            ind[i] = CodeUtils.indentOf(lines[i]);
        }
        Deque<int[]> stack = new ArrayDeque<>();                      // {indent, type}
        int curN = 0, curLog = 0;
        int[] best = {0, 0};
        for (int i = 0; i < m; i++) {
            if (blank[i]) continue;
            while (!stack.isEmpty() && stack.peek()[0] >= ind[i]) {
                int[] t = stack.pop();
                if (t[1] == 1) curN--; else curLog--;
            }
            String t = lines[i].trim();
            if (isPyLoop(t)) {
                boolean log = pyHalving(lines, ind, blank, i);
                stack.push(new int[]{ind[i], log ? 2 : 1});
                if (log) curLog++; else curN++;
                update(best, curN, curLog);
            } else {
                int extra = CodeUtils.count("\\bfor\\b", t);          // loops inside comprehensions
                if (extra > 0) update(best, curN + extra, curLog);
            }
        }
        return Complexity.of(best[0], best[1]);
    }

    private static boolean isPyLoop(String t) {
        return t.startsWith("for ") || t.startsWith("while ") || t.startsWith("while(") || t.startsWith("async for ");
    }

    private static boolean pyHalving(String[] lines, int[] ind, boolean[] blank, int i) {
        String header = lines[i].trim();
        if (header.startsWith("for ") || header.startsWith("async for ")) return halving(header);
        StringBuilder sb = new StringBuilder(header).append('\n');
        int j = i + 1;
        while (j < lines.length) {
            if (blank[j]) { j++; continue; }
            if (ind[j] <= ind[i]) break;
            if (isPyLoop(lines[j].trim())) {                           // skip nested loop blocks
                int k = j + 1;
                while (k < lines.length && (blank[k] || ind[k] > ind[j])) k++;
                j = k;
                continue;
            }
            sb.append(lines[j]).append('\n');
            j++;
        }
        return halving(sb.toString());
    }

    private static void update(int[] best, int n, int log) {
        if (n > best[0] || (n == best[0] && log > best[1])) {
            best[0] = n;
            best[1] = log;
        }
    }
}
