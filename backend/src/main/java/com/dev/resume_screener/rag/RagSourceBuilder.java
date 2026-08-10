package com.dev.resume_screener.rag;

import com.dev.resume_screener.resume.Candidate;
import org.springframework.util.StringUtils;

final class RagSourceBuilder {
    private RagSourceBuilder() { }

    static String buildSourceText(Candidate candidate) {
        StringBuilder builder = new StringBuilder();
        builder.append("Candidate: ").append(safeName(candidate)).append('\n');
        builder.append("Resume file: ").append(candidate.getResume().getFileName()).append('\n');
        builder.append("Source type: RESUME\n\n");
        if (StringUtils.hasText(candidate.getResume().getExtractedText())) {
            builder.append(candidate.getResume().getExtractedText()).append("\n\n");
        }
        if (candidate.getAiScore() != null || StringUtils.hasText(candidate.getAiExplanation())
                || StringUtils.hasText(candidate.getMatchedSkills()) || StringUtils.hasText(candidate.getMissingSkills())) {
            builder.append("Saved screening summary:\n");
            if (candidate.getAiScore() != null) builder.append("AI score: ").append(candidate.getAiScore()).append("/100\n");
            if (StringUtils.hasText(candidate.getMatchedSkills())) builder.append("Matched skills: ").append(candidate.getMatchedSkills()).append('\n');
            if (StringUtils.hasText(candidate.getMissingSkills())) builder.append("Missing skills: ").append(candidate.getMissingSkills()).append('\n');
            if (StringUtils.hasText(candidate.getAiExplanation())) builder.append("Explanation: ").append(candidate.getAiExplanation()).append('\n');
        }
        return builder.toString();
    }

    static String safeName(Candidate candidate) {
        return StringUtils.hasText(candidate.getCandidateName()) ? candidate.getCandidateName() : "Candidate " + candidate.getId();
    }
}
