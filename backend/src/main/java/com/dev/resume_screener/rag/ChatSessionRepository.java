package com.dev.resume_screener.rag;

import com.dev.resume_screener.job.Job;
import com.dev.resume_screener.user.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {
    List<ChatSession> findByJobAndCreatedByOrderByUpdatedAtDesc(Job job, User createdBy);
    Optional<ChatSession> findByIdAndJobAndCreatedBy(Long id, Job job, User createdBy);
    void deleteAllByJob(Job job);
}
