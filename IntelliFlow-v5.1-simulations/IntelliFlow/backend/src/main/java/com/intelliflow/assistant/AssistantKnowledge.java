package com.intelliflow.assistant;

import com.intelliflow.analyzer.ScoreCalculator;
import com.intelliflow.dto.AssistantContext;
import com.intelliflow.dto.LearningContent;
import com.intelliflow.learning.LearningEngine;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The assistant's built-in brain. It answers student doubts WITHOUT any AI service by combining:
 *   1. the student's own review result (when asked from the result page),
 *   2. the sixteen Learning Mode lessons (definition, steps, dry run, complexity ...),
 *   3. a small FAQ of common doubts (Big-O, recursion, Java / Python / C++ basics, how to use IntelliFlow).
 * Answers are deterministic and always labelled "Knowledge base" or "Your review".
 * The optional AI service (AssistantService) is only an extra layer on top of this.
 */
@Component
public class AssistantKnowledge {

    public static final String SRC_KB = "Knowledge base";
    public static final String SRC_REVIEW = "Your review";

    /** matched = false means "I had no specific answer" (the caller may then try the AI service). */
    public record Answer(String text, String source, String concept, List<String> followUps, boolean matched) {
    }

    private record Faq(String[] keys, String answer, String concept, String[] followUps) {
    }

    private final LearningEngine learning;
    private final Map<String, String[]> aliases = new LinkedHashMap<>();
    private final List<Faq> faqs = new ArrayList<>();

    public AssistantKnowledge(LearningEngine learning) {
        this.learning = learning;
        buildAliases();
        buildFaq();
    }

    // =====================================================================================
    //  Main entry point
    // =====================================================================================
    public Answer answer(String question, AssistantContext ctx) {
        String q = norm(question);
        Map<String, Integer> found = matchConcepts(q);
        List<String> ranked = rank(found);
        int bestConceptScore = ranked.isEmpty() ? 0 : found.get(ranked.get(0));

        // 1. "difference between X and Y"
        if (isComparison(q) && ranked.size() >= 2) {
            return compare(ranked.get(0), ranked.get(1));
        }
        // 2. questions about the student's own review
        if (ctx != null && "review".equals(ctx.type()) && ctx.timeComplexity() != null) {
            Answer a = reviewAnswer(q, ctx, bestConceptScore);
            if (a != null) return a;
        }
        // 3. FAQ or lesson, whichever matches better (lesson wins a tie)
        Faq faq = null;
        int faqScore = 0;
        for (Faq f : faqs) {
            int s = faqScore(q, f);
            if (s > faqScore) {
                faqScore = s;
                faq = f;
            }
        }
        if (bestConceptScore >= 2 && bestConceptScore >= faqScore) return conceptAnswer(ranked.get(0), q);
        if (faq != null) {
            List<String> f = faq.followUps() == null ? defaultFollowUps() : List.of(faq.followUps());
            return new Answer(faq.answer(), SRC_KB, faq.concept(), f, true);
        }
        // 4. short follow-up while a lesson is open ("explain this", "show an example")
        if (ctx != null && ctx.concept() != null && learning.find(ctx.concept()) != null && q.length() <= 90) {
            return conceptAnswer(learning.find(ctx.concept()).concept(), q);
        }
        return fallback();
    }

