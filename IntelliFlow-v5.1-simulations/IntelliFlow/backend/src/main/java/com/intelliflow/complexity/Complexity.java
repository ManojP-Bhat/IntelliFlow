package com.intelliflow.complexity;

/**
 * A tiny model of Big-O classes: n^nPower * (log n)^logPower, or 2^n (exponential).
 * Example: new Complexity(1, 1) means O(n log n).
 */
public final class Complexity {

    public static final Complexity CONSTANT = new Complexity(0, 0, false, null);
    public static final Complexity LOG = new Complexity(0, 1, false, null);
    public static final Complexity LINEAR = new Complexity(1, 0, false, null);
    public static final Complexity N_LOG_N = new Complexity(1, 1, false, null);
    public static final Complexity QUADRATIC = new Complexity(2, 0, false, null);
    public static final Complexity EXPONENTIAL = new Complexity(0, 0, true, null);

    private final int nPower;
    private final int logPower;
    private final boolean exponential;
    private final String customLabel;

    private Complexity(int nPower, int logPower, boolean exponential, String customLabel) {
        this.nPower = nPower;
        this.logPower = logPower;
        this.exponential = exponential;
        this.customLabel = customLabel;
    }

    public static Complexity of(int nPower, int logPower) {
        if (nPower == 0 && logPower == 0) return CONSTANT;
        return new Complexity(nPower, logPower, false, null);
    }

    /** Same ranking as "base", but with a different text (e.g. "O(n log n) average, O(n²) worst case"). */
    public static Complexity withLabel(Complexity base, String label) {
        return new Complexity(base.nPower, base.logPower, base.exponential, label);
    }

    public int getNPower() { return nPower; }
    public int getLogPower() { return logPower; }
    public boolean isExponential() { return exponential; }

    /** Bigger number = slower growth. Used to pick the "worst" of several estimates. */
    public int rank() {
        return exponential ? 1000 : nPower * 10 + logPower;
    }

    public static Complexity max(Complexity a, Complexity b) {
        return a.rank() >= b.rank() ? a : b;
    }

    public String label() {
        if (customLabel != null) return customLabel;
        if (exponential) return "O(2ⁿ)";
        if (nPower == 0 && logPower == 0) return "O(1)";
        StringBuilder sb = new StringBuilder("O(");
        if (nPower > 0) sb.append(nPower == 1 ? "n" : "n" + power(nPower));
        if (nPower > 0 && logPower > 0) sb.append(" ");
        if (logPower > 0) sb.append(logPower == 1 ? "log n" : "log" + power(logPower) + " n");
        return sb.append(")").toString();
    }

    private static String power(int p) {
        switch (p) {
            case 2: return "²";
            case 3: return "³";
            default: return "^" + p;
        }
    }

    @Override
    public String toString() {
        return label();
    }
}
