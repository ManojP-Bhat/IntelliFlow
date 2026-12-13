package com.intelliflow.analyzer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small helpers shared by all analyzers: comment/string removal, function finding, bracket matching. */
public final class CodeUtils {

    private CodeUtils() {
    }

    // ---------------------------------------------------------------------------------------
    // 1. Remove comments and string contents (so words inside them do not confuse the rules)
    // ---------------------------------------------------------------------------------------
    public static String clean(String code, Language lang) {
        boolean py = lang == Language.PYTHON;
        String src = code.replace("\r\n", "\n").replace('\r', '\n');
        int n = src.length();
        StringBuilder out = new StringBuilder(n);
        int i = 0;
        while (i < n) {
            char c = src.charAt(i);
            char next = i + 1 < n ? src.charAt(i + 1) : '\0';

            if (!py && c == '/' && next == '/') {              // // comment
                while (i < n && src.charAt(i) != '\n') i++;
                continue;
            }
            if (!py && c == '/' && next == '*') {              // /* comment */
                i += 2;
                while (i < n && !(src.charAt(i) == '*' && i + 1 < n && src.charAt(i + 1) == '/')) {
                    if (src.charAt(i) == '\n') out.append('\n');
                    i++;
                }
                i += 2;
                continue;
            }
            if (py && c == '#') {                              // # comment
                while (i < n && src.charAt(i) != '\n') i++;
                continue;
            }
            if (c == '"' || (py && c == '\'')) {               // triple-quoted strings / docstrings / text blocks
                String q = String.valueOf(c).repeat(3);
                if (src.startsWith(q, i)) {
                    i += 3;
                    out.append("\"\"");
                    while (i < n && !src.startsWith(q, i)) {
                        if (src.charAt(i) == '\n') out.append('\n');
                        i++;
                    }
                    i += 3;
                    continue;
                }
            }
            if (c == '"' || c == '\'') {                       // normal string or char literal
                out.append(c);
                i++;
                while (i < n && src.charAt(i) != c && src.charAt(i) != '\n') {
                    if (src.charAt(i) == '\\') i++;
                    i++;
                }
                out.append(c);
                if (i < n && src.charAt(i) == c) i++;
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    /** Number of lines that are comments (or docstrings) in the ORIGINAL code. */
    public static int countCommentLines(String raw, Language lang) {
        int count = 0;
        boolean inBlock = false;
        for (String line : raw.split("\n")) {
            String t = line.trim();
            if (lang == Language.PYTHON) {
                if (t.startsWith("#") || t.contains("\"\"\"") || t.contains("'''")) count++;
            } else {
                if (inBlock) {
                    count++;
                    if (t.contains("*/")) inBlock = false;
                } else if (t.startsWith("//") || t.contains(" //")) {
                    count++;
                } else if (t.startsWith("/*")) {
                    count++;
                    if (!t.contains("*/")) inBlock = true;
                }
            }
        }
        return count;
    }

    // ---------------------------------------------------------------------------------------
    // 2. Bracket matching helpers
    // ---------------------------------------------------------------------------------------
    public static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    /** s.charAt(open) must be '(' ; returns the index of the matching ')' or -1. */
    public static int matchParen(String s, int open) {
        return match(s, open, '(', ')');
    }

    /** s.charAt(open) must be '{' ; returns the index of the matching '}' or -1. */
    public static int matchBrace(String s, int open) {
        return match(s, open, '{', '}');
    }

    private static int match(String s, int open, char o, char c) {
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == o) depth++;
            else if (ch == c) {
                depth--;
                if (depth == 0) return i;
            }
        }
        return -1;
    }

    /** True if (), [] and {} are balanced in the cleaned code. Returns null if OK, otherwise a message. */
    public static String checkBrackets(String clean) {
        java.util.ArrayDeque<int[]> stack = new java.util.ArrayDeque<>();
        int line = 1;
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if (c == '\n') line++;
            if (c == '(' || c == '[' || c == '{') stack.push(new int[]{c, line});
            else if (c == ')' || c == ']' || c == '}') {
                if (stack.isEmpty()) return "Unexpected '" + c + "' on line " + line + ".";
                int[] top = stack.pop();
                char expected = top[0] == '(' ? ')' : top[0] == '[' ? ']' : '}';
                if (c != expected) {
                    return "Mismatched brackets: '" + (char) top[0] + "' opened on line " + top[1]
                            + " but closed with '" + c + "' on line " + line + ".";
                }
            }
        }
        if (!stack.isEmpty()) {
            int[] top = stack.peek();
            return "'" + (char) top[0] + "' opened on line " + top[1] + " is never closed.";
        }
        return null;
    }

