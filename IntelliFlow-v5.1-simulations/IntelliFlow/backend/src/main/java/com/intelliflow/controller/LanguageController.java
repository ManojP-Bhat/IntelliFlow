package com.intelliflow.controller;

import com.intelliflow.analyzer.Language;
import com.intelliflow.dto.LanguageInfo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class LanguageController {

    /** GET /api/languages  ->  [{code:"JAVA", label:"Java", fileExtension:".java"}, ...] */
    @GetMapping("/languages")
    public List<LanguageInfo> languages() {
        List<LanguageInfo> list = new ArrayList<>();
        for (Language l : Language.values()) list.add(new LanguageInfo(l.name(), l.getLabel(), l.getExtension()));
        return list;
    }

    /** GET /api/health  ->  quick check that the backend is running */
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "app", "IntelliFlow");
    }
}
