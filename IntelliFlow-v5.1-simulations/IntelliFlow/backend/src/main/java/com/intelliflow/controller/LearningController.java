package com.intelliflow.controller;

import com.intelliflow.dto.LearningContent;
import com.intelliflow.exception.ResourceNotFoundException;
import com.intelliflow.learning.LearningEngine;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * GET /api/learning            list of all concepts
 * GET /api/learning/{concept}  full Learning Mode content, e.g. /api/learning/Binary%20Search
 */
@RestController
@RequestMapping("/api/learning")
public class LearningController {

    public record ConceptSummary(String name, String whatItDoes, String timeComplexity) {
    }

    private final LearningEngine engine;

    public LearningController(LearningEngine engine) {
        this.engine = engine;
    }

    @GetMapping
    public List<ConceptSummary> list() {
        List<ConceptSummary> out = new ArrayList<>();
        for (String name : engine.conceptNames()) {
            LearningContent c = engine.find(name);
            out.add(new ConceptSummary(c.concept(), c.whatItDoes(), c.timeComplexity()));
        }
        return out;
    }

    @GetMapping("/{concept}")
    public LearningContent get(@PathVariable String concept) {
        LearningContent c = engine.find(concept);
        if (c == null) throw new ResourceNotFoundException("No learning content found for '" + concept + "'.");
        return c;
    }
}
