package com.dev.resume_screener.rag;

import com.dev.resume_screener.job.Job;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface RagIndexStateRepository extends JpaRepository<RagIndexState, Long> {
    Optional<RagIndexState> findByJob(Job job);
    void deleteByJob(Job job);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select state from RagIndexState state where state.job = :job")
    Optional<RagIndexState> findByJobForUpdate(@Param("job") Job job);
}
