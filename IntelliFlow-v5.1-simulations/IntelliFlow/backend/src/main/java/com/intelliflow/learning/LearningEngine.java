package com.intelliflow.learning;

import com.intelliflow.dto.LearningContent;
import com.intelliflow.dto.PatternInfo;
import com.intelliflow.dto.VisualStep;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The "Learning Mode" knowledge base.
 * Each concept has: what it does, how it works, complexity, advantages, improvements,
 * when to use it, an example, a step-by-step dry run and an Input -> Output diagram.
 * (Content is written by hand, so it is always correct and never depends on the AI service.)
 */
@Component
public class LearningEngine {

    public static final String GENERAL = "General Programming";

    /** If several patterns are found, the first one in this list becomes the main "concept". */
    private static final List<String> PRIORITY = List.of("Binary Search", "Merge Sort", "Quick Sort", "Bubble Sort",
            "Sliding Window", "Two Pointer", "Tree Traversal", "Linked List", "Stack", "Queue", "Hashing",
            "Linear Search", "Sorting", "Recursion", "Array Traversal");

    private final Map<String, LearningContent> concepts = new LinkedHashMap<>();

    public LearningEngine() {
        build();
    }

    // ------------------------------------------------------------------------------ public API
    public List<String> conceptNames() {
        return new ArrayList<>(concepts.keySet());
    }

    /** Returns null if the concept is unknown. */
    public LearningContent find(String name) {
        if (name == null) return null;
        String n = name.trim();
        if (n.equalsIgnoreCase("Insertion Sort") || n.equalsIgnoreCase("Selection Sort")) n = "Sorting";
        for (Map.Entry<String, LearningContent> e : concepts.entrySet()) {
            if (e.getKey().equalsIgnoreCase(n)) return e.getValue();
        }
        return null;
    }

    /** Picks the most important detected pattern and returns its learning content. */
    public LearningContent forPatterns(List<PatternInfo> patterns) {
        for (String p : PRIORITY) {
            for (PatternInfo info : patterns) {
                if (info.name().equals(p)) return concepts.get(p);
            }
        }
        return concepts.get(GENERAL);
    }

    // ------------------------------------------------------------------------------ helpers
    private static List<String> L(String... items) {
        return List.of(items);
    }

    private static List<VisualStep> V(String input, String processing, String steps, String output) {
        return List.of(new VisualStep("Input", input), new VisualStep("Processing", processing),
                new VisualStep("Intermediate steps", steps), new VisualStep("Output", output));
    }

    private void put(String concept, String what, String explanation, List<String> how, String time, String space,
                     List<String> adv, List<String> improve, String when, String example, List<String> dry,
                     List<VisualStep> viz) {
        concepts.put(concept, new LearningContent(concept, what, explanation, how, time, space, adv, improve,
                when, example, dry, viz, null));
    }

