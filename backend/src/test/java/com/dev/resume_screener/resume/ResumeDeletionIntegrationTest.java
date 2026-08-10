package com.dev.resume_screener.resume;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dev.resume_screener.ResumeScreenerApplication;
import com.dev.resume_screener.exception.ResourceNotFoundException;
import com.dev.resume_screener.job.Job;
import com.dev.resume_screener.job.JobRepository;
import com.dev.resume_screener.user.User;
import com.dev.resume_screener.user.UserRepository;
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
class ResumeDeletionIntegrationTest {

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

    @BeforeEach
    void setUp() {
        candidateRepository.deleteAll();
        resumeRepository.deleteAll();
        jobRepository.deleteAll();
        userRepository.deleteAll();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldDeleteOnlySelectedResumeAndCandidateForOwnedJob() {
        User recruiter = userRepository.save(user("owner@example.com", "Owner"));
        Job job = jobRepository.save(job(recruiter, "Backend Engineer"));
        Resume firstResume = resumeRepository.save(resume("first.pdf"));
        Resume secondResume = resumeRepository.save(resume("second.pdf"));
        Candidate firstCandidate = candidateRepository.save(candidate(job, firstResume));
        Candidate secondCandidate = candidateRepository.save(candidate(job, secondResume));
        authenticateAs(recruiter.getEmail());

        resumeService.deleteResumeForJob(job.getId(), firstResume.getId());

        assertThat(jobRepository.existsById(job.getId())).isTrue();
        assertThat(candidateRepository.findAll()).extracting(Candidate::getId).containsExactly(secondCandidate.getId());
        assertThat(candidateRepository.findAll()).extracting(candidate -> candidate.getResume().getId()).containsExactly(secondResume.getId());
        assertThat(resumeRepository.existsById(firstResume.getId())).isFalse();
        assertThat(resumeRepository.existsById(secondResume.getId())).isTrue();
        assertThat(candidateRepository.existsById(firstCandidate.getId())).isFalse();
        assertThat(candidateRepository.existsById(secondCandidate.getId())).isTrue();
    }

    @Test
    void shouldRejectDeleteFromAnotherRecruiter() {
        User owner = userRepository.save(user("owner@example.com", "Owner"));
        User intruder = userRepository.save(user("intruder@example.com", "Intruder"));
        Job job = jobRepository.save(job(owner, "Backend Engineer"));
        Resume resume = resumeRepository.save(resume("candidate.pdf"));
        Candidate candidate = candidateRepository.save(candidate(job, resume));
        authenticateAs(intruder.getEmail());

        assertThatThrownBy(() -> resumeService.deleteResumeForJob(job.getId(), resume.getId()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("The requested job could not be found.");

        assertThat(candidateRepository.existsById(candidate.getId())).isTrue();
        assertThat(resumeRepository.existsById(resume.getId())).isTrue();
    }

    @Test
    void shouldRejectWrongJobAndResumeCombination() {
        User recruiter = userRepository.save(user("owner@example.com", "Owner"));
        Job firstJob = jobRepository.save(job(recruiter, "Backend Engineer"));
        Job secondJob = jobRepository.save(job(recruiter, "Frontend Engineer"));
        Resume resume = resumeRepository.save(resume("candidate.pdf"));
        Candidate candidate = candidateRepository.save(candidate(firstJob, resume));
        authenticateAs(recruiter.getEmail());

        assertThatThrownBy(() -> resumeService.deleteResumeForJob(secondJob.getId(), resume.getId()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("The resume could not be found for this job.");

        assertThat(candidateRepository.existsById(candidate.getId())).isTrue();
        assertThat(resumeRepository.existsById(resume.getId())).isTrue();
    }

    @Test
    void shouldRejectMissingResume() {
        User recruiter = userRepository.save(user("owner@example.com", "Owner"));
        Job job = jobRepository.save(job(recruiter, "Backend Engineer"));
        authenticateAs(recruiter.getEmail());

        assertThatThrownBy(() -> resumeService.deleteResumeForJob(job.getId(), 9999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("The resume could not be found for this job.");
    }

    private void authenticateAs(String email) {
        UserDetails principal = org.springframework.security.core.userdetails.User.withUsername(email)
                .password("password")
                .authorities("ROLE_RECRUITER")
                .build();
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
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

    private Job job(User recruiter, String title) {
        return Job.builder()
                .title(title)
                .description("Review resumes for this role.")
                .requiredSkills("Java,Spring")
                .createdBy(recruiter)
                .build();
    }

    private Resume resume(String fileName) {
        return Resume.builder()
                .fileName(fileName)
                .contentType("application/pdf")
                .fileSize(1024L)
                .extractedText("Experienced engineer")
                .build();
    }

    private Candidate candidate(Job job, Resume resume) {
        return Candidate.builder()
                .job(job)
                .resume(resume)
                .candidateName("Taylor Candidate")
                .email("candidate@example.com")
                .build();
    }
}
