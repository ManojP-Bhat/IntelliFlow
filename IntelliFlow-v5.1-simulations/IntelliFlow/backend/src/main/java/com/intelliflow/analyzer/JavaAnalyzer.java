package com.intelliflow.analyzer;

import com.intelliflow.complexity.ComplexityEstimator;
import com.intelliflow.dsa.DsaPatternDetector;
import com.intelliflow.dto.PatternInfo;
import com.intelliflow.learning.LearningEngine;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Java rules: syntax basics, OOP and Java best practices. */
@Component
public class JavaAnalyzer extends AbstractAnalyzer {

    private static final List<String> UTIL_TYPES = List.of("List", "ArrayList", "LinkedList", "Map", "HashMap",
            "TreeMap", "LinkedHashMap", "Set", "HashSet", "TreeSet", "Arrays", "Collections", "Scanner", "Stack",
            "Queue", "Deque", "ArrayDeque", "PriorityQueue", "Iterator", "Random", "Optional");

    public JavaAnalyzer(ComplexityEstimator e, DsaPatternDetector d, LearningEngine l, ScoreCalculator s) {
        super(Language.JAVA, e, d, l, s);
    }

    @Override
    protected void syntaxChecks(String raw, String clean, List<String> issues) {
        String brackets = CodeUtils.checkBrackets(clean);
        if (brackets != null) issues.add("Syntax: " + brackets);
        if (!CodeUtils.find("\\b(?:class|interface|enum|record)\\b", clean)) {
            issues.add("Java code must be written inside a class, for example: public class Main { ... }");
        }
        List<String> missing = new ArrayList<>();
        for (String t : UTIL_TYPES) {
            boolean used = CodeUtils.find("\\b" + t + "\\b", clean.replaceAll("(?m)^\\s*import\\s+[^;]*;", ""));
            boolean imported = CodeUtils.find("import\\s+java\\.util\\.(?:\\*|" + t + ")\\s*;", clean)
                    || CodeUtils.find("java\\.util\\." + t + "\\b", clean);
            boolean ownClass = CodeUtils.find("\\b(?:class|interface|enum)\\s+" + t + "\\b", clean);
            if (used && !imported && !ownClass) missing.add(t);
        }
        if (!missing.isEmpty()) {
            issues.add("Missing import for " + String.join(", ", missing) + ". Add: import java.util.*;");
        }
    }

