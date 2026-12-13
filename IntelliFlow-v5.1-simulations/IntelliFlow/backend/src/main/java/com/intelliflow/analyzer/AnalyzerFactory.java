package com.intelliflow.analyzer;

import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Routes a language to its analyzer:  JAVA -> JavaAnalyzer, PYTHON -> PythonAnalyzer, CPP -> CppAnalyzer.
 * Spring injects every class that implements LanguageAnalyzer, so a new language needs no change here.
 */
@Component
public class AnalyzerFactory {

    private final Map<Language, LanguageAnalyzer> analyzers = new EnumMap<>(Language.class);

    public AnalyzerFactory(List<LanguageAnalyzer> all) {
        for (LanguageAnalyzer a : all) analyzers.put(a.getLanguage(), a);
    }

    public LanguageAnalyzer get(Language language) {
        LanguageAnalyzer a = analyzers.get(language);
        if (a == null) throw new com.intelliflow.exception.UnsupportedLanguageException("No analyzer is available for " + language);
        return a;
    }
}
