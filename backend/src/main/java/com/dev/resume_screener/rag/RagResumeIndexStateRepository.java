package com.dev.resume_screener.rag;

import com.dev.resume_screener.job.Job;
import com.dev.resume_screener.resume.Resume;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RagResumeIndexStateRepository extends JpaRepository<RagResumeIndexState, Long> {
    List<RagResumeIndexState> findByJob(Job job);
    Optional<RagResumeIndexState> findByResume(Resume resume);
    void deleteByResume(Resume resume);
    void deleteByJob(Job job);
    void deleteByJobAndResume_IdNotIn(Job job, Collection<Long> resumeIds);
}
