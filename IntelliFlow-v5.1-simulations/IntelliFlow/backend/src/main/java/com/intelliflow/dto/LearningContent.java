package com.intelliflow.dto;

import java.util.List;

/** Everything shown in "Learning Mode" for one concept. */
public record LearningContent(
        String concept,
        String whatItDoes,
        String explanation,
        List<String> howItWorks,
        String timeComplexity,
        String spaceComplexity,
        List<String> advantages,
        List<String> improvements,
        String whenToUse,
        String example,
        List<String> dryRun,
        List<VisualStep> visualization,
        String aboutThisCode) {

    /** Returns a copy that also describes the student's own submission. */
    public LearningContent withAboutThisCode(String text) {
        return new LearningContent(concept, whatItDoes, explanation, howItWorks, timeComplexity,
                spaceComplexity, advantages, improvements, whenToUse, example, dryRun, visualization, text);
    }
}