    // ---------------------------------------------------------------------------------------
    // 3. Find functions / methods
    // ---------------------------------------------------------------------------------------
    private static final String MODS =
            "(?:(?:public|private|protected|static|final|abstract|synchronized|inline|virtual|constexpr|friend|override|explicit|extern)[ \\t]+)*";
    private static final String TYPE = "([\\w.<>,?:*&\\[\\]][\\w.<>,?:*&\\[\\] \\t]*?)";
    private static final Pattern BRACE_FUNC = Pattern.compile(
            "(?m)^[ \\t]*" + MODS + TYPE + "[ \\t]+[*&]*(\\w+(?:::\\w+)?)[ \\t]*\\(([^;{}]*?)\\)[\\s\\w,.]*\\{");
    private static final Set<String> NOT_A_TYPE = Set.of("else", "return", "new", "throw", "case", "if", "while",
            "for", "switch", "catch", "do", "try", "public", "private", "protected", "static", "final", "abstract",
            "synchronized", "using", "typedef", "delete", "goto", "else if");
    private static final Set<String> NOT_A_NAME = Set.of("if", "for", "while", "switch", "catch", "return", "sizeof",
            "synchronized", "else");
    private static final Pattern PY_DEF = Pattern.compile("^([ \\t]*)(?:async[ \\t]+)?def[ \\t]+(\\w+)[ \\t]*\\((.*)$");

    public static List<FunctionInfo> findFunctions(String clean, Language lang) {
        return lang == Language.PYTHON ? findPythonFunctions(clean) : findBraceFunctions(clean, lang);
    }

    private static List<FunctionInfo> findBraceFunctions(String clean, Language lang) {
        List<FunctionInfo> result = new ArrayList<>();
        Matcher m = BRACE_FUNC.matcher(clean);
        int from = 0;
        while (m.find(from)) {
            from = m.end();
            String type = m.group(1).trim();
            String name = m.group(2);
            if (NOT_A_TYPE.contains(type) || NOT_A_NAME.contains(name)) continue;
            int open = m.end() - 1;
            int end = matchBrace(clean, open);
            if (end < 0) end = clean.length();
            String body = clean.substring(open + 1, end);
            String shortName = name.contains("::") ? name.substring(name.lastIndexOf("::") + 2) : name;
            int startLine = countNewlines(clean, m.start(2)) + 1;
            result.add(new FunctionInfo(shortName, m.group(3).trim(), body, startLine,
                    countNewlines(body, body.length()) + 1, countSelfCalls(body, shortName)));
        }
        return result;
    }

    private static List<FunctionInfo> findPythonFunctions(String clean) {
        List<FunctionInfo> result = new ArrayList<>();
        String[] lines = clean.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            Matcher m = PY_DEF.matcher(lines[i]);
            if (!m.matches()) continue;
            int defIndent = indentOf(lines[i]);
            StringBuilder body = new StringBuilder();
            int count = 0;
            int j = i + 1;
            for (; j < lines.length; j++) {
                if (!lines[j].isBlank() && indentOf(lines[j]) <= defIndent) break;
                body.append(lines[j]).append('\n');
                count++;
            }
            String params = m.group(3);
            int close = params.lastIndexOf(')');
            if (close >= 0) params = params.substring(0, close);
            String name = m.group(2);
            result.add(new FunctionInfo(name, params.trim(), body.toString(), i + 1, count,
                    countSelfCalls(body.toString(), name)));
        }
        return result;
    }

    /** Counts calls like name(...) / this.name(...) / self.name(...), but not other.name(...). */
    public static int countSelfCalls(String body, String name) {
        Pattern p = Pattern.compile("(?<![\\w.])" + Pattern.quote(name) + "\\s*\\(|\\b(?:this|self)\\." + Pattern.quote(name) + "\\s*\\(");
        Matcher m = p.matcher(body);
        int c = 0;
        while (m.find()) c++;
        return c;
    }

    public static int indentOf(String line) {
        int n = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ' ') n++;
            else if (c == '\t') n += 4;
            else break;
        }
        return n;
    }

    public static int countNewlines(String s, int upTo) {
        int c = 0;
        for (int i = 0; i < upTo && i < s.length(); i++) if (s.charAt(i) == '\n') c++;
        return c;
    }

    public static boolean find(String regex, String text) {
        return Pattern.compile(regex).matcher(text).find();
    }

    public static int count(String regex, String text) {
        Matcher m = Pattern.compile(regex).matcher(text);
        int c = 0;
        while (m.find()) c++;
        return c;
    }
}
