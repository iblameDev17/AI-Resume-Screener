package com.dev.resume_screener.rag;

import com.dev.resume_screener.ai.GeminiProperties;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class RagIndexingService {
    private final TextChunkingService chunkingService;
    private final GeminiEmbeddingClient embeddingClient;
    private final RagIndexPersistenceService persistenceService;
    private final GeminiProperties geminiProperties;

    public RagIndexStatusResponse status(Long jobId) {
        return persistenceService.toStatusResponse(persistenceService.snapshot(jobId));
    }

    public RagIndexResponse prepare(Long jobId) {
        EmbeddingDimensionValidator.validate(geminiProperties.embeddingDimensions());
        RagIndexPersistenceService.IndexClaim claim = persistenceService.claim(jobId);
        if (!claim.acquired()) {
            return toIndexResponse(claim.response(), 0, 0, 0, claim.response().message());
        }
        if (claim.snapshot().eligibleResumes().isEmpty()) {
            RagIndexStatusResponse status = persistenceService.finalizeJob(jobId, null, null);
            return toIndexResponse(status, 0, 0, 0, status.message());
        }

        int indexedChunks = 0;
        int skippedChunks = 0;
        int failedChunks = 0;
        String lastCategory = null;
        String lastMessage = null;
        for (RagIndexPersistenceService.SourceSnapshot source : claim.snapshot().eligibleResumes()) {
            if (!StringUtils.hasText(source.sourceText())) {
                failedChunks++;
                lastCategory = "EMPTY_SOURCE";
                lastMessage = "A resume had no usable text for candidate knowledge.";
                persistenceService.markResumeFailure(source, 0, 0, lastCategory, lastMessage);
                continue;
            }
            List<TextChunkingService.TextChunk> chunks = chunkingService.chunk(source.sourceText());
            if (persistenceService.isCurrentResumeComplete(source, chunks.size())) {
                skippedChunks += chunks.size();
                continue;
            }
            List<RagChunkJdbcRepository.PreparedChunk> preparedChunks = new ArrayList<>();
            int embeddedForResume = 0;
            try {
                for (TextChunkingService.TextChunk chunk : chunks) {
                    delayBetweenEmbeddingCalls(indexedChunks + skippedChunks + failedChunks + embeddedForResume);
                    float[] embedding = embeddingClient.embedDocument(chunk.content());
                    preparedChunks.add(new RagChunkJdbcRepository.PreparedChunk(new RagChunkJdbcRepository.ChunkRecord(
                            source.jobId(),
                            source.resumeId(),
                            source.candidateId(),
                            chunk.chunkIndex(),
                            RagSourceType.RESUME,
                            chunk.content(),
                            chunk.contentHash(),
                            source.sourceHash(),
                            source.configurationHash(),
                            RagFingerprintService.SOURCE_FORMAT_VERSION,
                            geminiProperties.embeddingModel(),
                            geminiProperties.embeddingDimensions(),
                            source.candidateName(),
                            source.resumeFileName()), embedding));
                    embeddedForResume++;
                }
                RagIndexPersistenceService.PersistResumeResult result = persistenceService.persistResume(new RagIndexPersistenceService.PreparedResume(
                        source.jobId(), source.resumeId(), source.candidateId(), source.sourceHash(), source.configurationHash(), chunks.size(), preparedChunks));
                if (result.persisted()) {
                    indexedChunks += result.chunks();
                } else {
                    skippedChunks += chunks.size();
                    lastCategory = result.category();
                    lastMessage = result.message();
                }
            } catch (EmbeddingRateLimitException exception) {
                failedChunks += Math.max(1, chunks.size() - embeddedForResume);
                lastCategory = "RATE_LIMIT";
                lastMessage = exception.getMessage();
                persistenceService.markResumeFailure(source, chunks.size(), embeddedForResume, lastCategory, lastMessage);
                RagIndexStatusResponse status = persistenceService.finalizeJob(jobId, lastCategory, lastMessage);
                return toIndexResponse(status, indexedChunks, skippedChunks, failedChunks, lastMessage);
            } catch (RagException exception) {
                failedChunks += Math.max(1, chunks.size() - embeddedForResume);
                lastCategory = exception.getClass().getSimpleName();
                lastMessage = safeMessage(exception.getMessage());
                persistenceService.markResumeFailure(source, chunks.size(), embeddedForResume, lastCategory, lastMessage);
            }
        }
        RagIndexStatusResponse status = persistenceService.finalizeJob(jobId, lastCategory, lastMessage);
        return toIndexResponse(status, indexedChunks, skippedChunks, failedChunks, status.message());
    }

    public void deleteResumeChunks(Long resumeId) {
        persistenceService.deleteResumeState(resumeId);
    }

    public void deleteJobState(com.dev.resume_screener.job.Job job) {
        persistenceService.deleteJobState(job);
    }

    public void deleteJobChunks(Long jobId) {
        // Kept for older callers; job lifecycle cleanup should use deleteJobState(Job).
    }

    private void delayBetweenEmbeddingCalls(int priorAttempts) {
        if (priorAttempts <= 0 || geminiProperties.embeddingRequestDelayMs() <= 0) return;
        try {
            Thread.sleep(geminiProperties.embeddingRequestDelayMs());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new RagException("Embedding preparation was interrupted.", exception);
        }
    }

    private RagIndexResponse toIndexResponse(RagIndexStatusResponse status, int indexedChunks, int skippedChunks, int failedChunks, String message) {
        return new RagIndexResponse(
                status.jobId(),
                status.status(),
                status.eligibleResumeCount(),
                indexedChunks,
                skippedChunks,
                failedChunks,
                status.indexedResumeCount(),
                status.partialResumeCount(),
                status.unindexedResumeCount(),
                StringUtils.hasText(message) ? message : status.message());
    }

    private String safeMessage(String message) {
        if (!StringUtils.hasText(message)) return "Some resumes could not be prepared. You can retry.";
        return message.length() <= 220 ? message : message.substring(0, 220);
    }
}


