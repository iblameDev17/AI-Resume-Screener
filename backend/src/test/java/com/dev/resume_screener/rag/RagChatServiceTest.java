package com.dev.resume_screener.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dev.resume_screener.ai.GeminiClient;
import com.dev.resume_screener.resume.Candidate;
import com.dev.resume_screener.resume.CandidateRepository;
import com.dev.resume_screener.resume.Resume;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RagChatServiceTest {
    @Mock
    private RagChatPersistenceService persistenceService;
    @Mock
    private RagIndexingService indexingService;
    @Mock
    private RagRetrievalService retrievalService;
    @Mock
    private CandidateRepository candidateRepository;
    @Mock
    private GeminiClient geminiClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void doesNotCallGeminiWhenRetrievedEvidenceIsEmpty() {
        RagChatService service = service();
        RagIndexStatusResponse status = readyStatus();
        RagChatPersistenceService.AskContext context = context("Who knows Java?");
        when(indexingService.status(7L)).thenReturn(status);
        when(persistenceService.startQuestion(eq(7L), any(ChatQuestionRequest.class), eq(status))).thenReturn(context);
        when(retrievalService.retrieve(7L, "Who knows Java?")).thenReturn(List.of());
        when(persistenceService.finishAnswer(eq(context), eq(RagChatService.INSUFFICIENT), eq(List.of())))
                .thenReturn(new ChatQuestionResponse(3L, context.userMessage(), assistant(RagChatService.INSUFFICIENT, List.of())));

        ChatQuestionResponse response = service.ask(7L, new ChatQuestionRequest(3L, "Who knows Java?"));

        assertThat(response.assistantMessage().content()).isEqualTo(RagChatService.INSUFFICIENT);
        verify(geminiClient, never()).generateContent(any(), any());
    }

    @Test
    void invalidSourceIdsDoNotFallBackToRetrievedChunks() throws Exception {
        RagChatService service = service();
        RagIndexStatusResponse status = readyStatus();
        RagChatPersistenceService.AskContext context = context("Summarize Avery");
        RetrievedChunk chunk = new RetrievedChunk(11L, 7L, 21L, 31L, 0, RagSourceType.RESUME, "Avery has Java experience.", "hash", "gemini-embedding-2", 768, 0.1, 0.9, "Avery", "avery.pdf");
        when(indexingService.status(7L)).thenReturn(status);
        when(persistenceService.startQuestion(eq(7L), any(ChatQuestionRequest.class), eq(status))).thenReturn(context);
        when(retrievalService.retrieve(7L, "Summarize Avery")).thenReturn(List.of(chunk));
        when(geminiClient.generateContent(any(String.class), any(Map.class))).thenReturn(geminiResponse("Avery has Java experience.", List.of(999L)));
        ArgumentCaptor<List<RagSourceResponse>> sources = ArgumentCaptor.forClass(List.class);
        when(persistenceService.finishAnswer(eq(context), eq("Avery has Java experience."), sources.capture()))
                .thenReturn(new ChatQuestionResponse(3L, context.userMessage(), assistant("Avery has Java experience.", List.of())));

        service.ask(7L, new ChatQuestionRequest(3L, "Summarize Avery"));

        assertThat(sources.getValue()).isEmpty();
    }


    @Test
    void comparisonQuestionQueriesAllScreenedCandidatesAndBypassesTopKRetrieval() throws Exception {
        RagChatService service = service();
        RagIndexStatusResponse status = readyStatus();
        String question = "Who has the most Python experience?";
        RagChatPersistenceService.AskContext context = context(question);
        Candidate other = screenedCandidate(101L, 201L, "Alex", "alex.pdf", 82, "{\"Python\":2.0}");
        Candidate best = screenedCandidate(102L, 202L, "Priya", "priya.pdf", 79, "{\"Python\":7.5}");

        when(indexingService.status(7L)).thenReturn(status);
        when(persistenceService.startQuestion(eq(7L), any(ChatQuestionRequest.class), eq(status))).thenReturn(context);
        when(candidateRepository.findScreenedByJobIdWithResume(7L)).thenReturn(List.of(other, best));
        when(geminiClient.generateContent(any(String.class), any(Map.class)))
                .thenReturn(comparisonResponse("Priya has the most Python experience (7.5 years).", List.of(102L, 999L)));

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<List<RagSourceResponse>> sourcesCaptor = ArgumentCaptor.forClass(List.class);
        when(persistenceService.finishAnswer(eq(context), eq("Priya has the most Python experience (7.5 years)."), sourcesCaptor.capture()))
                .thenReturn(new ChatQuestionResponse(3L, context.userMessage(), assistant("Priya has the most Python experience (7.5 years).", List.of())));

        service.ask(7L, new ChatQuestionRequest(3L, question));

        verify(retrievalService, never()).retrieve(any(), any());
        verify(geminiClient).generateContent(promptCaptor.capture(), any(Map.class));
        assertThat(promptCaptor.getValue()).contains("Priya").contains("7.5").contains("Alex").contains("2.0");
        assertThat(sourcesCaptor.getValue()).hasSize(1);
        assertThat(sourcesCaptor.getValue().get(0).candidateId()).isEqualTo(102L);
        assertThat(sourcesCaptor.getValue().get(0).sourceType()).isEqualTo("CANDIDATE_SUMMARY");
    }

    @Test
    void comparisonQuestionReturnsHelpfulMessageWhenNoCandidatesScreened() {
        RagChatService service = service();
        RagIndexStatusResponse status = readyStatus();
        String question = "Compare all candidates";
        RagChatPersistenceService.AskContext context = context(question);
        when(indexingService.status(7L)).thenReturn(status);
        when(persistenceService.startQuestion(eq(7L), any(ChatQuestionRequest.class), eq(status))).thenReturn(context);
        when(candidateRepository.findScreenedByJobIdWithResume(7L)).thenReturn(List.of());
        when(persistenceService.finishAnswer(eq(context), eq(RagChatService.NO_SCREENED_CANDIDATES), eq(List.of())))
                .thenReturn(new ChatQuestionResponse(3L, context.userMessage(), assistant(RagChatService.NO_SCREENED_CANDIDATES, List.of())));

        ChatQuestionResponse response = service.ask(7L, new ChatQuestionRequest(3L, question));

        assertThat(response.assistantMessage().content()).isEqualTo(RagChatService.NO_SCREENED_CANDIDATES);
        verify(retrievalService, never()).retrieve(any(), any());
        verify(geminiClient, never()).generateContent(any(), any());
    }

    private Candidate screenedCandidate(Long candidateId, Long resumeId, String name, String fileName, int score, String skillExpJson) {
        Resume resume = Resume.builder().id(resumeId).fileName(fileName).extractedText("secret raw text").build();
        return Candidate.builder()
                .id(candidateId)
                .resume(resume)
                .candidateName(name)
                .aiScore(score)
                .matchedSkills("[\"Python\"]")
                .missingSkills("[]")
                .skillExperienceJson(skillExpJson)
                .aiExplanation("Strong backend developer.")
                .screenedAt(LocalDateTime.now())
                .build();
    }

    private ObjectNode comparisonResponse(String answer, List<Long> candidateIds) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("answer", answer);
        var array = payload.putArray("candidateIds");
        candidateIds.forEach(array::add);
        ObjectNode part = objectMapper.createObjectNode();
        part.put("text", payload.toString());
        ObjectNode content = objectMapper.createObjectNode();
        content.putArray("parts").add(part);
        ObjectNode candidate = objectMapper.createObjectNode();
        candidate.set("content", content);
        ObjectNode response = objectMapper.createObjectNode();
        response.putArray("candidates").add(candidate);
        return response;
    }

    private ObjectNode geminiResponse(String answer, List<Long> sourceIds) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("answer", answer);
        payload.putArray("sourceChunkIds").add(sourceIds.get(0));
        ObjectNode part = objectMapper.createObjectNode();
        part.put("text", payload.toString());
        ObjectNode content = objectMapper.createObjectNode();
        content.putArray("parts").add(part);
        ObjectNode candidate = objectMapper.createObjectNode();
        candidate.set("content", content);
        ObjectNode response = objectMapper.createObjectNode();
        response.putArray("candidates").add(candidate);
        return response;
    }
    private RagChatService service() {
        return new RagChatService(persistenceService, indexingService, retrievalService, candidateRepository, geminiClient, new RagProperties(1200, 200, 8, 0.35, 14000, 10), objectMapper);
    }

    private RagIndexStatusResponse readyStatus() {
        return new RagIndexStatusResponse(7L, "READY", 1, 1, 1, 0, 0, 2, 0, 0, "gemini-embedding-2", 768, "config", RagFingerprintService.SOURCE_FORMAT_VERSION, false, "Candidate knowledge is ready.");
    }

    private RagChatPersistenceService.AskContext context(String question) {
        ChatMessageResponse user = new ChatMessageResponse(5L, "USER", question, List.of(), LocalDateTime.now());
        return new RagChatPersistenceService.AskContext(
                new RagChatPersistenceService.JobContext(7L, "Backend Engineer", "Java", "Build APIs"),
                new RagChatPersistenceService.SessionContext(3L, "Session"),
                user,
                List.of(),
                question,
                "READY");
    }

    private ChatMessageResponse assistant(String answer, List<RagSourceResponse> sources) {
        return new ChatMessageResponse(6L, "ASSISTANT", answer, sources, LocalDateTime.now());
    }
}