    // =====================================================================================
    //  Review-specific answers
    // =====================================================================================
    private Answer reviewAnswer(String q, AssistantContext c, int bestConceptScore) {
        boolean refers = containsAny(q, "my code", "my program", "my solution", "this code", "this program", "this result",
                "my result", "my review", "my score", "my complexity", "why is my", "why did", "why does my", "this review",
                "my answer", "my output", "my submission");
        boolean scoreQ = containsAny(q, "score", "marks", "rating", "grade", "points");
        boolean improveQ = containsAny(q, "improve", "better", "optimi", "fix", "issue", "problem", "wrong", "mistake",
                "error", "suggest", "clean", "refactor", "readab", "what should i do", "what can i do", "speed up",
                "make it faster", "make this faster", "reduce", "how to make");
        boolean patternQ = containsAny(q, "pattern", "which algorithm", "what algorithm", "technique", "approach", "detected", "dsa");
        boolean complexityQ = containsAny(q, "complexity", "big o", "o n", "o 1", "o log", "time", "space", "slow", "fast",
                "efficient", "runtime", "memory");
        if (!(refers || (bestConceptScore < 4 && (scoreQ || improveQ || patternQ || complexityQ)))) return null;

        String lang = label(c.language());
        String main = mainConcept(c.patterns());
        if (scoreQ) {
            String t = "**Your score: " + nz(c.score()) + " / 100**\n" + ScoreCalculator.EXPLANATION
                    + "\n\nTo raise the score: fix the issues first (each costs 12 points of Code Quality), then apply the suggestions, "
                    + "add short comments, use descriptive variable names and look for a faster algorithm if the complexity is high.";
            return new Answer(t, SRC_REVIEW, main, List.of("How can I improve this code?", "Why is my time complexity " + c.timeComplexity() + "?"), true);
        }
        if (improveQ) {
            StringBuilder sb = new StringBuilder("**How to improve your " + lang + " code**\n");
            List<String> issues = nn(c.issues());
            List<String> sugg = nn(c.suggestions());
            String tc = nz(c.timeComplexity());
            if (tc.contains("n²") || tc.contains("n³") || tc.contains("2ⁿ") || tc.contains("n^")) {
                sb.append("\nYour estimated time complexity is **").append(tc).append("**. The biggest speed-up usually comes from a better algorithm (for example a HashMap, sorting plus two pointers, or memoization), not from small tweaks.\n");
            }
            if (issues.isEmpty() && sugg.isEmpty()) {
                sb.append("IntelliFlow found no issues and no suggestions in this code. Nice work! You can still try to write it with clearer names or add a short comment that explains the idea.");
            } else {
                if (!issues.isEmpty()) {
                    sb.append("\n**Fix these first (definite problems):**\n");
                    issues.stream().limit(5).forEach(i -> sb.append("- ").append(i).append("\n"));
                }
                if (!sugg.isEmpty()) {
                    sb.append("\n**Then consider these improvements:**\n");
                    sugg.stream().limit(5).forEach(i -> sb.append("- ").append(i).append("\n"));
                }
            }
            return new Answer(sb.toString().trim(), SRC_REVIEW, main, List.of("Why is my time complexity " + c.timeComplexity() + "?", "What does my score mean?"), true);
        }
        if (patternQ) {
            List<String> pats = nn(c.patterns());
            StringBuilder sb = new StringBuilder();
            if (pats.isEmpty()) {
                sb.append("IntelliFlow did not recognise a specific DSA pattern in your code. That is fine for simple programs. Patterns it looks for: array traversal, linear search, binary search, two pointer, sliding window, hashing, sorting, stack, queue, recursion, linked list and tree traversal.");
            } else {
                sb.append("**Patterns detected in your code:**\n");
                pats.forEach(p -> sb.append("- ").append(p).append("\n"));
                sb.append("\nThese are rule-based *hints* found by reading your code, not proof. Open the lesson to see how the idea works and compare it with your code.");
            }
            return new Answer(sb.toString().trim(), SRC_REVIEW, main, main == null ? defaultFollowUps() : List.of("Explain " + main + " with an example", "When should I use " + main + "?"), true);
        }
        if (complexityQ) {
            StringBuilder sb = new StringBuilder();
            sb.append("**Time complexity: ").append(c.timeComplexity()).append("**\n").append(nz(c.timeReason()));
            sb.append("\n\n**Space complexity: ").append(c.spaceComplexity()).append("**\n").append(nz(c.spaceReason()));
            sb.append("\n\nRemember: this is an *estimate* made by reading the structure of your code. Calls between your own methods are not multiplied, and a graph search (BFS / DFS) with nested loops can look like O(n²) even when it is O(V + E).");
            return new Answer(sb.toString(), SRC_REVIEW, main, List.of("How can I improve this code?", "What is Big-O notation?"), true);
        }
        StringBuilder sb = new StringBuilder("**Summary of your " + lang + " review**\n");
        sb.append("- Score: ").append(nz(c.score())).append(" / 100\n- Time complexity: ").append(c.timeComplexity())
                .append("\n- Space complexity: ").append(c.spaceComplexity()).append("\n");
        sb.append("- Patterns: ").append(nn(c.patterns()).isEmpty() ? "none recognised" : String.join(", ", c.patterns())).append("\n");
        sb.append("- Issues: ").append(nn(c.issues()).size()).append(", suggestions: ").append(nn(c.suggestions()).size());
        sb.append("\n\nAsk me about any part: *why is my complexity this value*, *how can I improve this code* or *what does my score mean*.");
        return new Answer(sb.toString(), SRC_REVIEW, main, List.of("Why is my time complexity " + c.timeComplexity() + "?", "How can I improve this code?", "What does my score mean?"), true);
    }

