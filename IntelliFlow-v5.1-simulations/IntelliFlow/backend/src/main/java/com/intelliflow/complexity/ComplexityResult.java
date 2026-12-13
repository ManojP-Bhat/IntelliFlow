package com.intelliflow.complexity;

/** Output of ComplexityEstimator: the estimates plus a plain-English reason for each. */
public record ComplexityResult(Complexity time, Complexity space, String timeReason, String spaceReason,
                               int maxLoopDepth) {
}
