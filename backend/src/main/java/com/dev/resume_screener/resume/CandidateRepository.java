package com.dev.resume_screener.resume;

import java.util.List;
import java.util.Optional;
import com.dev.resume_screener.job.Job;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface CandidateRepository extends JpaRepository<Candidate, Long> {
 List<Candidate> findByJobOrderByCreatedAtDesc(Job job);
 Optional<Candidate> findByJobAndResumeId(Job job, Long resumeId);
 void deleteAllByJob(Job job);
 List<Candidate> findByJob(Job job);

 @Query("select c from Candidate c join fetch c.resume where c.job.id = :jobId and c.screenedAt is not null order by c.aiScore desc nulls last, c.id asc")
 List<Candidate> findScreenedByJobIdWithResume(@Param("jobId") Long jobId);
}
