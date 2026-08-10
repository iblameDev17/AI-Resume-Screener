package com.dev.resume_screener.ai;
import java.util.List;
public record ScreeningResult(String candidateName, String email, int score, List<String> matchedSkills, List<String> missingSkills, String explanation) { }
