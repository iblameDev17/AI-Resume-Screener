package com.dev.resume_screener.resume;

import java.util.List;
import java.util.Optional;
import com.dev.resume_screener.job.Job;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CandidateRepository extends JpaRepository<Candidate, Long> {
 List<Candidate> findByJobOrderByCreatedAtDesc(Job job);
 Optional<Candidate> findByJobAndResumeId(Job job, Long resumeId);
 void deleteAllByJob(Job job);
 List<Candidate> findByJob(Job job);
}