    // =====================================================================================
    //  Lesson-based answers
    // =====================================================================================
    private Answer conceptAnswer(String concept, String q) {
        LearningContent c = learning.find(concept);
        if (c == null) return fallback();
        boolean dry = containsAny(q, "dry run", "example", "trace", "step by step", "walk through", "walkthrough", "show", "demo");
        boolean when = containsAny(q, "when", "use case", "used for", "where is", "application", "real life");
        boolean cx = containsAny(q, "complexity", "big o", "o n", "o log", "time", "space", "fast", "faster", "slow", "slower", "speed", "efficien", "runtime");
        boolean pro = containsAny(q, "advantage", "benefit", "pros", "cons", "disadvantage", "drawback", "limitation", "improve");

        StringBuilder sb = new StringBuilder("**" + c.concept() + "**\n" + c.whatItDoes() + "\n");
        List<String> follow = new ArrayList<>();
        if (dry) {
            sb.append("\n**Example**\n").append(c.example()).append("\n\n**Step-by-step dry run**\n");
            number(sb, c.dryRun());
        } else if (when) {
            sb.append("\n**When to use it**\n").append(c.whenToUse()).append("\n\n**Advantages**\n");
            bullets(sb, c.advantages());
        } else if (cx) {
            sb.append("\n**Time complexity:** ").append(c.timeComplexity()).append("\n**Space complexity:** ").append(c.spaceComplexity())
                    .append("\n\n").append(c.explanation());
        } else if (pro) {
            sb.append("\n**Advantages**\n");
            bullets(sb, c.advantages());
            sb.append("\n**Possible improvements**\n");
            bullets(sb, c.improvements());
        } else {
            sb.append("\n").append(c.explanation()).append("\n\n**How it works**\n");
            number(sb, c.howItWorks());
            sb.append("\n**Complexity:** time ").append(c.timeComplexity()).append(", space ").append(c.spaceComplexity());
        }
        sb.append("\n\nOpen **Learning Mode → ").append(c.concept()).append("** for the diagram, the visualiser and charts.");
        if (!dry) follow.add("Show me a dry run of " + c.concept());
        if (!when) follow.add("When should I use " + c.concept() + "?");
        if (!cx) follow.add("What is the time complexity of " + c.concept() + "?");
        return new Answer(sb.toString(), SRC_KB, c.concept(), follow, true);
    }

    private Answer compare(String a, String b) {
        LearningContent x = learning.find(a), y = learning.find(b);
        if (x == null || y == null) return fallback();
        StringBuilder sb = new StringBuilder("**" + x.concept() + " vs " + y.concept() + "**\n");
        for (LearningContent c : List.of(x, y)) {
            sb.append("\n**").append(c.concept()).append("**\n- What it is: ").append(c.whatItDoes())
                    .append("\n- Time: ").append(c.timeComplexity()).append(" · Space: ").append(c.spaceComplexity())
                    .append("\n- Use it for: ").append(c.whenToUse()).append("\n");
        }
        sb.append("\nA good way to choose: look at what the problem needs (ordering, fast lookup, sorted data, memory limits) and compare the complexities above. ")
                .append("The *Compare* tab in Learning Mode draws algorithm growth side by side.");
        return new Answer(sb.toString().trim(), SRC_KB, x.concept(), List.of("Show me a dry run of " + x.concept(), "Show me a dry run of " + y.concept()), true);
    }