    // ------------------------------------------------------------------------------ content
    private void build() {
        put("Array Traversal",
                "Visits every element of an array or list one by one, usually with a loop.",
                "Traversal is the most basic DSA pattern. Searching, summing, counting and sorting all start with it. A loop variable (an index or the element itself) moves from the first element to the last.",
                L("Start at the first index (0).", "Process the current element (read it, add it, compare it).",
                        "Move to the next index.", "Stop after the last element."),
                "O(n)", "O(1)",
                L("Very simple and easy to read.", "Works for arrays, lists and strings.", "Predictable running time."),
                L("Use a for-each / range-based loop when you do not need the index.",
                        "Use break to stop early when the answer is already known.",
                        "Combine several passes into a single pass when possible."),
                "Whenever you must look at every element: sum, maximum / minimum, counting, printing, copying.",
                "arr = [4, 7, 1]; sum = 0; for each x in arr: sum = sum + x  -> sum = 12",
                L("arr = [4, 7, 1], sum = 0", "x = 4  -> sum = 4", "x = 7  -> sum = 11", "x = 1  -> sum = 12",
                        "End of array -> result is 12"),
                V("An array, e.g. [4, 7, 1]", "A loop visits each position from left to right",
                        "sum: 0 -> 4 -> 11 -> 12", "The final result (12)"));

        put("Linear Search",
                "Looks for a target value by checking the elements one after another.",
                "Linear search does not need sorted data. It compares every element with the target and stops as soon as it finds a match (or reaches the end).",
                L("Start at the first element.", "Compare it with the target.", "If equal, return its index.",
                        "Otherwise move to the next element.", "If the end is reached, report 'not found'."),
                "O(n)  (best case O(1))", "O(1)",
                L("Works on unsorted data.", "Very easy to write and to get right.", "No extra memory needed."),
                L("If you search many times, sort once and use binary search, or store the data in a HashMap / set.",
                        "Return early as soon as the element is found."),
                "Small collections, unsorted data, or when you only search once.",
                "arr = [8, 3, 5, 9], target = 5  -> index 2",
                L("arr = [8, 3, 5, 9], target = 5", "i = 0: 8 != 5", "i = 1: 3 != 5", "i = 2: 5 == 5  -> found",
                        "Return index 2"),
                V("An array and a target value", "Compare each element with the target",
                        "Checked 8, 3, then 5", "Index of the match (2) or -1"));

        put("Binary Search",
                "Finds a target in a SORTED array by repeatedly cutting the search range in half.",
                "Because the data is sorted, comparing the target with the middle element tells you which half cannot contain it. That half is thrown away, so the problem size halves every step.",
                L("Set low = 0 and high = n - 1.", "Compute mid = low + (high - low) / 2.",
                        "If arr[mid] equals the target, return mid.", "If arr[mid] is smaller, search the right half (low = mid + 1).",
                        "Otherwise search the left half (high = mid - 1).", "Repeat while low <= high; if the range is empty the target is missing."),
                "O(log n)", "O(1) iterative, O(log n) recursive",
                L("Extremely fast: 1,000,000 elements need only about 20 steps.", "Uses almost no extra memory."),
                L("Compute mid as low + (high - low) / 2 to avoid integer overflow.",
                        "Check for an empty array first.", "Make sure the data really is sorted.",
                        "Use the library version (Arrays.binarySearch / bisect / lower_bound) in real projects."),
                "Searching in sorted arrays, or finding the first position where a condition becomes true.",
                "arr = [2, 5, 8, 12, 16, 23, 38], target = 23  -> index 5",
                L("arr = [2,5,8,12,16,23,38], target = 23", "low = 0, high = 6, mid = 3 -> 12 < 23, so low = 4",
                        "low = 4, high = 6, mid = 5 -> 23 == 23  -> found", "Return index 5 (only 2 comparisons)"),
                V("A sorted array and a target", "Look at the middle element and discard half",
                        "Range: 7 -> 3 -> 1 element", "Index of the target, or -1"));

        put("Two Pointer",
                "Uses two indices that move through the data (often from both ends) to avoid a nested loop.",
                "Instead of checking every pair with two loops (O(n²)), two pointers move based on a simple rule, so each element is visited only once. It usually works on sorted data or on strings / arrays that need to be compared from both ends.",
                L("Place one pointer at the start and one at the end.", "Look at the two values the pointers point to.",
                        "Decide which pointer to move (for example, move left forward if the sum is too small).",
                        "Repeat until the pointers meet."),
                "O(n)", "O(1)",
                L("Turns many O(n²) problems into O(n).", "Needs no extra memory."),
                L("Sort the data first if the problem needs sorted order.", "Handle empty or one-element input.",
                        "Choose clear names such as left and right."),
                "Pair-sum in a sorted array, palindrome check, reversing, removing duplicates, merging sorted lists.",
                "sorted = [1, 2, 4, 7, 11], target sum = 9  -> pair (2, 7)",
                L("left = 0 (1), right = 4 (11): sum 12 > 9 -> right--", "left = 0 (1), right = 3 (7): sum 8 < 9 -> left++",
                        "left = 1 (2), right = 3 (7): sum 9 == 9 -> found"),
                V("A sorted array and a target sum", "Two pointers start at both ends and move inwards",
                        "(1,11) -> (1,7) -> (2,7)", "The pair that matches"));

        put("Sliding Window",
                "Keeps a 'window' of consecutive elements and slides it across the data, updating the result instead of recomputing it.",
                "When a problem asks about every sub-array / substring of a given size, recomputing each one from scratch is O(n·k). Sliding the window means you add the new element and remove the old one, which is O(1) per step.",
                L("Build the first window (the first k elements).", "Compute its value (e.g. the sum).",
                        "Slide by one: add the new right element, remove the old left element.",
                        "Update the best answer after every slide.", "Stop when the window reaches the end."),
                "O(n)", "O(1)  (O(k) if a set / map is kept)",
                L("One pass instead of nested loops.", "Easy to extend to variable-size windows."),
                L("Check that k is not larger than the array.", "For variable-size windows, move the left pointer only when the window becomes invalid."),
                "Maximum sum of k elements, longest substring without repeats, smallest sub-array with a given sum.",
                "arr = [2, 1, 5, 1, 3, 2], k = 3  -> max sum 9",
                L("Window [2,1,5] = 8", "Slide: remove 2, add 1 -> [1,5,1] = 7", "Slide: remove 1, add 3 -> [5,1,3] = 9",
                        "Slide: remove 5, add 2 -> [1,3,2] = 6", "Best = 9"),
                V("An array and window size k", "Slide the window one step at a time",
                        "Sums: 8, 7, 9, 6", "The best window value (9)"));

        put("Hashing",
                "Stores key -> value pairs in a hash table so lookups, inserts and deletes take O(1) on average.",
                "A hash function converts a key into an array position. That lets you jump straight to the data instead of searching. In interviews it is the usual way to replace an inner loop (turning O(n²) into O(n)) at the cost of extra memory.",
                L("Create an empty HashMap / dict / unordered_map.", "For each element, compute what you are looking for (for example target - x).",
                        "Check whether it is already in the map (O(1)).", "If not, store the current element in the map.",
                        "Continue until the answer is found."),
                "O(n) average for n operations (single operation O(1) average)", "O(n)",
                L("Fast lookups.", "Great for counting frequencies, finding duplicates and caching results."),
                L("Pre-size the map if you know n.", "Remember the worst case is O(n) if many keys collide.",
                        "In C++ use unordered_map when ordering is not needed (map is a sorted tree, O(log n))."),
                "Two Sum, counting characters, detecting duplicates, grouping anagrams, caching (memoization).",
                "nums = [2, 7, 11, 15], target = 9  -> indices (0, 1)",
                L("map = {}", "x = 2: need 7, not in map -> store 2 -> index 0", "x = 7: need 2, found in map -> answer (0, 1)"),
                V("An array and a target", "Look up the needed partner in a hash map",
                        "map: {} -> {2:0} -> found", "The two indices (0, 1)"));

        put("Sorting",
                "Arranges elements in a defined order (usually ascending).",
                "Sorting makes many later steps easy (binary search, duplicates, merging). Simple sorts (bubble, selection, insertion) take O(n²). Efficient sorts (merge, quick, heap, and the library sort) take O(n log n).",
                L("Choose a comparison rule (ascending / descending).", "Rearrange elements by comparing and swapping / merging.",
                        "Repeat until no element is out of order."),
                "O(n²) simple sorts, O(n log n) efficient sorts", "O(1) to O(n) depending on the algorithm",
                L("Sorted data can be searched much faster.", "Library sorts are already well optimised and tested."),
                L("Prefer the built-in sort in real projects.", "Use a stable sort when equal elements must keep their order.",
                        "Do not sort inside a loop - sort once outside."),
                "Before binary search, when order matters, or when grouping equal values.",
                "[5, 2, 4] -> insertion sort -> [2, 4, 5]",
                L("[5, 2, 4]: key = 2 -> shift 5 -> [2, 5, 4]", "key = 4 -> shift 5 -> [2, 4, 5]", "Sorted: [2, 4, 5]"),
                V("An unsorted array", "Compare and move elements", "[5,2,4] -> [2,5,4] -> [2,4,5]", "A sorted array"));

        put("Bubble Sort",
                "Repeatedly swaps neighbouring elements that are in the wrong order, so large values 'bubble' to the end.",
                "After pass 1 the largest element is at the end, after pass 2 the second largest is in place, and so on. It is easy to understand but slow for big inputs, so it is mainly used for teaching.",
                L("Compare arr[j] and arr[j + 1].", "Swap them if arr[j] > arr[j + 1].", "Continue to the end of the array (one pass).",
                        "Repeat passes, each one one element shorter.", "Stop when a pass makes no swap."),
                "O(n²)  (best case O(n) with an early-exit flag)", "O(1)",
                L("Very simple.", "Sorts in place.", "Stable."),
                L("Add a 'swapped' flag and stop early when no swap happened.", "Use Merge Sort / the library sort for real data."),
                "Teaching, tiny arrays, or nearly sorted data with the early-exit flag.",
                "[5, 1, 4, 2] -> [1, 2, 4, 5]",
                L("Pass 1: [5,1,4,2] -> [1,5,4,2] -> [1,4,5,2] -> [1,4,2,5]", "Pass 2: [1,4,2,5] -> [1,2,4,5]", "Pass 3: no swaps -> done"),
                V("An unsorted array", "Compare neighbours and swap", "Largest value moves to the end each pass", "Sorted array"));

        put("Merge Sort",
                "A divide-and-conquer sort: split the array in half, sort each half, then merge the two sorted halves.",
                "Merging two sorted lists takes linear time, and the array can be halved only log n times, so the total is O(n log n) in every case.",
                L("If the array has 0 or 1 element, it is already sorted.", "Find the middle and split into left and right halves.",
                        "Recursively sort both halves.", "Merge the halves by repeatedly taking the smaller front element."),
                "O(n log n)", "O(n)",
                L("Guaranteed O(n log n).", "Stable.", "Good for linked lists and huge data."),
                L("Use one temporary array instead of creating many.", "Switch to insertion sort for very small parts."),
                "When you need guaranteed speed and stability.",
                "[6, 3, 8, 2] -> [2, 3, 6, 8]",
                L("Split: [6,3] and [8,2]", "Split again: [6] [3] [8] [2]", "Merge: [3,6] and [2,8]", "Merge: [2,3,6,8]"),
                V("An unsorted array", "Divide, sort halves, merge", "[6,3,8,2] -> [3,6] [2,8] -> [2,3,6,8]", "A sorted array"));

        put("Quick Sort",
                "Picks a pivot, moves smaller elements to its left and larger to its right, then sorts both sides recursively.",
                "Each partition places the pivot in its final position. With good pivots the array is split roughly in half each time (O(n log n)); with bad pivots (for example always the smallest element) it degrades to O(n²).",
                L("Choose a pivot.", "Partition: smaller elements go left, larger go right.", "The pivot is now in its final place.",
                        "Recursively sort the left part and the right part."),
                "O(n log n) average, O(n²) worst case", "O(log n) recursion stack",
                L("Very fast in practice.", "Sorts in place."),
                L("Choose a random pivot or median-of-three.", "Switch to insertion sort for small parts."),
                "General purpose in-memory sorting when worst-case guarantees are not critical.",
                "[7, 2, 9, 4, 5], pivot 5 -> [2, 4, 5, 7, 9]",
                L("pivot = 5", "Left (< 5): [2, 4]   Right (> 5): [7, 9]", "Sort both sides -> [2,4] and [7,9]", "Join: [2,4,5,7,9]"),
                V("An unsorted array", "Partition around a pivot", "[7,2,9,4,5] -> [2,4] 5 [7,9]", "A sorted array"));

        put("Stack",
                "A Last-In-First-Out (LIFO) structure: the last item added is the first one removed.",
                "Think of a pile of plates. You can only add (push) or remove (pop) at the top. Stacks are used to undo actions, match brackets and evaluate expressions.",
                L("push(x): place x on the top.", "pop(): remove and return the top item.", "peek() / top(): look at the top without removing.",
                        "isEmpty(): check before popping."),
                "O(1) per push / pop", "O(n)",
                L("Very fast operations.", "Natural fit for nested or reversed problems."),
                L("Always check isEmpty() before pop().", "Use ArrayDeque in Java instead of the old Stack class."),
                "Balanced parentheses, undo / redo, DFS, expression evaluation, 'next greater element'.",
                "\"({})\" -> balanced",
                L("'(' -> push", "'{' -> push", "'}' -> pop '{' (matches)", "')' -> pop '(' (matches)", "Stack empty -> balanced"),
                V("A sequence of items", "Push and pop from the top only", "( -> ({ -> ( -> empty", "Result (e.g. balanced = true)"));

        put("Queue",
                "A First-In-First-Out (FIFO) structure: items leave in the order they arrived.",
                "Like a line at a ticket counter - the first person to join is served first. Queues are used in scheduling and in Breadth-First Search (BFS). A priority queue always serves the most important item first.",
                L("enqueue / offer(x): add at the back.", "dequeue / poll(): remove from the front.", "peek(): look at the front.", "isEmpty(): check before removing."),
                "O(1) per operation (priority queue: O(log n))", "O(n)",
                L("Fair ordering.", "Perfect for level-by-level exploration."),
                L("Use ArrayDeque / deque instead of a plain list (removing from the front of a list is O(n)).", "Mark visited nodes to avoid repeats in BFS."),
                "BFS on graphs / trees, task scheduling, buffering, shortest path in unweighted graphs.",
                "enqueue A, B, C; dequeue -> A",
                L("Queue: [A]", "Queue: [A, B]", "Queue: [A, B, C]", "dequeue -> A, queue: [B, C]"),
                V("Items arriving in order", "Add at back, remove from front", "[A] -> [A,B] -> [A,B,C] -> [B,C]", "Items processed in arrival order"));

        put("Recursion",
                "A function that solves a problem by calling itself on a smaller version of the same problem.",
                "Every recursive function needs (1) a base case that stops the calls and (2) a recursive case that moves towards the base case. Each call is stored on the call stack, so very deep recursion can cause a StackOverflowError.",
                L("Write the base case (the smallest problem you can answer directly).", "Break the problem into a smaller one.",
                        "Call the same function on the smaller problem.", "Combine the result and return it."),
                "Depends: O(n) for factorial, O(log n) for binary search, O(2ⁿ) for naive Fibonacci", "O(depth of recursion)",
                L("Short, elegant code for trees, divide-and-conquer and backtracking."),
                L("Add memoization when the same sub-problem repeats (Fibonacci).", "Convert to a loop if the depth could be very large.", "Test the base case first."),
                "Tree problems, divide and conquer, backtracking, any problem defined in terms of itself.",
                "factorial(3) = 3 * factorial(2) = 3 * 2 * factorial(1) = 6",
                L("fact(3) = 3 * fact(2)", "fact(2) = 2 * fact(1)", "fact(1) = 1  (base case)", "Return: fact(2) = 2, fact(3) = 6"),
                V("A problem of size n", "Call the function on size n - 1", "fact(3) -> fact(2) -> fact(1) -> back up", "The combined answer (6)"));

        put("Linked List",
                "A chain of nodes where every node stores a value and a reference ('next') to the following node.",
                "Unlike arrays, nodes can be anywhere in memory, so inserting or deleting at a known node is O(1) - but reaching the i-th node needs a walk from the head, which is O(n).",
                L("Keep a reference to the head node.", "Move with current = current.next.", "Stop when current is null.",
                        "To insert or delete, re-point the 'next' references."),
                "O(n) to search / traverse, O(1) to insert after a known node", "O(1) extra for traversal",
                L("Easy insertion and deletion.", "Grows without resizing."),
                L("Use a dummy head node to simplify edge cases.", "Check for null before using .next.", "Use slow / fast pointers for the middle and cycle detection."),
                "Frequent inserts / deletes, implementing stacks and queues, LRU caches.",
                "head -> 3 -> 5 -> 9 -> null",
                L("current = 3", "current = 5", "current = 9", "current = null -> stop"),
                V("The head of a list", "Follow the next references", "3 -> 5 -> 9 -> null", "A processed or modified list"));

        put("Tree Traversal",
                "Visits every node of a tree in a defined order.",
                "Depth-first orders are inorder (left, node, right), preorder (node, left, right) and postorder (left, right, node). Breadth-first (level order) uses a queue. For a binary search tree, inorder gives sorted values.",
                L("Start at the root.", "Inorder: traverse left subtree, visit node, traverse right subtree.", "Preorder: visit node first.",
                        "Postorder: visit node last.", "Level order: use a queue and visit level by level."),
                "O(n)", "O(h) where h is the tree height",
                L("Visits each node exactly once.", "Recursive versions are very short."),
                L("Handle a null root.", "Use an explicit stack for very deep trees.", "Choose the order that fits the task."),
                "Searching, printing sorted values from a BST, copying trees, computing height or sum.",
                "Tree: 4 (left 2, right 6)  -> inorder 2, 4, 6",
                L("At 4: go left to 2", "2 has no children -> visit 2", "Back at 4 -> visit 4", "Go right to 6 -> visit 6", "Output: 2, 4, 6"),
                V("The root of a tree", "Recursively visit left and right children", "left(2) -> root(4) -> right(6)", "Nodes in traversal order"));

        put(GENERAL,
                "No specific DSA pattern was recognised, so this is a general programming review.",
                "IntelliFlow looks for common patterns such as searching, sorting, hashing, stacks, queues, recursion, linked lists and trees. Straight-line code, simple calculations or object-oriented code often contains none of them, which is perfectly fine.",
                L("Read the code and describe in one sentence what it should do.", "Check inputs, outputs and edge cases (empty, null, one element, very large).",
                        "Look for repeated work that a loop, a function or a data structure could remove.", "Test with small examples and write the expected output first."),
                "Depends on the code", "Depends on the code",
                L("Simple code is easy to test and maintain."),
                L("Give variables and methods meaningful names.", "Split long methods into smaller ones.", "Add short comments for the 'why', not the 'what'."),
                "Always - good structure, naming and testing apply to every program.",
                "Example: a method that returns the larger of two numbers",
                L("a = 4, b = 9", "Compare 4 > 9? no", "Return 9"),
                V("Input values", "Run the statements in order", "Variables change step by step", "The returned value or printed output"));
    }

    /** Used for the "problem" column of Review History when the student did not type a title. */
    public static String titleFor(List<PatternInfo> patterns, List<String> functionNames, String languageLabel) {
        for (String p : PRIORITY) {
            for (PatternInfo info : patterns) if (info.name().equals(p)) return p;
        }
        if (!functionNames.isEmpty()) {
            String f = functionNames.get(0);
            return f.substring(0, 1).toUpperCase(Locale.ROOT) + f.substring(1);
        }
        return languageLabel + " program";
    }
}
