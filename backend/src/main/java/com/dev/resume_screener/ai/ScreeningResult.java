package com.dev.resume_screener.ai;

import java.util.List;
import java.util.Map;

public record ScreeningResult(
        String candidateName,
        String email,
        int score,
        List<String> matchedSkills,
        List<String> missingSkills,
        String explanation,
        Map<String, Double> skillExperience) {

    public ScreeningResult(
            String candidateName,
            String email,
            int score,
            List<String> matchedSkills,
            List<String> missingSkills,
            String explanation) {
        this(candidateName, email, score, matchedSkills, missingSkills, explanation, Map.of());
    }
}