    private Answer fallback() {
        String t = "I could not find a specific answer to that in my built-in knowledge.\n\n**I can help with:**\n"
                + "- DSA concepts from Learning Mode: " + String.join(", ", learning.conceptNames().stream().filter(n -> !n.equals(LearningEngine.GENERAL)).toList()) + "\n"
                + "- Big-O, time and space complexity doubts\n- Your review result (open a review, then ask about it)\n- How to use IntelliFlow\n\n"
                + "Try rephrasing, for example: *\"Explain binary search with an example\"* or *\"Difference between stack and queue\"*. "
                + "For open-ended programming questions, ask your teacher, or ask the administrator to turn on the AI mode.";
        return new Answer(t, SRC_KB, null, defaultFollowUps(), false);
    }

    private List<String> defaultFollowUps() {
        return List.of("What is Big-O notation?", "Explain binary search with an example", "Difference between stack and queue");
    }

    // =====================================================================================
    //  Matching helpers
    // =====================================================================================
    private Map<String, Integer> matchConcepts(String q) {
        Map<String, Integer> found = new LinkedHashMap<>();
        for (Map.Entry<String, String[]> e : aliases.entrySet()) {
            int best = 0;
            for (String a : e.getValue()) {
                if (has(q, norm(a))) best = Math.max(best, 2 * words(a));
            }
            if (has(q, norm(e.getKey()))) best = Math.max(best, 2 * words(e.getKey()) + 1);
            if (best > 0) found.put(e.getKey(), best);
        }
        // "bubble sort" should not also count as the generic "Sorting"
        for (String specific : List.of("Bubble Sort", "Merge Sort", "Quick Sort")) {
            if (found.containsKey(specific)) found.remove("Sorting");
        }
        return found;
    }

    private List<String> rank(Map<String, Integer> found) {
        List<String> keys = new ArrayList<>(found.keySet());
        keys.sort((m, n) -> found.get(n) - found.get(m));
        return keys;
    }

    private int faqScore(String q, Faq f) {
        int best = 0;
        for (String k : f.keys()) if (has(q, norm(k))) best = Math.max(best, 2 * words(k));
        return best;
    }

    private boolean isComparison(String q) {
        return containsAny(q, "vs", "versus", "difference between", "differences between", "compare", "comparison", "differ", "than", "instead of", "or", "which is better", "which one");
    }

    private String mainConcept(List<String> patterns) {
        if (patterns == null) return null;
        for (String p : patterns) {
            if (!p.equals("Array Traversal") && learning.find(p) != null) return learning.find(p).concept();
        }
        return patterns.contains("Array Traversal") ? "Array Traversal" : null;
    }

    static String norm(String s) {
        if (s == null) return "";
        String t = s.toLowerCase().replace("²", "2").replace("ⁿ", "n").replace("c++", "cpp");
        StringBuilder sb = new StringBuilder();
        for (char ch : t.toCharArray()) sb.append(Character.isLetterOrDigit(ch) ? ch : ' ');
        return sb.toString().trim().replaceAll("\\s+", " ");
    }

    private static boolean has(String normalizedQuestion, String normalizedPhrase) {
        if (normalizedPhrase.isEmpty()) return false;
        return (" " + normalizedQuestion + " ").contains(" " + normalizedPhrase + " ");
    }

    /** True if the question contains any of the phrases (phrase may be a word prefix such as "optimi"). */
    private static boolean containsAny(String q, String... phrases) {
        String padded = " " + q + " ";
        for (String p : phrases) {
            String n = norm(p);
            if (n.isEmpty()) continue;
            if (n.length() >= 5 && !n.contains(" ")) {
                if (padded.contains(" " + n)) return true;          // prefix match: "optimi" -> "optimise"
            } else if (padded.contains(" " + n + " ")) {
                return true;
            }
        }
        return false;
    }

    private static int words(String s) {
        return norm(s).split(" ").length;
    }

    private static void number(StringBuilder sb, List<String> items) {
        for (int i = 0; i < items.size(); i++) sb.append(i + 1).append(". ").append(items.get(i)).append("\n");
    }

    private static void bullets(StringBuilder sb, List<String> items) {
        for (String s : items) sb.append("- ").append(s).append("\n");
    }

    private static String label(String language) {
        if (language == null) return "";
        switch (language.toUpperCase()) {
            case "JAVA": return "Java";
            case "PYTHON": return "Python";
            case "CPP": return "C++";
            default: return language;
        }
    }

    private static <T> List<T> nn(List<T> l) {
        return l == null ? List.of() : l;
    }

