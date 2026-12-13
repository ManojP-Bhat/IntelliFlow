package com.intelliflow.analyzer;

import com.intelliflow.complexity.ComplexityEstimator;
import com.intelliflow.dsa.DsaPatternDetector;
import com.intelliflow.dto.PatternInfo;
import com.intelliflow.learning.LearningEngine;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** C++ rules: syntax basics, STL usage, memory handling and performance habits. */
@Component
public class CppAnalyzer extends AbstractAnalyzer {

    /** regex that shows a header is needed  ->  the header name */
    private static final Map<String, String> HEADERS = new LinkedHashMap<>();
    static {
        HEADERS.put("\\b(?:cout|cin|cerr)\\b", "iostream");
        HEADERS.put("\\bvector\\s*<", "vector");
        HEADERS.put("\\b(?:std::)?map\\s*<", "map");
        HEADERS.put("\\bunordered_map\\s*<", "unordered_map");
        HEADERS.put("\\b(?:std::)?set\\s*<", "set");
        HEADERS.put("\\bunordered_set\\s*<", "unordered_set");
        HEADERS.put("\\bstack\\s*<", "stack");
        HEADERS.put("\\b(?:priority_)?queue\\s*<", "queue");
        HEADERS.put("\\bdeque\\s*<", "deque");
        HEADERS.put("(?<![.>\\w])(?:std::)?(?:sort|reverse|binary_search|lower_bound|upper_bound)\\s*\\(", "algorithm");
    }

    public CppAnalyzer(ComplexityEstimator e, DsaPatternDetector d, LearningEngine l, ScoreCalculator s) {
        super(Language.CPP, e, d, l, s);
    }

    @Override
    protected void syntaxChecks(String raw, String clean, List<String> issues) {
        String brackets = CodeUtils.checkBrackets(clean);
        if (brackets != null) issues.add("Syntax: " + brackets);

        boolean everything = CodeUtils.find("#\\s*include\\s*<\\s*bits/stdc\\+\\+\\.h\\s*>", clean);
        if (!everything) {
            List<String> missing = new ArrayList<>();
            for (Map.Entry<String, String> e : HEADERS.entrySet()) {
                boolean used = CodeUtils.find(e.getKey(), clean.replaceAll("(?m)^\\s*#.*$", ""));
                boolean included = CodeUtils.find("#\\s*include\\s*<\\s*" + e.getValue() + "\\s*>", clean);
                if (used && !included) missing.add("#include <" + e.getValue() + ">");
            }
            if (!missing.isEmpty()) issues.add("Missing header(s): " + String.join(", ", missing) + ".");
        }
        String body = clean.replaceAll("(?m)^\\s*#.*$", "");
        boolean usesStd = CodeUtils.find("using\\s+namespace\\s+std\\s*;|using\\s+std::", clean);
        if (!usesStd && CodeUtils.find("(?<!std::)(?<![\\w.>])(?:cout|cin|endl|vector|string|unordered_map|map|set|stack|queue)\\b(?!\\s*\\()", body)) {
            issues.add("Names like cout / vector / string are used without 'std::' and there is no 'using namespace std;'. Write std::cout or add using namespace std;");
        }
    }

