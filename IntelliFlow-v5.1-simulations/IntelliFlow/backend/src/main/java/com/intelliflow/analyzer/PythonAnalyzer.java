package com.intelliflow.analyzer;

import com.intelliflow.complexity.ComplexityEstimator;
import com.intelliflow.dsa.DsaPatternDetector;
import com.intelliflow.dto.PatternInfo;
import com.intelliflow.learning.LearningEngine;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Python rules: syntax basics, Pythonic style (PEP 8) and common performance habits. */
@Component
public class PythonAnalyzer extends AbstractAnalyzer {

    public PythonAnalyzer(ComplexityEstimator e, DsaPatternDetector d, LearningEngine l, ScoreCalculator s) {
        super(Language.PYTHON, e, d, l, s);
    }

    @Override
    protected void syntaxChecks(String raw, String clean, List<String> issues) {
        String brackets = CodeUtils.checkBrackets(clean);
        if (brackets != null) issues.add("Syntax: " + brackets);

        String[] lines = clean.split("\n", -1);
        int depth = 0;
        int prevIndent = 0;
        String prev = "";
        boolean reportedIndent = false;
        int colonReports = 0;
        boolean tabs = false, spaces = false;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.isBlank()) continue;
            int startDepth = depth;
            for (char ch : line.toCharArray()) {
                if (ch == '(' || ch == '[' || ch == '{') depth++;
                else if (ch == ')' || ch == ']' || ch == '}') depth = Math.max(0, depth - 1);
            }
            if (line.startsWith("\t") || line.matches("^ *\\t.*")) tabs = true;
            if (line.startsWith("  ")) spaces = true;
            if (startDepth > 0) { prev = line.trim(); continue; }      // continuation line inside brackets

