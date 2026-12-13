package com.intelliflow.analyzer;

import com.intelliflow.exception.UnsupportedLanguageException;

/** Languages supported by IntelliFlow. */
public enum Language {
    JAVA("Java", ".java"),
    PYTHON("Python", ".py"),
    CPP("C++", ".cpp");

    private final String label;
    private final String extension;

    Language(String label, String extension) {
        this.label = label;
        this.extension = extension;
    }

    public String getLabel() { return label; }
    public String getExtension() { return extension; }

    /** Accepts JAVA, java, PYTHON, py, CPP, C++, cpp ... */
    public static Language from(String text) {
        if (text == null || text.isBlank()) {
            throw new UnsupportedLanguageException("Language is required. Supported: JAVA, PYTHON, CPP.");
        }
        String t = text.trim().toUpperCase().replace(" ", "");
        switch (t) {
            case "JAVA": return JAVA;
            case "PYTHON": case "PY": case "PYTHON3": return PYTHON;
            case "CPP": case "C++": case "CXX": case "CC": return CPP;
            default:
                throw new UnsupportedLanguageException(
                        "Unsupported language: " + text + ". Supported: JAVA, PYTHON, CPP.");
        }
    }
}