    @Override
    protected void languageReview(String raw, String clean, List<FunctionInfo> fns, List<PatternInfo> patterns,
                                  List<String> issues, List<String> suggestions) {
        // ---- definite problems
        ifFound("(?:==|!=)\\s*\"|\"\\s*(?:==|!=)", clean, issues,
                "Strings are compared with == / !=. This compares references, not text. Use text.equals(other) instead.");
        ifFound("catch\\s*\\([^)]*\\)\\s*\\{\\s*\\}", clean, issues,
                "An empty catch block hides errors. At least log the exception or handle it.");
        Matcher cls = Pattern.compile("\\bclass\\s+([a-z]\\w*)").matcher(clean);
        if (cls.find()) {
            issues.add("Class name '" + cls.group(1) + "' should start with a capital letter (PascalCase), e.g. '"
                    + Character.toUpperCase(cls.group(1).charAt(0)) + cls.group(1).substring(1) + "'.");
        }

        // ---- OOP / best practices
        ifFound("(?m)^[ \\t]{0,8}public\\s+(?!static\\b|final\\b|class\\b|interface\\b|enum\\b|record\\b|abstract\\b)[\\w<>\\[\\], ]+\\s+\\w+\\s*(?:=[^;(]*)?;", clean, suggestions,
                "Make fields private and give access through getters / setters (encapsulation, an important OOP principle).");
        ifFound("catch\\s*\\(\\s*(?:Exception|Throwable)\\s+\\w+\\s*\\)", clean, suggestions,
                "Catch specific exceptions (for example NumberFormatException) instead of the general Exception.");
        ifFound("\\(\\s*\\w+\\s*\\+\\s*\\w+\\s*\\)\\s*(?:/|>>>?)\\s*[21]\\b", clean, suggestions,
                "Compute the middle with low + (high - low) / 2 instead of (low + high) / 2 to avoid integer overflow.");
        ifFound("\\b(?:ArrayList|HashMap|HashSet|LinkedList|List|Map|Set)\\s+\\w+\\s*=\\s*new\\s+\\w+\\s*\\(", clean, suggestions,
                "Use generics (for example List<Integer>) instead of raw types so the compiler can check element types.");
        ifFound("new\\s+(?:Vector|Hashtable|Stack)\\b", clean, suggestions,
                "Vector, Hashtable and Stack are legacy classes. Prefer ArrayList, HashMap and ArrayDeque.");
        ifFound("System\\.exit\\s*\\(", clean, suggestions,
                "Avoid System.exit() inside logic methods - return a value or throw an exception instead.");
        if (CodeUtils.find("new\\s+Scanner\\s*\\(\\s*System\\.in", clean) && !CodeUtils.find("\\.close\\s*\\(", clean)
                && !CodeUtils.find("try\\s*\\(", clean)) {
            suggestions.add("Close the Scanner (scanner.close() or try-with-resources) when you finish reading input.");
        }
        if (CodeUtils.find("for\\s*\\([^;]*;\\s*\\w+\\s*<\\s*(\\w+)\\.size\\(\\)", clean)
                && CodeUtils.find("\\w+\\.get\\(\\s*\\w+\\s*\\)", clean)) {
            suggestions.add("Looping with list.get(i) can be replaced by an enhanced for-loop (for (int x : list)). On a LinkedList, get(i) makes the loop O(n²).");
        }
        // String += inside loops
        Matcher sm = Pattern.compile("\\bString\\s+(\\w+)\\b").matcher(clean);
        while (sm.find()) {
            String v = Pattern.quote(sm.group(1));
            if (CodeUtils.find("\\b" + v + "\\s*\\+=", clean) && CodeUtils.find("\\b(?:for|while)\\b", clean)) {
                suggestions.add("Building a String with += in a loop creates many temporary objects. Use StringBuilder instead.");
                break;
            }
        }
        boolean printsInLogic = false;
        for (FunctionInfo f : fns) {
            if (!f.name().equals("main") && f.body().contains("System.out.print")) printsInLogic = true;
        }
        if (printsInLogic) {
            suggestions.add("Methods that print directly are hard to test. Return the result and let main() (or the caller) print it.");
        }
        for (FunctionInfo f : fns) {
            if (!f.name().equals("main") && Character.isUpperCase(f.name().charAt(0)) && !f.params().isEmpty()) {
                suggestions.add("Method '" + f.name() + "' should start with a lowercase letter (camelCase), e.g. '"
                        + Character.toLowerCase(f.name().charAt(0)) + f.name().substring(1) + "'.");
                break;
            }
        }
        if (!fns.isEmpty() && !raw.contains("/**") && fns.stream().filter(f -> !f.name().equals("main")).count() >= 2) {
            suggestions.add("Add Javadoc comments (/** ... */) to your public methods so others know what each method does.");
        }
        if (!CodeUtils.find("\\bmain\\s*\\(", clean)) {
            suggestions.add("There is no main() method. That is fine for a library class, but add one if you want to run the program directly.");
        }
    }

    @Override
    protected String variableDeclarationRegex() {
        return "\\b(?:int|long|short|double|float|char|boolean|byte|String|var)\\s+([A-Za-z])\\s*(?:=|;|,|\\)|:)";
    }

    @Override
    protected boolean takesDataParameter(FunctionInfo f) {
        return CodeUtils.find("\\[\\s*\\]|\\bString\\b|\\bList\\s*<|\\bMap\\s*<|\\bSet\\s*<|\\.\\.\\.", f.params());
    }

    @Override
    protected String validationRegex() {
        return "(?:==|!=)\\s*null|\\.length\\s*(?:==|<)\\s*[01]\\b|\\.isEmpty\\s*\\(|\\.size\\s*\\(\\s*\\)\\s*(?:==|<)\\s*[01]\\b|requireNonNull|IllegalArgumentException|\\.isBlank\\s*\\(";
    }
}
