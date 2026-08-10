package com.dev.resume_screener.screening;

import static org.assertj.core.api.Assertions.assertThat;

import com.dev.resume_screener.ResumeScreenerApplication;
import com.dev.resume_screener.ai.ScreeningResult;
import com.dev.resume_screener.job.Job;
import com.dev.resume_screener.job.JobRepository;
import com.dev.resume_screener.resume.Candidate;
import com.dev.resume_screener.resume.CandidateRepository;
import com.dev.resume_screener.resume.Resume;
import com.dev.resume_screener.resume.ResumeRepository;
import com.dev.resume_screener.resume.ResumeService;
import com.dev.resume_screener.user.User;
import com.dev.resume_screener.user.UserRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(classes = ResumeScreenerApplication.class)
@ActiveProfiles("test")
class ScreeningPersistenceIntegrationTest {

    @Autowired
    private ScreeningPersistenceService persistenceService;

    @Autowired
    private ScreeningService screeningService;

    @Autowired
    private ResumeService resumeService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private ResumeRepository resumeRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    private User recruiter;
    private Job job;
    private Resume resume;
    private Candidate candidate;

    @BeforeEach
    void setUp() {
        candidateRepository.deleteAll();
        resumeRepository.deleteAll();
        jobRepository.deleteAll();
        userRepository.deleteAll();
        SecurityContextHolder.clearContext();
        recruiter = userRepository.save(user("owner@example.com", "Owner"));
        job = jobRepository.save(job(recruiter));
        resume = resumeRepository.save(resume("candidate.pdf"));
        candidate = candidateRepository.save(candidate(job, resume));
        authenticateAs(recruiter.getEmail());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldUpdateExistingCandidateRowAndSerializeSkillJson() {
        persistenceService.save(candidate.getId(), new ScreeningResult(
                "Avery Stone",
                "avery@example.com",
                92,
                List.of("Java", "Spring"),
                List.of("AWS"),
                "Strong fit for the backend role."));

        Candidate saved = candidateRepository.findById(candidate.getId()).orElseThrow();
        assertThat(candidateRepository.count()).isEqualTo(1);
        assertThat(saved.getCandidateName()).isEqualTo("Avery Stone");
        assertThat(saved.getEmail()).isEqualTo("avery@example.com");
        assertThat(saved.getAiScore()).isEqualTo(92);
        assertThat(saved.getMatchedSkills()).isEqualTo("[\"Java\",\"Spring\"]");
        assertThat(saved.getMissingSkills()).isEqualTo("[\"AWS\"]");
        assertThat(saved.getAiExplanation()).isEqualTo("Strong fit for the backend role.");
        assertThat(saved.getScreenedAt()).isNotNull();

        List<CandidateResponse> responses = screeningService.getCandidates(job.getId());
        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).matchedSkills()).containsExactly("Java", "Spring");
        assertThat(responses.get(0).missingSkills()).containsExactly("AWS");
        assertThat(responses.get(0).status()).isEqualTo("SCREENED");
    }

    @Test
    void shouldDeleteScreenedResumeAndLinkedCandidateAiResult() {
        persistenceService.save(candidate.getId(), new ScreeningResult(
                "Avery Stone",
                "avery@example.com",
                92,
                List.of("Java"),
                List.of("AWS"),
                "Strong fit."));

        resumeService.deleteResumeForJob(job.getId(), resume.getId());

        assertThat(candidateRepository.existsById(candidate.getId())).isFalse();
        assertThat(resumeRepository.existsById(resume.getId())).isFalse();
        assertThat(screeningService.getCandidates(job.getId())).isEmpty();
    }

    private void authenticateAs(String email) {
        UserDetails principal = org.springframework.security.core.userdetails.User.withUsername(email)
                .password("password")
                .authorities("ROLE_RECRUITER")
                .build();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.getAuthorities()));
    }

    private User user(String email, String name) {
        return User.builder()
                .email(email)
                .name(name)
                .provider("LOCAL")
                .role("RECRUITER")
                .password("encoded-password")
                .build();
    }

    private Job job(User recruiter) {
        return Job.builder()
                .title("Java Engineer")
                .description("Build APIs")
                .requiredSkills("Java,Spring")
                .createdBy(recruiter)
                .build();
    }

    private Resume resume(String fileName) {
        return Resume.builder()
                .fileName(fileName)
                .contentType("application/pdf")
                .fileSize(1024L)
                .extractedText("Experienced Java engineer")
                .build();
    }

    private Candidate candidate(Job job, Resume resume) {
        return Candidate.builder()
                .job(job)
                .resume(resume)
                .build();
    }
}