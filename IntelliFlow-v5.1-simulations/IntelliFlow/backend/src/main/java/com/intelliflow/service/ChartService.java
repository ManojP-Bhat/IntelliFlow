package com.intelliflow.service;

import com.intelliflow.exception.InvalidRequestException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data for the learning charts. Every number is a FORMULA value (for example n * log2(n)),
 * not a measured running time - the frontend labels it as "illustrative".
 */
@Service
public class ChartService {

    public record AlgorithmInfo(String name, String category, String growth, String best, String average,
                                String worst, String space) {
    }

    private static final double CAP = 1e15;
    private final Map<String, AlgorithmInfo> catalog = new LinkedHashMap<>();

    public ChartService() {
        add("Linear Search", "Searching", "linear", "O(1)", "O(n)", "O(n)", "O(1)");
        add("Binary Search", "Searching", "log", "O(1)", "O(log n)", "O(log n)", "O(1)");
        add("Hash Table Lookup", "Searching", "constant", "O(1)", "O(1)", "O(n)", "O(n)");
        add("Bubble Sort", "Sorting", "quadratic", "O(n)", "O(n²)", "O(n²)", "O(1)");
        add("Selection Sort", "Sorting", "quadratic", "O(n²)", "O(n²)", "O(n²)", "O(1)");
        add("Insertion Sort", "Sorting", "quadratic", "O(n)", "O(n²)", "O(n²)", "O(1)");
        add("Merge Sort", "Sorting", "nlogn", "O(n log n)", "O(n log n)", "O(n log n)", "O(n)");
        add("Quick Sort", "Sorting", "nlogn", "O(n log n)", "O(n log n)", "O(n²)", "O(log n)");
        add("Heap Sort", "Sorting", "nlogn", "O(n log n)", "O(n log n)", "O(n log n)", "O(1)");
        add("Naive Fibonacci", "Recursion", "exponential", "O(2ⁿ)", "O(2ⁿ)", "O(2ⁿ)", "O(n)");
    }

    private void add(String name, String cat, String growth, String best, String avg, String worst, String space) {
        catalog.put(name, new AlgorithmInfo(name, cat, growth, best, avg, worst, space));
    }

    /** Number of "basic steps" for a growth class at input size n. Returns null when it is astronomically large. */
    public static Double ops(String growth, double n) {
        double log = Math.max(1, Math.log(n) / Math.log(2));
        double v;
        switch (growth) {
            case "constant": v = 1; break;
            case "log": v = log; break;
            case "linear": v = n; break;
            case "nlogn": v = Math.max(1, n * Math.log(n) / Math.log(2)); break;
            case "quadratic": v = n * n; break;
            case "exponential": v = Math.pow(2, n); break;
            default: v = n;
        }
        return (Double.isInfinite(v) || Double.isNaN(v) || v > CAP) ? null : Math.round(v * 100.0) / 100.0;
    }

    /** Growth of the common Big-O classes, for sizes 1 .. 1024. */
    public Map<String, Object> growth() {
        String[][] curves = {{"constant", "O(1)"}, {"log", "O(log n)"}, {"linear", "O(n)"},
                {"nlogn", "O(n log n)"}, {"quadratic", "O(n²)"}, {"exponential", "O(2ⁿ)"}};
        int[] sizes = {1, 2, 4, 8, 16, 32, 64, 128, 256, 512, 1024};
        List<Map<String, Object>> points = new ArrayList<>();
        for (int n : sizes) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("n", n);
            for (String[] c : curves) row.put(c[0], ops(c[0], n));
            points.add(row);
        }
        List<Map<String, String>> curveList = new ArrayList<>();
        for (String[] c : curves) curveList.add(Map.of("key", c[0], "label", c[1]));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("title", "How the number of steps grows with input size (n)");
        out.put("curves", curveList);
        out.put("points", points);
        out.put("note", "Illustrative values calculated from formulas (for example n × log₂ n). They are not measured running times. "
                + "O(2ⁿ) is hidden once it passes 10¹⁵ steps.");
        return out;
    }

    /** The algorithm catalogue (complexity table) plus the step count for a chosen n. */
    public Map<String, Object> algorithms(int n) {
        int size = Math.max(1, Math.min(n, 1_000_000));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (AlgorithmInfo a : catalog.values()) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("name", a.name());
            r.put("category", a.category());
            r.put("best", a.best());
            r.put("average", a.average());
            r.put("worst", a.worst());
            r.put("space", a.space());
            r.put("steps", ops(a.growth(), size));
            rows.add(r);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("n", size);
        out.put("algorithms", rows);
        out.put("note", "'steps' uses the average-case formula at n = " + size + ". Illustrative only - real running time also depends on the computer and the data.");
        return out;
    }

    /** Side-by-side comparison of chosen algorithms for several input sizes. */
    public Map<String, Object> compare(List<String> names) {
        if (names == null || names.isEmpty()) names = List.of("Bubble Sort", "Merge Sort", "Quick Sort");
        if (names.size() > 6) throw new InvalidRequestException("Please compare at most 6 algorithms at a time.");
        List<AlgorithmInfo> chosen = new ArrayList<>();
        for (String raw : names) {
            String n = raw.trim();
            AlgorithmInfo found = null;
            for (AlgorithmInfo a : catalog.values()) if (a.name().equalsIgnoreCase(n)) found = a;
            if (found == null) throw new InvalidRequestException("Unknown algorithm: " + n);
            chosen.add(found);
        }
        int[] sizes = {10, 50, 100, 500, 1000, 5000, 10000};
        List<Map<String, Object>> points = new ArrayList<>();
        for (int n : sizes) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("n", n);
            for (AlgorithmInfo a : chosen) row.put(a.name(), ops(a.growth(), n));
            points.add(row);
        }
        List<String> keys = new ArrayList<>();
        for (AlgorithmInfo a : chosen) keys.add(a.name());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("algorithms", keys);
        out.put("points", points);
        out.put("details", chosen);
        out.put("note", "Illustrative average-case step counts from formulas, not measured running times.");
        return out;
    }

    public List<String> algorithmNames() {
        return new ArrayList<>(catalog.keySet());
    }
}