    private static String nz(Object o) {
        return o == null ? "" : o.toString();
    }

    // =====================================================================================
    //  Knowledge data
    // =====================================================================================
    private void buildAliases() {
        aliases.put("Array Traversal", new String[]{"array traversal", "traverse an array", "iterate over array", "loop through array", "traversal"});
        aliases.put("Linear Search", new String[]{"linear search", "sequential search"});
        aliases.put("Binary Search", new String[]{"binary search", "binarysearch"});
        aliases.put("Two Pointer", new String[]{"two pointer", "two pointers", "2 pointer", "2 pointers", "left and right pointer"});
        aliases.put("Sliding Window", new String[]{"sliding window", "window technique"});
        aliases.put("Hashing", new String[]{"hashing", "hash map", "hashmap", "hash table", "hashset", "hash set", "dictionary", "dict", "unordered map", "two sum"});
        aliases.put("Sorting", new String[]{"sorting", "sort", "insertion sort", "selection sort", "heap sort"});
        aliases.put("Bubble Sort", new String[]{"bubble sort", "bubblesort"});
        aliases.put("Merge Sort", new String[]{"merge sort", "mergesort"});
        aliases.put("Quick Sort", new String[]{"quick sort", "quicksort", "pivot", "partition"});
        aliases.put("Stack", new String[]{"stack", "lifo", "push and pop"});
        aliases.put("Queue", new String[]{"queue", "fifo", "priority queue", "deque"});
        aliases.put("Recursion", new String[]{"recursion", "recursive", "base case"});
        aliases.put("Linked List", new String[]{"linked list", "linkedlist", "singly linked list"});
        aliases.put("Tree Traversal", new String[]{"tree traversal", "inorder", "preorder", "postorder", "level order", "binary tree", "bst", "binary search tree"});
    }

    private void faq(String[] keys, String answer, String concept, String... follow) {
        faqs.add(new Faq(keys, answer, concept, follow.length == 0 ? null : follow));
    }

