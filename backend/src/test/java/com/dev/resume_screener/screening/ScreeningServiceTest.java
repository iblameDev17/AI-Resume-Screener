package com.dev.resume_screener.screening;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.dev.resume_screener.ai.AIService;
import com.dev.resume_screener.ai.GeminiApiException;
import com.dev.resume_screener.ai.GeminiProperties;
import com.dev.resume_screener.ai.GeminiRateLimitException;
import com.dev.resume_screener.ai.ScreeningResult;
import com.dev.resume_screener.exception.ResourceNotFoundException;
import com.dev.resume_screener.job.Job;
import com.dev.resume_screener.job.JobRepository;
import com.dev.resume_screener.resume.Candidate;
import com.dev.resume_screener.resume.CandidateRepository;
import com.dev.resume_screener.resume.Resume;
import com.dev.resume_screener.user.CurrentUserService;
import com.dev.resume_screener.user.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ScreeningServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private CandidateRepository candidateRepository;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private AIService aiService;

    @Mock
    private ScreeningPersistenceService persistenceService;

    private ScreeningService screeningService;
    private User recruiter;
    private Job job;

    @BeforeEach
    void setUp() {
        screeningService = new ScreeningService(
                jobRepository,
                candidateRepository,
                currentUserService,
                aiService,
                persistenceService,
                new GeminiProperties("key", "model", "http://example.test", 0, 2, 60),
                new ObjectMapper());
        recruiter = user(1L, "owner@example.com");
        job = job(recruiter);
    }

    @Test
    void shouldProcessOnlyUnscreenedCandidatesAndSkipAlreadyScreenedOnes() {
        Candidate screened = screenedCandidate(11L, 91);
        Candidate ready = readyCandidate(12L, "new.pdf", "New resume text");
        ownedJob();
        when(candidateRepository.findByJob(job)).thenReturn(List.of(screened, ready));
        when(aiService.screen(job, "New resume text")).thenReturn(result("New Candidate", 82));

        ScreeningBatchResponse response = screeningService.screen(job.getId());

        assertThat(response.totalCandidates()).isEqualTo(2);
        assertThat(response.attemptedCount()).isEqualTo(1);
        assertThat(response.screenedCount()).isEqualTo(1);
        assertThat(response.skippedCount()).isEqualTo(1);
        assertThat(response.results()).extracting(ScreeningItemResponse::status)
                .containsExactly(ScreeningItemStatus.SKIPPED_ALREADY_SCREENED, ScreeningItemStatus.SCREENED);
        verify(aiService).screen(job, "New resume text");
        verify(aiService, never()).screen(job, screened.getResume().getExtractedText());
        verify(persistenceService).save(ready.getId(), result("New Candidate", 82));
    }

    @Test
    void shouldNotCallGeminiWhenAllCandidatesAreAlreadyScreened() {
        ownedJob();
        when(candidateRepository.findByJob(job)).thenReturn(List.of(screenedCandidate(11L, 91), screenedCandidate(12L, 80)));

        ScreeningBatchResponse response = screeningService.screen(job.getId());

        assertThat(response.attemptedCount()).isZero();
        assertThat(response.skippedCount()).isEqualTo(2);
        verifyNoInteractions(aiService);
        verifyNoInteractions(persistenceService);
    }

    @Test
    void shouldProcessOnlyNewResumeAfterPreviousScreening() {
        Candidate oldCandidate = screenedCandidate(11L, 91);
        Candidate newCandidate = readyCandidate(12L, "new.pdf", "New candidate text");
        ownedJob();
        when(candidateRepository.findByJob(job)).thenReturn(List.of(oldCandidate, newCandidate));
        when(aiService.screen(job, "New candidate text")).thenReturn(result("New Candidate", 77));

        ScreeningBatchResponse response = screeningService.screen(job.getId());

        assertThat(response.attemptedCount()).isEqualTo(1);
        assertThat(response.screenedCount()).isEqualTo(1);
        verify(persistenceService).save(newCandidate.getId(), result("New Candidate", 77));
        verify(persistenceService, never()).save(oldCandidate.getId(), result("Old Candidate", 91));
    }

    @Test
    void shouldPreservePartialSuccessWhenOneCandidateFails() {
        Candidate first = readyCandidate(11L, "first.pdf", "First text");
        Candidate second = readyCandidate(12L, "second.pdf", "Second text");
        ownedJob();
        when(candidateRepository.findByJob(job)).thenReturn(List.of(first, second));
        when(aiService.screen(job, "First text")).thenReturn(result("First", 86));
        when(aiService.screen(job, "Second text")).thenThrow(new GeminiApiException("AI returned an invalid screening result."));

        ScreeningBatchResponse response = screeningService.screen(job.getId());

        assertThat(response.screenedCount()).isEqualTo(1);
        assertThat(response.failedCount()).isEqualTo(1);
        assertThat(response.results()).extracting(ScreeningItemResponse::status)
                .containsExactly(ScreeningItemStatus.SCREENED, ScreeningItemStatus.FAILED);
        verify(persistenceService).save(first.getId(), result("First", 86));
        verify(persistenceService, never()).save(second.getId(), result("Second", 0));
    }

    @Test
    void shouldStopRemainingCallsWhenQuotaIsReached() {
        Candidate first = readyCandidate(11L, "first.pdf", "First text");
        Candidate second = readyCandidate(12L, "second.pdf", "Second text");
        Candidate third = readyCandidate(13L, "third.pdf", "Third text");
        ownedJob();
        when(candidateRepository.findByJob(job)).thenReturn(List.of(first, second, third));
        when(aiService.screen(job, "First text")).thenReturn(result("First", 86));
        when(aiService.screen(job, "Second text")).thenThrow(new GeminiRateLimitException());

        ScreeningBatchResponse response = screeningService.screen(job.getId());

        assertThat(response.quotaReached()).isTrue();
        assertThat(response.attemptedCount()).isEqualTo(2);
        assertThat(response.screenedCount()).isEqualTo(1);
        assertThat(response.failedCount()).isEqualTo(1);
        assertThat(response.results()).extracting(ScreeningItemResponse::status)
                .containsExactly(ScreeningItemStatus.SCREENED, ScreeningItemStatus.FAILED, ScreeningItemStatus.NOT_ATTEMPTED_QUOTA_REACHED);
        verify(aiService, never()).screen(job, "Third text");
        verify(persistenceService).save(first.getId(), result("First", 86));
    }

    @Test
    void shouldHandleMissingExtractedResumeTextSafely() {
        Candidate candidate = readyCandidate(11L, "empty.pdf", "");
        ownedJob();
        when(candidateRepository.findByJob(job)).thenReturn(List.of(candidate));

        ScreeningBatchResponse response = screeningService.screen(job.getId());

        assertThat(response.failedCount()).isEqualTo(1);
        assertThat(response.results().get(0).status()).isEqualTo(ScreeningItemStatus.FAILED);
        verifyNoInteractions(aiService);
        verifyNoInteractions(persistenceService);
    }

    @Test
    void shouldRejectScreeningAnotherRecruitersJob() {
        User intruder = user(2L, "intruder@example.com");
        when(currentUserService.getCurrentUser()).thenReturn(intruder);
        when(jobRepository.findByIdAndCreatedBy(job.getId(), intruder)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> screeningService.screen(job.getId()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("The requested job could not be found.");
        verifyNoInteractions(aiService);
    }

    @Test
    void shouldRejectRetrievingAnotherRecruitersCandidates() {
        User intruder = user(2L, "intruder@example.com");
        when(currentUserService.getCurrentUser()).thenReturn(intruder);
        when(jobRepository.findByIdAndCreatedBy(job.getId(), intruder)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> screeningService.getCandidates(job.getId()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("The requested job could not be found.");
    }

    @Test
    void shouldSortCandidateResultsByScreenedStatusScoreAndId() {
        Candidate high = screenedCandidate(13L, 95);
        Candidate low = screenedCandidate(11L, 60);
        Candidate tiedLowerId = screenedCandidate(10L, 80);
        Candidate tiedHigherId = screenedCandidate(12L, 80);
        Candidate ready = readyCandidate(14L, "ready.pdf", "Ready text");
        ownedJob();
        when(candidateRepository.findByJob(job)).thenReturn(List.of(ready, low, tiedHigherId, high, tiedLowerId));

        List<CandidateResponse> responses = screeningService.getCandidates(job.getId());

        assertThat(responses).extracting(CandidateResponse::candidateId)
                .containsExactly(13L, 10L, 12L, 11L, 14L);
        assertThat(responses.get(0).matchedSkills()).containsExactly("Java", "Spring");
        assertThat(responses.get(4).status()).isEqualTo("READY");
    }

    @Test
    void shouldReturnEmptySkillsWhenStoredJsonCannotBeDeserialized() {
        Candidate candidate = screenedCandidate(11L, 70);
        candidate.setMatchedSkills("not-json");
        ownedJob();
        when(candidateRepository.findByJob(job)).thenReturn(List.of(candidate));

        List<CandidateResponse> responses = screeningService.getCandidates(job.getId());

        assertThat(responses.get(0).matchedSkills()).isEmpty();
        assertThat(responses.get(0).missingSkills()).containsExactly("AWS");
    }

    private void ownedJob() {
        when(currentUserService.getCurrentUser()).thenReturn(recruiter);
        when(jobRepository.findByIdAndCreatedBy(job.getId(), recruiter)).thenReturn(Optional.of(job));
    }

    private ScreeningResult result(String name, int score) {
        return new ScreeningResult(name, "candidate@example.com", score, List.of("Java", "Spring"), List.of("AWS"), "Useful explanation.");
    }

    private Candidate readyCandidate(Long id, String fileName, String extractedText) {
        return Candidate.builder()
                .id(id)
                .job(job)
                .resume(Resume.builder().id(id + 100).fileName(fileName).extractedText(extractedText).build())
                .createdAt(LocalDateTime.now())
                .build();
    }

    private Candidate screenedCandidate(Long id, int score) {
        Candidate candidate = readyCandidate(id, "candidate-" + id + ".pdf", "Screened text " + id);
        candidate.setCandidateName(id == 11L ? "Old Candidate" : "Candidate " + id);
        candidate.setEmail("candidate" + id + "@example.com");
        candidate.setAiScore(score);
        candidate.setMatchedSkills("[\"Java\",\"Spring\"]");
        candidate.setMissingSkills("[\"AWS\"]");
        candidate.setAiExplanation("Saved explanation.");
        candidate.setScreenedAt(LocalDateTime.of(2026, 7, 26, 10, 0).plusMinutes(id));
        return candidate;
    }

    private Job job(User owner) {
        return Job.builder()
                .id(10L)
                .title("Java Engineer")
                .description("Build APIs")
                .requiredSkills("Java,Spring")
                .createdBy(owner)
                .build();
    }

    private User user(Long id, String email) {
        return User.builder()
                .id(id)
                .email(email)
                .name("Recruiter")
                .provider("LOCAL")
                .role("RECRUITER")
                .build();
    }
}