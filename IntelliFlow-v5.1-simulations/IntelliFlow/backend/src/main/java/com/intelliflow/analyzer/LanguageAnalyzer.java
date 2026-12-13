package com.intelliflow.analyzer;

import com.intelliflow.dto.ReviewResult;

/**
 * The common contract that JavaAnalyzer, PythonAnalyzer and CppAnalyzer all follow.
 * To add a new language later: create a new class that implements this interface.
 */
public interface LanguageAnalyzer {

    /** Which language this analyzer handles. */
    Language getLanguage();

    /** Reviews the given source code and returns a structured result. */
    ReviewResult analyze(String code);
}