    private void buildFaq() {
        // ---------------- complexity
        faq(new String[]{"big o", "o notation", "asymptotic", "asymptotic notation"},
                "**Big-O notation** describes how the work of an algorithm grows when the input size *n* grows. It ignores small details and keeps only the fastest-growing part.\n\n"
                        + "- O(1) – constant: the same work for any n (reading an array element)\n- O(log n) – the range is halved each step (binary search)\n- O(n) – one pass over the data (linear search)\n"
                        + "- O(n log n) – efficient sorting (merge sort)\n- O(n²) – nested loops (bubble sort)\n- O(2ⁿ) – work doubles with every extra element (naive Fibonacci)\n\nOpen **Learning Mode → Growth chart** to see these curves.",
                null, "What is time complexity?", "What is space complexity?", "Best case, worst case and average case");
        faq(new String[]{"time complexity"},
                "**Time complexity** tells how the number of steps of your program grows with the input size n. A quick way to estimate it: one loop over n items is O(n); two nested loops are O(n²); a loop that halves the range (like binary search) is O(log n); two recursive calls that shrink the problem only by one are O(2ⁿ). "
                        + "IntelliFlow estimates it from the structure of your code and shows the reason on the result page.",
                null, "What is space complexity?", "What is Big-O notation?");
        faq(new String[]{"space complexity", "auxiliary space"},
                "**Space complexity** is the *extra* memory an algorithm needs besides its input. Sorting in place needs O(1) extra space; creating a new array or HashMap that grows with the input needs O(n); recursion adds one stack frame per call, so a recursion that goes n levels deep uses O(n) space.",
                null, "What is time complexity?", "What is recursion?");
        faq(new String[]{"best case", "worst case", "average case"},
                "**Best, average and worst case** describe how an algorithm behaves for different inputs of the same size. Example – linear search: best case O(1) (the item is first), worst case O(n) (the item is last or missing), average O(n). Quick sort: average O(n log n) but worst case O(n²) when the pivot is always bad. When people say just \"Big-O\" they usually mean the worst case.",
                null);
        faq(new String[]{"o 1", "o n", "o log n", "o n log n", "o n 2", "o n squared", "constant time", "logarithmic", "quadratic", "linear time"},
                "**What the common complexities mean**\n- O(1): constant – e.g. reading arr[i] or a HashMap lookup (average)\n- O(log n): the problem is cut down by a constant factor each step – e.g. binary search\n- O(n): you touch every element once – e.g. a single loop\n"
                        + "- O(n log n): usually divide and conquer – e.g. merge sort\n- O(n²): two nested loops over the input – e.g. bubble sort\n- O(2ⁿ): exponential – only practical for very small n\n\nThe order, from fastest to slowest growth, is O(1) < O(log n) < O(n) < O(n log n) < O(n²) < O(2ⁿ).",
                null, "What is Big-O notation?");
        // ---------------- core concepts and common doubts
        faq(new String[]{"stack overflow", "stackoverflowerror", "recursionerror", "maximum recursion depth", "segmentation fault"},
                "A **stack overflow** (StackOverflowError in Java, RecursionError in Python, segmentation fault in C++) happens when a recursive function calls itself too deeply, because every call uses memory on the call stack. The usual causes are a **missing or unreachable base case**, an argument that does not move towards the base case, or an input that is simply too large. "
                        + "Fix it by writing the base case first, checking that each call makes the problem smaller, or by using a loop or memoization.",
                "Recursion", "What is recursion?", "What is memoization?");
        faq(new String[]{"hash collision", "collision"},
                "A **hash collision** happens when two different keys produce the same hash value (the same bucket). Hash tables handle it with chaining (a small list in each bucket) or open addressing (probing for another free slot). With many collisions the lookup can slow down to O(n) in the worst case, which is why good hash functions and a sensible table size matter.",
                "Hashing");
        faq(new String[]{"memoization", "memoisation", "dynamic programming", "memo", "caching results"},
                "**Memoization** means storing the result of a function call so that the same call is never calculated twice. For naive recursive Fibonacci (O(2ⁿ)) you keep an array or map of results: each fib(k) is computed once, and the time drops to O(n). **Dynamic programming** is the same idea applied systematically: break the problem into overlapping sub-problems and store their answers.",
                "Recursion", "What is recursion?", "What is time complexity?");
        faq(new String[]{"array and linked list", "array vs linked list", "linked list vs array", "arraylist vs linkedlist", "array or linked list"},
                "**Array vs linked list**\n- Array: elements are next to each other in memory, so reading arr[i] is O(1); inserting or deleting in the middle is O(n) because elements must be shifted; the size is fixed (or it must be resized).\n"
                        + "- Linked list: each node points to the next one, so inserting or deleting after a known node is O(1); reaching the i-th element needs a walk from the head, which is O(n); it grows without resizing.\nUse an array for fast access by index, and a linked list when you insert and delete often.",
                "Linked List", "Explain linked list with an example");
        faq(new String[]{"what is dsa", "data structures and algorithms", "why dsa", "why learn dsa", "why is dsa important"},
                "**DSA (Data Structures and Algorithms)** is the study of how to organise data (arrays, lists, stacks, queues, hash tables, trees) and the step-by-step methods (searching, sorting, recursion) that work on it. Good DSA knowledge lets you write programs that stay fast when the input becomes large, and it is also the core of most programming interviews.",
                null, "Explain binary search with an example", "What is Big-O notation?");
        faq(new String[]{"equals", "vs equals", "string comparison", "compare strings", "string equals", "double equals"},
                "In **Java**, `==` compares *references* (are these the same object?), while `.equals()` compares the *text*. Two Strings with the same letters can still be different objects, so `s1 == s2` may be false. Always write `s1.equals(s2)` (or `s1.equalsIgnoreCase(s2)`) to compare strings. In Python `==` already compares values, and `is` compares identity.",
                null);
        faq(new String[]{"mutable default", "default argument", "default arguments", "default parameter"},
                "In **Python**, a default value such as `def add(x, items=[])` is created *once*, when the function is defined, and then shared by every call. Items added in one call stay in the list for the next call. Use `None` and create the list inside the function:\n\n```python\ndef add(x, items=None):\n    if items is None:\n        items = []\n    items.append(x)\n    return items\n```",
                null);
        faq(new String[]{"pointer vs reference", "reference vs pointer", "what is a pointer", "pointers in cpp", "references in cpp", "nullptr"},
                "In **C++**, a *pointer* stores a memory address, can be reassigned and can be `nullptr`. A *reference* is another name for an existing variable, must be initialised and cannot be null or re-bound. Pass large objects (vector, string) by `const &` to avoid copying, and prefer `nullptr` to `NULL`.",
                null);
        faq(new String[]{"memory leak", "smart pointer", "smart pointers", "unique ptr", "shared ptr", "delete operator"},
                "A **memory leak** in C++ happens when memory allocated with `new` (or `malloc`) is never released with `delete` (or `free`). Prefer containers such as `std::vector` and smart pointers (`std::unique_ptr`, `std::make_unique`), which release memory automatically (RAII).",
                null);
        faq(new String[]{"null pointer", "nullpointerexception", "npe", "null pointer exception"},
                "A **NullPointerException** in Java happens when you use a variable that is `null` (for example `s.length()` when `s` is null). Check inputs before using them (`if (s == null) ...`), return empty collections instead of null, and read the stack trace – the first line of *your* code in it shows where the null was used.",
                null);
        faq(new String[]{"oop", "object oriented", "object oriented programming", "encapsulation", "inheritance", "polymorphism", "abstraction"},
                "The four pillars of **object-oriented programming**: *encapsulation* (keep data private and expose methods), *inheritance* (a class reuses another class), *polymorphism* (one interface, many behaviours – for example method overriding) and *abstraction* (show what an object does, hide how). IntelliFlow itself uses them: the `LanguageAnalyzer` interface has three interchangeable implementations.",
                null);
        faq(new String[]{"array and arraylist", "array vs arraylist", "arraylist vs array", "array or arraylist", "array and list"},
                "**Array vs ArrayList (Java)**\n- Array: fixed size, can hold primitives (`int[]`), uses `arr.length` and `arr[i]`.\n- ArrayList: grows and shrinks automatically, holds objects only (an `ArrayList<Integer>` boxes each int), uses `list.size()`, `list.get(i)`, `list.add(x)`, `list.remove(i)`.\nBoth give O(1) access by index; ArrayList adds O(1) amortised at the end but O(n) in the middle. Use an array when the size is known and fixed, and an ArrayList when it changes.",
                null, "Array vs linked list");
        faq(new String[]{"reverse a linked list", "reverse linked list", "reversing a linked list", "reverse the linked list"},
                "**Reversing a linked list** uses three references and one pass, O(n) time and O(1) space:\n1. `prev = null`, `curr = head`\n2. While `curr` is not null: save `nxt = curr.next`, point `curr.next = prev`, move `prev = curr`, then `curr = nxt`.\n3. At the end `prev` is the new head.\n\n```java\nNode prev = null, curr = head;\nwhile (curr != null) {\n    Node nxt = curr.next;\n    curr.next = prev;\n    prev = curr;\n    curr = nxt;\n}\nreturn prev;\n```\nDraw three nodes on paper and follow the four lines once; the idea becomes clear.",
                "Linked List", "Explain linked list with an example");
        faq(new String[]{"fibonacci", "fibonacci series", "fibonacci number"},
                "**Fibonacci** (0, 1, 1, 2, 3, 5, 8 ...) has three common solutions:\n- Plain recursion `fib(n) = fib(n-1) + fib(n-2)` – easy to write but **O(2ⁿ)** because it repeats the same calls.\n- Recursion with **memoization** (store each result) – O(n) time.\n- A **loop** that keeps the last two numbers – O(n) time and O(1) space:\n\n```java\nint a = 0, b = 1;\nfor (int i = 0; i < n; i++) {\n    int next = a + b;\n    a = b;\n    b = next;\n}\n// a is fib(n)\n```\nPaste your own version into Code Review and IntelliFlow will estimate its complexity.",
                "Recursion", "What is memoization?", "What is recursion?");
        faq(new String[]{"stable sort", "stable sorting", "what is a stable sort", "is bubble sort stable", "is merge sort stable", "is quick sort stable", "is insertion sort stable", "is selection sort stable", "is heap sort stable", "stability of sorting"},
                "A sorting algorithm is **stable** if equal elements keep their original order (sorting students by marks keeps students with equal marks in the order they came). **Stable:** bubble sort, insertion sort, merge sort. **Not stable (in the usual versions):** selection sort, quick sort, heap sort. Stability matters when you sort by one key after another.",
                "Sorting", "Compare bubble sort and merge sort");
        // ---------------- how to use IntelliFlow
        faq(new String[]{"how is the score", "score calculated", "how score", "score work", "how are marks"},
                "**The score** is a simple teaching score: 35% Code Quality, 25% Complexity, 20% Readability and 20% DSA Usage. Code Quality loses 12 points per issue and 2 per suggestion; Complexity rewards lower Big-O; Readability checks comments, names, long lines and long methods; DSA Usage rewards recognised patterns. It is *not* an industry-standard metric.",
                null, "How can I improve my score?");
        faq(new String[]{"does intelliflow run", "execute my code", "run my code", "compile my code", "is my code executed", "compiler"},
                "No. IntelliFlow **never runs or compiles your code**; it only reads it as text. That keeps the system safe, but it also means IntelliFlow cannot tell you whether your program gives the right output. Use your IDE or the compiler (javac, python, g++) to test correctness.",
                null);
        faq(new String[]{"accurate", "accuracy", "correct complexity", "why estimated", "wrong complexity", "is the complexity right"},
                "The complexity is an **estimate** from rules, not a mathematical proof. It reads loop nesting, halving loops, recursion shape, sort calls and the data structures you create. It can be wrong for unusual code, for helper methods that are called inside loops, and for graph searches whose nested loops are really O(V + E). Always check the *reason* shown under the estimate and verify by hand.",
                null);
        faq(new String[]{"history", "save my review", "login", "log in", "register", "sign up", "account"},
                "Anyone can analyse code, but only **logged-in students** get their reviews saved. Create a free account with *Sign up*, then every review appears in **My Reviews**, the **Dashboard** shows your statistics and you can earn badges.",
                null);
        faq(new String[]{"ai feedback", "api key", "ai mode", "anthropic"},
                "The **AI feedback** (and the AI mode of this assistant) is optional. It is switched on by the administrator by setting the `ANTHROPIC_API_KEY` environment variable before starting the back end. Without it, IntelliFlow still works completely: every review, lesson and chart is rule-based, and this assistant answers from its built-in knowledge.",
                null);
        faq(new String[]{"supported language", "which languages", "languages", "what languages"},
                "IntelliFlow reviews **Java, Python and C++** code. Choose the language on the Code Review page before pressing *Analyze Code*.",
                null);
        faq(new String[]{"badge", "badges", "achievement", "achievements"},
                "There are five **badges**: *First Review*, *Polyglot* (reviews in Java, Python and C++), *High Scorer* (a score of 90 or more), *Dedicated Learner* (10 reviews) and *Pattern Spotter* (5 different patterns found). They are awarded automatically for logged-in students.",
                null);
        faq(new String[]{"visualizer", "visualiser", "animation", "visualization", "visualisation"},
                "Open **Learning Mode → Visualizer**, pick Binary Search, Linear Search or Bubble Sort, type your own numbers and press *Start*. Use *Next* and *Previous* to move through the algorithm one step at a time, and try to predict the next step before you press Next.",
                null);
        faq(new String[]{"how to use", "getting started", "how do i use", "how to analyze", "how to analyse", "how to start"},
                "**How to use IntelliFlow:** 1) open *Code Review*, 2) choose Java, Python or C++, 3) paste your code (or load a sample), 4) press *Analyze Code*, 5) read the score, complexity, patterns, issues and suggestions, 6) press *Open Learning Mode* to learn the concept. Sign up to keep your history.",
                null);
        faq(new String[]{"who are you", "what can you do", "assistant", "help"},
                "I am the **IntelliFlow doubt assistant**. Ask me about DSA concepts (binary search, two pointers, hashing, recursion ...), Big-O and complexity, common Java / Python / C++ doubts, or – when you open a review – about your own result, for example *why is my time complexity O(n²)?*",
                null, "What is Big-O notation?", "Explain binary search with an example");
        faq(new String[]{"hi", "hello", "hey", "good morning", "good evening", "thanks", "thank you"},
                "Hello! 👋 I am the IntelliFlow assistant. Ask me any doubt about data structures, algorithms, complexity or your review result.",
                null, "What is Big-O notation?", "Explain binary search with an example");
    }
}
