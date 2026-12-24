package com.dev.resume_screener.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.dev.resume_screener.job.Job;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AIServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private GeminiClient geminiClient;

    @Test
    void shouldParseAndValidateStructuredGeminiResult() throws Exception {
        AIService aiService = new AIService(geminiClient, objectMapper);
        when(geminiClient.generateContent(anyString(), anyMap())).thenReturn(geminiResponse("""
                {"candidateName":"Avery Stone","email":"avery@example.com","score":88,"matchedSkills":["Java","Java","Spring"],"missingSkills":["AWS"],"explanation":"Strong Java and Spring experience."}
                """));

        ScreeningResult result = aiService.screen(job(), "Avery Stone Java Spring");

        assertThat(result.candidateName()).isEqualTo("Avery Stone");
        assertThat(result.email()).isEqualTo("avery@example.com");
        assertThat(result.score()).isEqualTo(88);
        assertThat(result.matchedSkills()).containsExactly("Java", "Spring");
        assertThat(result.missingSkills()).containsExactly("AWS");
        assertThat(result.explanation()).isEqualTo("Strong Java and Spring experience.");
    }

    @Test
    void shouldParseAndDeduplicateSkillExperience() throws Exception {
        AIService aiService = new AIService(geminiClient, objectMapper);
        when(geminiClient.generateContent(anyString(), anyMap())).thenReturn(geminiResponse("""
                {"candidateName":"Priya","email":"priya@example.com","score":91,"matchedSkills":["Python"],"missingSkills":[],"explanation":"Strong Python experience.","skillExperience":[{"skill":"Python","years":7.5},{"skill":"python","years":4.0},{"skill":"Java","years":-2},{"skill":"SQL","years":3.0}]}
                """));

        ScreeningResult result = aiService.screen(job(), "Priya Python 7.5 years SQL 3 years");

        assertThat(result.skillExperience())
                .containsEntry("Python", 7.5)
                .containsEntry("SQL", 3.0)
                .doesNotContainKey("Java");
    }

    @Test
    void shouldSanitizeInvalidEmailToNull() throws Exception {
        AIService aiService = new AIService(geminiClient, objectMapper);
        when(geminiClient.generateContent(anyString(), anyMap())).thenReturn(geminiResponse("""
                {"candidateName":null,"email":"not-an-email","score":55,"matchedSkills":[],"missingSkills":[],"explanation":"Some relevant experience."}
                """));

        ScreeningResult result = aiService.screen(job(), "resume text");

        assertThat(result.candidateName()).isNull();
        assertThat(result.email()).isNull();
    }

    @Test
    void shouldRejectInvalidScore() throws Exception {
        AIService aiService = new AIService(geminiClient, objectMapper);
        when(geminiClient.generateContent(anyString(), anyMap())).thenReturn(geminiResponse("""
                {"candidateName":"Avery","email":null,"score":101,"matchedSkills":[],"missingSkills":[],"explanation":"Invalid score."}
                """));

        assertThatThrownBy(() -> aiService.screen(job(), "resume text"))
                .isInstanceOf(GeminiApiException.class)
                .hasMessage("AI returned an invalid screening result.");
    }

    @Test
    void shouldRejectMalformedGeminiJson() throws Exception {
        AIService aiService = new AIService(geminiClient, objectMapper);
        when(geminiClient.generateContent(anyString(), anyMap())).thenReturn(geminiResponse("not-json"));

        assertThatThrownBy(() -> aiService.screen(job(), "resume text"))
                .isInstanceOf(GeminiApiException.class)
                .hasMessage("AI returned an invalid screening result.");
    }

    @Test
    void shouldRejectEmptyGeminiResponse() throws Exception {
        AIService aiService = new AIService(geminiClient, objectMapper);
        when(geminiClient.generateContent(anyString(), anyMap())).thenReturn(objectMapper.readTree("{}"));

        assertThatThrownBy(() -> aiService.screen(job(), "resume text"))
                .isInstanceOf(GeminiApiException.class)
                .hasMessage("AI returned an invalid screening result.");
    }

    private JsonNode geminiResponse(String text) throws Exception {
        return objectMapper.readTree(objectMapper.writeValueAsString(java.util.Map.of(
                "candidates", java.util.List.of(java.util.Map.of(
                        "content", java.util.Map.of("parts", java.util.List.of(java.util.Map.of("text", text))))))));
    }

    private Job job() {
        return Job.builder()
                .title("Java Engineer")
                .description("Build APIs")
                .requiredSkills("Java,Spring")
                .build();
    }
}