    @Override
    protected void languageReview(String raw, String clean, List<FunctionInfo> fns, List<PatternInfo> patterns,
                                  List<String> issues, List<String> suggestions) {
        boolean smart = CodeUtils.find("\\b(?:unique_ptr|shared_ptr|make_unique|make_shared)\\b", clean);
        if (CodeUtils.find("\\bnew\\b", clean) && !CodeUtils.find("\\bdelete\\b", clean) && !smart) {
            issues.add("Memory is allocated with 'new' but never released with 'delete' (memory leak). Prefer std::vector, std::unique_ptr or std::make_unique.");
        }
        if (CodeUtils.find("\\bmalloc\\s*\\(|\\bcalloc\\s*\\(", clean) && !CodeUtils.find("\\bfree\\s*\\(", clean)) {
            issues.add("malloc / calloc is used without free(). Prefer std::vector so memory is released automatically.");
        }

        ifFound("#\\s*include\\s*<\\s*bits/stdc\\+\\+\\.h\\s*>", clean, suggestions,
                "<bits/stdc++.h> is not standard C++ and works only with GCC. Include the specific headers you need (<iostream>, <vector> ...).");
        ifFound("using\\s+namespace\\s+std\\s*;", clean, suggestions,
                "'using namespace std;' is fine for small programs, but in bigger projects (and header files) prefer std:: to avoid name clashes.");
        ifFound("\\bNULL\\b", clean, suggestions, "Use nullptr instead of NULL in modern C++ (C++11 and later).");
        ifFound("#\\s*define\\s+\\w+\\s+[\\d\"(]", clean, suggestions, "Prefer 'const' or 'constexpr' variables over #define for constants - they have types and scope.");
        ifFound("\\bendl\\b", clean, suggestions, "std::endl flushes the buffer every time. Use '\\n' for normal line breaks, especially inside loops.");
        ifFound("\\bgoto\\b", clean, suggestions, "Avoid 'goto'. Use loops, functions or break / continue to keep the flow readable.");
        ifFound("\\(\\s*\\w+\\s*\\+\\s*\\w+\\s*\\)\\s*(?:/|>>)\\s*[21]\\b", clean, suggestions,
                "Compute the middle with low + (high - low) / 2 instead of (low + high) / 2 to avoid integer overflow.");
        ifFound("\\b(?:int|long|double|float|char)\\s+\\w+\\s*\\[\\s*[A-Za-z_\\d]\\w*\\s*\\]\\s*(?:;|=)", clean, suggestions,
                "C-style arrays have no bounds checking. Prefer std::vector (dynamic size) or std::array (fixed size).");
        if (CodeUtils.find("for\\s*\\(\\s*int\\s+\\w+\\s*=\\s*0\\s*;\\s*\\w+\\s*<\\s*\\w+\\.size\\s*\\(\\)", clean)) {
            suggestions.add("Comparing an int with container.size() mixes signed and unsigned numbers. Use size_t, or a range-based loop: for (int x : v).");
        }
        // map where unordered_map is enough
        if (CodeUtils.find("(?<!unordered_)\\bmap\\s*<", clean)
                && !CodeUtils.find("\\b(?:lower_bound|upper_bound|rbegin|begin\\s*\\(\\s*\\))", clean)) {
            suggestions.add("std::map keeps keys sorted (O(log n) per operation). If you do not need sorted keys, std::unordered_map is O(1) on average.");
        }
        // big objects passed by value
        for (FunctionInfo f : fns) {
            Matcher m = Pattern.compile("\\b(?:std::)?(vector|string|map|set|unordered_map|unordered_set|deque|list)\\s*(?:<[^<>]*(?:<[^<>]*>[^<>]*)*>)?\\s*([&*]?)\\s*\\w+").matcher(f.params());
            while (m.find()) {
                if (m.group(2).isEmpty()) {
                    suggestions.add("Function '" + f.name() + "' takes a " + m.group(1)
                            + " by value, which copies it on every call. Pass by const reference: const " + m.group(1) + "<...>& name.");
                    break;
                }
            }
        }
        if (!CodeUtils.find("\\bmain\\s*\\(", clean)) {
            suggestions.add("There is no main() function. Add one if you want to run this file as a program.");
        }
    }

    @Override
    protected String variableDeclarationRegex() {
        return "\\b(?:int|long|short|double|float|char|bool|string|auto|size_t)\\s*[&*]?\\s+([A-Za-z])\\s*(?:=|;|,|\\)|\\[)";
    }

    @Override
    protected boolean takesDataParameter(FunctionInfo f) {
        return CodeUtils.find("\\bvector\\b|\\bstring\\b|\\bmap\\b|\\bset\\b|\\[\\s*\\]|\\*", f.params());
    }

    @Override
    protected String validationRegex() {
        return "\\.empty\\s*\\(|\\.size\\s*\\(\\s*\\)\\s*(?:==|<|<=)\\s*[01]\\b|nullptr|==\\s*NULL|\\bassert\\s*\\(|\\bthrow\\b|\\b[nN]\\s*(?:==|<=|<)\\s*[01]\\b";
    }
}
