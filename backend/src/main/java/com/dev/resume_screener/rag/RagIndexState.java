package com.dev.resume_screener.rag;

import com.dev.resume_screener.job.Job;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "rag_index_states")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RagIndexState {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false, unique = true)
    private Job job;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RagIndexStatus status;

    @Column(name = "embedding_model", length = 120)
    private String embeddingModel;

    @Column(name = "embedding_dimensions")
    private Integer embeddingDimensions;

    @Column(name = "chunk_size")
    private Integer chunkSize;

    @Column(name = "chunk_overlap")
    private Integer chunkOverlap;

    @Column(name = "configuration_hash", length = 64)
    private String configurationHash;

    @Column(name = "source_format_version", length = 40)
    private String sourceFormatVersion;

    @Column(name = "expected_resume_count", nullable = false)
    private int expectedResumeCount;

    @Column(name = "indexed_resume_count", nullable = false)
    private int indexedResumeCount;

    @Column(name = "partial_resume_count", nullable = false)
    private int partialResumeCount;

    @Column(name = "total_chunk_count", nullable = false)
    private int totalChunkCount;

    @Column(name = "failed_chunk_count", nullable = false)
    private int failedChunkCount;

    @Column(name = "last_error_category", length = 80)
    private String lastErrorCategory;

    @Column(name = "last_error_message_safe", length = 255)
    private String lastErrorMessageSafe;

    @Column(name = "indexing_started_at")
    private LocalDateTime indexingStartedAt;

    @Column(name = "last_indexed_at")
    private LocalDateTime lastIndexedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    @PrePersist
    @PreUpdate
    void touch() {
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        } else {
            updatedAt = LocalDateTime.now();
        }
    }
}
