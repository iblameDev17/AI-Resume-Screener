package com.dev.resume_screener.rag;

import com.dev.resume_screener.ai.GeminiProperties;
import com.dev.resume_screener.exception.ResourceNotFoundException;
import com.dev.resume_screener.job.Job;
import com.dev.resume_screener.job.JobRepository;
import com.dev.resume_screener.resume.Candidate;
import com.dev.resume_screener.resume.CandidateRepository;
import com.dev.resume_screener.resume.Resume;
import com.dev.resume_screener.resume.ResumeRepository;
import com.dev.resume_screener.user.CurrentUserService;
import com.dev.resume_screener.user.User;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class RagIndexPersistenceService {
    private static final Duration STALE_INDEXING_AFTER = Duration.ofMinutes(15);

    private final JobRepository jobRepository;
    private final CandidateRepository candidateRepository;
    private final ResumeRepository resumeRepository;
    private final CurrentUserService currentUserService;
    private final RagIndexStateRepository indexStateRepository;
    private final RagResumeIndexStateRepository resumeStateRepository;
    private final RagChunkJdbcRepository chunkRepository;
    private final GeminiProperties geminiProperties;
    private final RagProperties ragProperties;
    private final RagFingerprintService fingerprintService;

    @Transactional(readOnly = true)
    public JobIndexSnapshot snapshot(Long jobId) {
        Job job = getOwnedJob(jobId);
        return buildSnapshot(job, false);
    }

    @Transactional
    public IndexClaim claim(Long jobId) {
        Job job = getOwnedJob(jobId);
        JobIndexSnapshot snapshot = buildSnapshot(job, true);
        RagIndexState state = indexStateRepository.findByJobForUpdate(job)
                .orElseGet(() -> RagIndexState.builder().job(job).status(RagIndexStatus.NOT_PREPARED).build());
        if (state.getId() != null && state.getStatus() == RagIndexStatus.INDEXING && !isStaleIndexing(state)) {
            return new IndexClaim(false, snapshot, toStatusResponse(snapshot.withStatus(RagIndexStatus.INDEXING, state.getLastErrorCategory(), state.getLastErrorMessageSafe())));
        }
        state.setStatus(RagIndexStatus.INDEXING);
        state.setEmbeddingModel(geminiProperties.embeddingModel());
        state.setEmbeddingDimensions(geminiProperties.embeddingDimensions());
        state.setChunkSize(ragProperties.chunkSize());
        state.setChunkOverlap(ragProperties.chunkOverlap());
        state.setConfigurationHash(configurationHash());
        state.setSourceFormatVersion(RagFingerprintService.SOURCE_FORMAT_VERSION);
        state.setExpectedResumeCount(snapshot.eligibleResumes().size());
        state.setIndexedResumeCount(0);
        state.setPartialResumeCount(0);
        state.setTotalChunkCount((int) chunkRepository.countByJob(job.getId(), geminiProperties.embeddingModel(), geminiProperties.embeddingDimensions(), configurationHash()));
        state.setFailedChunkCount(0);
        state.setLastErrorCategory(null);
        state.setLastErrorMessageSafe(null);
        state.setIndexingStartedAt(LocalDateTime.now());
        indexStateRepository.save(state);
        return new IndexClaim(true, snapshot, toStatusResponse(snapshot.withStatus(RagIndexStatus.INDEXING, null, null)));
    }


    @Transactional(readOnly = true)
    public boolean isCurrentResumeComplete(SourceSnapshot source, int expectedChunkCount) {
        Resume resume = resumeRepository.findById(source.resumeId()).orElse(null);
        if (resume == null) return false;
        RagResumeIndexState state = resumeStateRepository.findByResume(resume).orElse(null);
        if (state == null) return false;
        boolean metadataMatches = state.getStatus() == RagIndexStatus.READY
                && source.sourceHash().equals(state.getSourceHash())
                && source.configurationHash().equals(state.getConfigurationHash())
                && geminiProperties.embeddingModel().equals(state.getEmbeddingModel())
                && geminiProperties.embeddingDimensions() == state.getEmbeddingDimensions()
                && RagFingerprintService.SOURCE_FORMAT_VERSION.equals(state.getSourceFormatVersion())
                && state.getExpectedChunkCount() == expectedChunkCount
                && state.getIndexedChunkCount() == expectedChunkCount;
        return metadataMatches && chunkRepository.countActiveChunksForResume(source.resumeId(), source.sourceHash(), source.configurationHash()) == expectedChunkCount;
    }
    @Transactional
    public PersistResumeResult persistResume(PreparedResume prepared) {
        Job job = jobRepository.findById(prepared.jobId()).orElse(null);
        Resume resume = resumeRepository.findById(prepared.resumeId()).orElse(null);
        if (job == null || resume == null) {
            return PersistResumeResult.skipped("DELETED", "The job or resume was deleted while indexing.");
        }
        Candidate candidate = candidateRepository.findByJobAndResumeId(job, prepared.resumeId()).orElse(null);
        if (candidate == null || !candidate.getId().equals(prepared.candidateId())) {
            return PersistResumeResult.skipped("DELETED", "The candidate was deleted while indexing.");
        }
        String currentSource = RagSourceBuilder.buildSourceText(candidate);
        String currentHash = fingerprintService.sourceHash(currentSource);
        if (!currentHash.equals(prepared.sourceHash())) {
            markResumeState(job, resume, candidate.getId(), currentHash, prepared.configurationHash(), prepared.expectedChunkCount(), 0, RagIndexStatus.STALE, "STALE", "Resume or screening data changed during indexing.");
            return PersistResumeResult.skipped("STALE", "Resume or screening data changed during indexing.");
        }
        chunkRepository.replaceResumeChunks(resume.getId(), prepared.chunks());
        markResumeState(job, resume, candidate.getId(), prepared.sourceHash(), prepared.configurationHash(), prepared.expectedChunkCount(), prepared.chunks().size(), RagIndexStatus.READY, null, null);
        return PersistResumeResult.persisted(prepared.chunks().size());
    }

    @Transactional
    public void markResumeFailure(SourceSnapshot source, int expectedChunks, int indexedChunks, String category, String message) {
        Job job = jobRepository.findById(source.jobId()).orElse(null);
        Resume resume = resumeRepository.findById(source.resumeId()).orElse(null);
        if (job == null || resume == null) return;
        markResumeState(job, resume, source.candidateId(), source.sourceHash(), source.configurationHash(), expectedChunks, indexedChunks,
                indexedChunks > 0 ? RagIndexStatus.PARTIAL : RagIndexStatus.FAILED, category, message);
    }

    @Transactional
    public RagIndexStatusResponse finalizeJob(Long jobId, String errorCategory, String errorMessage) {
        Job job = jobRepository.findById(jobId).orElse(null);
        if (job == null) {
            return new RagIndexStatusResponse(jobId, RagIndexStatus.FAILED.name(), 0, 0, 0, 0, 0, 0, 0, 0,
                    geminiProperties.embeddingModel(), geminiProperties.embeddingDimensions(), configurationHash(), RagFingerprintService.SOURCE_FORMAT_VERSION, false,
                    "The requested job could not be found.");
        }
        JobIndexSnapshot snapshot = buildSnapshot(job, true);
        RagIndexStatus status = calculateStatus(snapshot, errorCategory != null);
        RagIndexState state = indexStateRepository.findByJobForUpdate(job)
                .orElseGet(() -> RagIndexState.builder().job(job).build());
        state.setStatus(status);
        state.setEmbeddingModel(geminiProperties.embeddingModel());
        state.setEmbeddingDimensions(geminiProperties.embeddingDimensions());
        state.setChunkSize(ragProperties.chunkSize());
        state.setChunkOverlap(ragProperties.chunkOverlap());
        state.setConfigurationHash(configurationHash());
        state.setSourceFormatVersion(RagFingerprintService.SOURCE_FORMAT_VERSION);
        state.setExpectedResumeCount(snapshot.eligibleResumes().size());
        state.setIndexedResumeCount(snapshot.readyResumeCount());
        state.setPartialResumeCount(snapshot.partialResumeCount());
        state.setTotalChunkCount((int) snapshot.compatibleChunkCount());
        state.setFailedChunkCount(snapshot.failedChunkCount());
        state.setLastErrorCategory(errorCategory);
        state.setLastErrorMessageSafe(errorMessage);
        state.setIndexingStartedAt(null);
        if (status == RagIndexStatus.READY || status == RagIndexStatus.PARTIAL) {
            state.setLastIndexedAt(LocalDateTime.now());
        }
        indexStateRepository.save(state);
        return toStatusResponse(snapshot.withStatus(status, errorCategory, errorMessage));
    }

    @Transactional
    public void deleteResumeState(Long resumeId) {
        Resume resume = resumeRepository.findById(resumeId).orElse(null);
        if (resume != null) {
            resumeStateRepository.deleteByResume(resume);
        }
        chunkRepository.deleteByResumeId(resumeId);
    }

    @Transactional
    public void deleteJobState(Job job) {
        resumeStateRepository.deleteByJob(job);
        indexStateRepository.deleteByJob(job);
        chunkRepository.deleteByJobId(job.getId());
    }

    public RagIndexStatusResponse toStatusResponse(JobIndexSnapshot snapshot) {
        String message = messageFor(snapshot.status(), snapshot.lastErrorMessageSafe());
        return new RagIndexStatusResponse(
                snapshot.jobId(),
                snapshot.status().name(),
                snapshot.totalResumeCount(),
                snapshot.eligibleResumes().size(),
                snapshot.readyResumeCount(),
                snapshot.partialResumeCount(),
                snapshot.unindexedResumeCount(),
                snapshot.compatibleChunkCount(),
                snapshot.staleChunkCount(),
                snapshot.failedChunkCount(),
                geminiProperties.embeddingModel(),
                geminiProperties.embeddingDimensions(),
                configurationHash(),
                RagFingerprintService.SOURCE_FORMAT_VERSION,
                snapshot.status() == RagIndexStatus.INDEXING,
                message);
    }

    private void markResumeState(Job job, Resume resume, Long candidateId, String sourceHash, String configurationHash, int expectedChunks, int indexedChunks,
                                 RagIndexStatus status, String errorCategory, String errorMessage) {
        RagResumeIndexState state = resumeStateRepository.findByResume(resume).orElseGet(() -> RagResumeIndexState.builder().job(job).resume(resume).build());
        state.setJob(job);
        state.setResume(resume);
        state.setCandidateId(candidateId);
        state.setSourceHash(sourceHash);
        state.setConfigurationHash(configurationHash);
        state.setEmbeddingModel(geminiProperties.embeddingModel());
        state.setEmbeddingDimensions(geminiProperties.embeddingDimensions());
        state.setSourceFormatVersion(RagFingerprintService.SOURCE_FORMAT_VERSION);
        state.setExpectedChunkCount(expectedChunks);
        state.setIndexedChunkCount(indexedChunks);
        state.setStatus(status);
        state.setLastErrorCategory(errorCategory);
        state.setLastErrorMessageSafe(errorMessage);
        if (status == RagIndexStatus.READY) {
            state.setLastIndexedAt(LocalDateTime.now());
        }
        resumeStateRepository.save(state);
    }

    private JobIndexSnapshot buildSnapshot(Job job, boolean cleanupMissingStates) {
        List<Candidate> candidates = candidateRepository.findByJob(job);
        List<SourceSnapshot> eligible = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (candidate.getResume() != null && StringUtils.hasText(candidate.getResume().getExtractedText())) {
                String source = RagSourceBuilder.buildSourceText(candidate);
                String sourceHash = fingerprintService.sourceHash(source);
                eligible.add(new SourceSnapshot(job.getId(), candidate.getResume().getId(), candidate.getId(), RagSourceBuilder.safeName(candidate), candidate.getResume().getFileName(), source, sourceHash, configurationHash()));
            }
        }
        if (cleanupMissingStates && !eligible.isEmpty()) {
            resumeStateRepository.deleteByJobAndResume_IdNotIn(job, eligible.stream().map(SourceSnapshot::resumeId).toList());
        }
        List<RagResumeIndexState> states = resumeStateRepository.findByJob(job);
        Map<Long, RagResumeIndexState> statesByResumeId = states.stream()
                .filter(item -> item.getResume() != null)
                .collect(Collectors.toMap(item -> item.getResume().getId(), Function.identity(), (left, right) -> left));
        int ready = 0;
        int partial = 0;
        int failed = 0;
        int failedResumes = 0;
        int stale = 0;
        for (SourceSnapshot source : eligible) {
            RagResumeIndexState state = statesByResumeId.get(source.resumeId());
            if (state == null) continue;
            boolean compatible = isCompatible(source, state);
            if (!compatible) {
                stale++;
            } else if (state.getStatus() == RagIndexStatus.READY
                    && state.getExpectedChunkCount() > 0
                    && state.getIndexedChunkCount() == state.getExpectedChunkCount()
                    && chunkRepository.countActiveChunksForResume(source.resumeId(), source.sourceHash(), source.configurationHash()) == state.getExpectedChunkCount()) {
                ready++;
            } else if (state.getStatus() == RagIndexStatus.FAILED) {
                failedResumes++;
                failed += Math.max(1, state.getExpectedChunkCount() - state.getIndexedChunkCount());
            } else if (state.getIndexedChunkCount() > 0 || state.getStatus() == RagIndexStatus.PARTIAL) {
                partial++;
            }
        }
        long chunkCount = chunkRepository.countByJob(job.getId(), geminiProperties.embeddingModel(), geminiProperties.embeddingDimensions(), configurationHash());
        long staleChunkCount = chunkRepository.countStaleByJob(job.getId(), configurationHash());
        RagIndexState current = indexStateRepository.findByJob(job).orElse(null);
        RagIndexStatus status = current != null && current.getStatus() == RagIndexStatus.INDEXING && !isStaleIndexing(current)
                ? RagIndexStatus.INDEXING
                : calculateStatus(eligible.size(), ready, partial, failed, stale, chunkCount, staleChunkCount, false);
        return new JobIndexSnapshot(job.getId(), candidates.size(), eligible, ready, partial, Math.max(0, eligible.size() - ready - partial - failedResumes - stale), chunkCount, staleChunkCount, failed, stale, status,
                current == null ? null : current.getLastErrorCategory(), current == null ? null : current.getLastErrorMessageSafe());
    }


    private boolean isCompatible(SourceSnapshot source, RagResumeIndexState state) {
        return source.sourceHash().equals(state.getSourceHash())
                && source.configurationHash().equals(state.getConfigurationHash())
                && geminiProperties.embeddingModel().equals(state.getEmbeddingModel())
                && geminiProperties.embeddingDimensions() == state.getEmbeddingDimensions()
                && RagFingerprintService.SOURCE_FORMAT_VERSION.equals(state.getSourceFormatVersion());
    }

    private RagIndexStatus calculateStatus(JobIndexSnapshot snapshot, boolean latestFailure) {
        return calculateStatus(snapshot.eligibleResumes().size(), snapshot.readyResumeCount(), snapshot.partialResumeCount(), snapshot.failedChunkCount(),
                snapshot.staleResumeCount(), snapshot.compatibleChunkCount(), snapshot.staleChunkCount(), latestFailure);
    }

    private RagIndexStatus calculateStatus(int eligible, int ready, int partial, int failed, int stale, long chunks, long staleChunks, boolean latestFailure) {
        if (eligible == 0) return RagIndexStatus.EMPTY;
        if (stale > 0 || staleChunks > 0) return RagIndexStatus.STALE;
        if (ready == eligible && failed == 0) return RagIndexStatus.READY;
        if (chunks == 0 && latestFailure) return RagIndexStatus.FAILED;
        if (chunks == 0) return RagIndexStatus.NOT_PREPARED;
        if (ready > 0 || partial > 0 || failed > 0) return RagIndexStatus.PARTIAL;
        return RagIndexStatus.NOT_PREPARED;
    }

    private String messageFor(RagIndexStatus status, String errorMessage) {
        return switch (status) {
            case EMPTY -> "Upload resumes before preparing candidate knowledge.";
            case NOT_PREPARED -> "Candidate knowledge is not ready yet.";
            case INDEXING -> "Candidate knowledge is being prepared.";
            case READY -> "Candidate knowledge is ready.";
            case PARTIAL -> errorMessage != null ? errorMessage : "Candidate knowledge is partially ready. Some resumes need attention.";
            case STALE -> "Candidate knowledge is stale. Refresh it before asking new questions.";
            case FAILED -> errorMessage != null ? errorMessage : "Candidate knowledge could not be prepared.";
        };
    }

    private boolean isStaleIndexing(RagIndexState state) {
        return state.getIndexingStartedAt() == null || state.getIndexingStartedAt().isBefore(LocalDateTime.now().minus(STALE_INDEXING_AFTER));
    }

    private Job getOwnedJob(Long jobId) {
        User currentUser = currentUserService.getCurrentUser();
        return jobRepository.findByIdAndCreatedBy(jobId, currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("The requested job could not be found."));
    }

    public String configurationHash() {
        return fingerprintService.configurationHash(geminiProperties.embeddingModel(), geminiProperties.embeddingDimensions(), ragProperties.chunkSize(), ragProperties.chunkOverlap());
    }

    public record SourceSnapshot(Long jobId, Long resumeId, Long candidateId, String candidateName, String resumeFileName, String sourceText, String sourceHash, String configurationHash) { }
    public record JobIndexSnapshot(Long jobId, int totalResumeCount, List<SourceSnapshot> eligibleResumes, int readyResumeCount, int partialResumeCount,
                                   int unindexedResumeCount, long compatibleChunkCount, long staleChunkCount, int failedChunkCount,
                                   int staleResumeCount, RagIndexStatus status, String lastErrorCategory, String lastErrorMessageSafe) {
        JobIndexSnapshot withStatus(RagIndexStatus status, String category, String message) {
            return new JobIndexSnapshot(jobId, totalResumeCount, eligibleResumes, readyResumeCount, partialResumeCount, unindexedResumeCount,
                    compatibleChunkCount, staleChunkCount, failedChunkCount, staleResumeCount, status, category, message);
        }
    }
    public record IndexClaim(boolean acquired, JobIndexSnapshot snapshot, RagIndexStatusResponse response) { }
    public record PreparedResume(Long jobId, Long resumeId, Long candidateId, String sourceHash, String configurationHash, int expectedChunkCount, List<RagChunkJdbcRepository.PreparedChunk> chunks) { }
    public record PersistResumeResult(boolean persisted, int chunks, String category, String message) {
        static PersistResumeResult persisted(int chunks) { return new PersistResumeResult(true, chunks, null, null); }
        static PersistResumeResult skipped(String category, String message) { return new PersistResumeResult(false, 0, category, message); }
    }
}




