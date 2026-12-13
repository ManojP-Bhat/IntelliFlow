package com.intelliflow.analyzer;

/** A function / method found in the source code (rule-based, not a real parser). */
public record FunctionInfo(String name, String params, String body, int startLine, int lineCount, int selfCalls) {

    public boolean isRecursive() {
        return selfCalls > 0;
    }
}
