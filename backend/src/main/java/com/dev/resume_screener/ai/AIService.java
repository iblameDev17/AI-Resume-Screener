package com.dev.resume_screener.ai;

import com.dev.resume_screener.job.Job;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AIService {
    private final GeminiClient client;
    private final ObjectMapper mapper;

    public ScreeningResult screen(Job job, String resume) {
        try {
            JsonNode response = client.generateContent(prompt(job, resume), schema());
            String text = response.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText();
            return validate(mapper.readTree(text));
        } catch (GeminiApiException e) {
            throw e;
        } catch (Exception e) {
            throw new GeminiApiException("AI returned an invalid screening result.");
        }
    }

    private ScreeningResult validate(JsonNode n) {
        int score = n.path("score").asInt(-1);
        String explanation = text(n, "explanation");
        if (score < 0 || score > 100 || !StringUtils.hasText(explanation) || explanation.length() > 2000) {
            throw new GeminiApiException("AI returned an invalid screening result.");
        }
        String email = text(n, "email");
        if (StringUtils.hasText(email) && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            email = null;
        }
        return new ScreeningResult(
                text(n, "candidateName"),
                email,
                score,
                skills(n.path("matchedSkills")),
                skills(n.path("missingSkills")),
                explanation.trim(),
                skillExperience(n.path("skillExperience")));
    }

    private String text(JsonNode n, String f) {
        return n.path(f).isNull() ? null : n.path(f).asText(null);
    }

    private List<String> skills(JsonNode n) {
        if (!n.isArray()) {
            throw new GeminiApiException("AI returned an invalid screening result.");
        }
        Map<String, String> unique = new LinkedHashMap<>();
        n.forEach(x -> {
            String s = x.asText("").trim();
            if (!s.isBlank()) {
                unique.putIfAbsent(s.toLowerCase(Locale.ROOT), s);
            }
        });
        return new ArrayList<>(unique.values());
    }

    private Map<String, Double> skillExperience(JsonNode n) {
        if (n.isMissingNode() || n.isNull()) {
            return Map.of();
        }
        if (!n.isArray()) {
            throw new GeminiApiException("AI returned an invalid screening result.");
        }
        Map<String, String> canonicalNames = new LinkedHashMap<>();
        Map<String, Double> result = new LinkedHashMap<>();
        for (JsonNode entry : n) {
            String skill = entry.path("skill").asText("").trim();
            JsonNode yearsNode = entry.path("years");
            if (skill.isBlank() || !yearsNode.isNumber()) {
                continue;
            }
            double years = yearsNode.asDouble(-1);
            if (years < 0 || years > 60 || Double.isNaN(years) || Double.isInfinite(years)) {
                continue;
            }
            double rounded = Math.round(years * 10.0) / 10.0;
            String key = skill.toLowerCase(Locale.ROOT);
            String canonical = canonicalNames.computeIfAbsent(key, ignored -> skill);
            result.merge(canonical, rounded, Math::max);
        }
        return result;
    }

    private String prompt(Job j, String r) {
        return "Screen this resume only against the job. Do not invent facts or consider protected/irrelevant personal attributes. "
                + "Fixed rubric: required skills 40, relevant experience 25, projects/domain 15, education/certifications 10, preferred tools 10. "
                + "Name/email must be null when absent. For skillExperience, list approximate years of experience per technical skill only when supported by the resume (omit skills whose duration cannot be inferred). "
                + "Explain in 2-4 concise recruiter-facing sentences.\n"
                + "JOB TITLE: " + j.getTitle() + "\n"
                + "JOB DESCRIPTION: " + j.getDescription() + "\n"
                + "REQUIRED SKILLS: " + j.getRequiredSkills() + "\n"
                + "RESUME: " + r;
    }

    private Map<String, Object> schema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("candidateName", Map.of("type", "STRING", "nullable", true));
        properties.put("email", Map.of("type", "STRING", "nullable", true));
        properties.put("score", Map.of("type", "INTEGER", "minimum", 0, "maximum", 100));
        properties.put("matchedSkills", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        properties.put("missingSkills", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        properties.put("explanation", Map.of("type", "STRING"));
        properties.put("skillExperience", Map.of(
                "type", "ARRAY",
                "items", Map.of(
                        "type", "OBJECT",
                        "properties", Map.of(
                                "skill", Map.of("type", "STRING"),
                                "years", Map.of("type", "NUMBER", "minimum", 0, "maximum", 60)),
                        "required", List.of("skill", "years"))));
        return Map.of(
                "type", "OBJECT",
                "properties", properties,
                "required", List.of("candidateName", "email", "score", "matchedSkills", "missingSkills", "explanation"));
    }
}