            int indent = CodeUtils.indentOf(line);
            String t = line.trim();
            if (!prev.isEmpty() && indent > prevIndent && !prev.endsWith(":") && !prev.endsWith("\\") && !reportedIndent) {
                issues.add("Syntax: line " + (i + 1) + " is indented more than the previous line, but the previous line does not end with ':' (IndentationError).");
                reportedIndent = true;
            }
            if (t.matches("^(?:if|elif|else|for|while|def|class|try|except|finally|with)\\b.*") && !t.contains(":") && colonReports < 3) {
                issues.add("Syntax: line " + (i + 1) + " ('" + shorten(t) + "') is missing a ':' at the end.");
                colonReports++;
            }
            prevIndent = indent;
            prev = t;
        }
        if (tabs && spaces) {
            issues.add("Tabs and spaces are mixed for indentation. Use 4 spaces everywhere (PEP 8) to avoid a TabError.");
        }
        ifFound("(?m)^\\s*print\\s+[^(\\s=]", clean, issues, "Python 3 needs parentheses: use print(...) instead of print ...");

        // missing imports
        checkImport(clean, issues, "math", "\\bmath\\.", "import math");
        checkImport(clean, issues, "heapq", "\\bheapq\\.", "import heapq");
        checkImport(clean, issues, "bisect", "\\bbisect\\w*\\s*[.(]", "import bisect");
        checkImport(clean, issues, "deque", "\\bdeque\\s*\\(", "from collections import deque");
        checkImport(clean, issues, "Counter", "\\bCounter\\s*\\(", "from collections import Counter");
        checkImport(clean, issues, "defaultdict", "\\bdefaultdict\\s*\\(", "from collections import defaultdict");
    }

    private void checkImport(String clean, List<String> issues, String name, String usage, String fix) {
        boolean used = CodeUtils.find(usage, clean);
        boolean imported = CodeUtils.find("\\bimport\\b[^\\n]*\\b" + name + "\\b|\\bfrom\\s+" + name + "\\b|\\bimport\\s+collections\\b", clean);
        boolean own = CodeUtils.find("\\b(?:def|class)\\s+" + name + "\\b", clean);
        if (used && !imported && !own) issues.add("'" + name + "' is used but not imported. Add: " + fix);
    }

    private String shorten(String s) {
        return s.length() > 40 ? s.substring(0, 40) + "..." : s;
    }

    @Override
    protected void languageReview(String raw, String clean, List<FunctionInfo> fns, List<PatternInfo> patterns,
                                  List<String> issues, List<String> suggestions) {
        // ---- definite problems
        ifFound("(?:==|!=)\\s*None\\b", clean, issues, "Compare with None using 'is None' / 'is not None', not == / !=.");
        ifFound("==\\s*(?:True|False)\\b", clean, issues, "Do not compare with True / False using ==. Write 'if flag:' or 'if not flag:'.");
        ifFound("def\\s+\\w+\\s*\\([^)]*=\\s*(?:\\[\\]|\\{\\}|set\\(\\))", clean, issues,
                "A mutable default argument (list / dict / set) is shared between calls. Use None and create the object inside the function.");
        ifFound("\\bexcept\\s*:", clean, issues, "A bare 'except:' also catches KeyboardInterrupt and hides bugs. Catch a specific exception.");
        ifFound("\\bexcept[^\\n]*:\\s*\\n\\s*pass\\b", clean, issues, "'except ...: pass' silently ignores errors. Handle or log the exception.");

        // ---- style and performance
        ifFound("\\brange\\s*\\(\\s*len\\s*\\(", clean, suggestions,
                "Instead of range(len(items)), loop directly (for item in items) or use enumerate(items) when you need the index.");
        ifFound("(?m)^([ \\t]*)for\\s[^\\n]*:\\s*\\n\\1[ \\t]+\\w+(?:\\.\\w+)*\\.append\\([^\\n]*\\n(?!\\1[ \\t])", clean, suggestions,
                "A loop that only appends can often be written as a list comprehension: result = [f(x) for x in items].");
        ifFound("\\blen\\s*\\([^)]*\\)\\s*==\\s*0", clean, suggestions,
                "Use 'if not items:' instead of 'if len(items) == 0:' - it is shorter and the Pythonic way.");
        ifFound("\\bfrom\\s+\\w+\\s+import\\s+\\*", clean, suggestions, "Avoid 'from x import *'. Import only the names you need.");
        ifFound("(?m)^\\s*global\\s+\\w+", clean, suggestions, "Avoid 'global' variables. Pass values in as parameters and return results.");

        // list membership tests inside conditions (O(n) each)
        Matcher lm = Pattern.compile("(?m)^\\s*(\\w+)\\s*=\\s*\\[").matcher(clean);
        while (lm.find()) {
            String v = Pattern.quote(lm.group(1));
            if (CodeUtils.find("\\b(?:if|elif|while|and|or|not)\\b[^\\n:]*\\bin\\s+" + v + "\\b", clean)
                    && CodeUtils.find("\\b(?:for|while)\\b", clean)) {
                suggestions.add("'" + lm.group(1) + "' is a list, and 'x in " + lm.group(1)
                        + "' scans it every time (O(n)). If you test membership often, use a set (O(1) average).");
                break;
            }
        }
        if (CodeUtils.find("\\b(\\w+)\\s*\\+=\\s*(?:str\\s*\\(|f?\")", clean) && CodeUtils.find("\\b(?:for|while)\\b", clean)) {
            suggestions.add("Building a string with += in a loop is slow for large data. Collect the parts in a list and use ''.join(parts).");
        }

        // functions
        long named = fns.stream().filter(f -> !f.name().equals("main")).count();
        if (named >= 2 && !raw.contains("\"\"\"") && !raw.contains("'''")) {
            suggestions.add("Add docstrings (\"\"\"...\"\"\") to your functions to explain what they do, their parameters and what they return.");
        }
        for (FunctionInfo f : fns) {
            if (f.name().matches(".*[A-Z].*") && !f.name().startsWith("__")) {
                suggestions.add("Function '" + f.name() + "' should use snake_case (for example '" + toSnake(f.name()) + "') as recommended by PEP 8.");
                break;
            }
        }
        if (!fns.isEmpty() && !CodeUtils.find("->|:\\s*(?:int|str|float|bool|list|dict|List|Dict)\\b", String.join("\n",
                fns.stream().map(FunctionInfo::params).toList())) && fns.stream().anyMatch(f -> !f.params().isBlank())
                && !raw.contains("->")) {
            suggestions.add("Consider adding type hints (def search(nums: list[int], target: int) -> int) - they make the code easier to read and check.");
        }
        if (!fns.isEmpty() && !raw.contains("__name__") && CodeUtils.find("(?m)^[A-Za-z_]\\w*\\s*\\(|(?m)^print\\s*\\(", clean)) {
            suggestions.add("Put the code that runs the program under: if __name__ == \"__main__\": so the functions can be imported without running it.");
        }
    }

    private String toSnake(String s) {
        return s.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
    }

    @Override
    protected String variableDeclarationRegex() {
        return "(?m)^\\s*([A-Za-z])\\s*=(?!=)";
    }

    @Override
    protected boolean takesDataParameter(FunctionInfo f) {
        String p = f.params().replaceAll("\\bself\\b|\\bcls\\b", "").replace(",", " ").trim();
        return !p.isEmpty();
    }

    @Override
    protected String validationRegex() {
        return "\\bif\\s+not\\s+\\w+|\\bis\\s+None\\b|\\blen\\s*\\([^)]*\\)\\s*(?:==|<)\\s*[01]\\b|\\braise\\b|\\bisinstance\\s*\\(|\\bassert\\b";
    }
}
