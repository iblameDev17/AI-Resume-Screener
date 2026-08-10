package com.dev.resume_screener.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dev.resume_screener.ai.GeminiProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RagIndexingServiceTest {
    @Mock
    private TextChunkingService chunkingService;
    @Mock
    private GeminiEmbeddingClient embeddingClient;
    @Mock
    private RagIndexPersistenceService persistenceService;

    @Test
    void skipsAlreadyCompleteCompatibleResumeBeforeEmbedding() {
        RagIndexingService service = service(0);
        RagIndexPersistenceService.SourceSnapshot source = source(10L);
        TextChunkingService.TextChunk chunk = new TextChunkingService.TextChunk(0, "Java", "hash");
        when(persistenceService.claim(1L)).thenReturn(new RagIndexPersistenceService.IndexClaim(true, snapshot(source), indexingStatus()));
        when(chunkingService.chunk(source.sourceText())).thenReturn(List.of(chunk));
        when(persistenceService.isCurrentResumeComplete(source, 1)).thenReturn(true);
        when(persistenceService.finalizeJob(1L, null, null)).thenReturn(readyStatus());

        RagIndexResponse response = service.prepare(1L);

        assertThat(response.status()).isEqualTo("READY");
        assertThat(response.skippedChunks()).isEqualTo(1);
        verify(embeddingClient, never()).embedDocument(any());
        verify(persistenceService, never()).persistResume(any());
    }

    @Test
    void quotaStopsLaterEmbeddingAndFinalizesPartial() {
        RagIndexingService service = service(0);
        RagIndexPersistenceService.SourceSnapshot first = source(10L);
        RagIndexPersistenceService.SourceSnapshot second = source(11L);
        TextChunkingService.TextChunk firstChunk = new TextChunkingService.TextChunk(0, "Java", "hash-1");
        TextChunkingService.TextChunk secondChunk = new TextChunkingService.TextChunk(0, "Python", "hash-2");
        when(persistenceService.claim(1L)).thenReturn(new RagIndexPersistenceService.IndexClaim(true, snapshot(first, second), indexingStatus()));
        when(chunkingService.chunk(first.sourceText())).thenReturn(List.of(firstChunk));
        when(chunkingService.chunk(second.sourceText())).thenReturn(List.of(secondChunk));
        when(embeddingClient.embedDocument("Java")).thenReturn(vector());
        when(embeddingClient.embedDocument("Python")).thenThrow(new EmbeddingRateLimitException());
        when(persistenceService.persistResume(any())).thenReturn(RagIndexPersistenceService.PersistResumeResult.persisted(1));
        when(persistenceService.finalizeJob(eq(1L), eq("RATE_LIMIT"), any())).thenReturn(partialStatus());

        RagIndexResponse response = service.prepare(1L);

        assertThat(response.status()).isEqualTo("PARTIAL");
        assertThat(response.indexedChunks()).isEqualTo(1);
        assertThat(response.failedChunks()).isEqualTo(1);
        verify(persistenceService).markResumeFailure(eq(second), eq(1), eq(0), eq("RATE_LIMIT"), any());
    }

    private RagIndexingService service(long delay) {
        return new RagIndexingService(chunkingService, embeddingClient, persistenceService,
                new GeminiProperties("key", "gen", "gemini-embedding-2", 768, "http://localhost", 0, delay, 0, 5));
    }

    private RagIndexPersistenceService.JobIndexSnapshot snapshot(RagIndexPersistenceService.SourceSnapshot... sources) {
        return new RagIndexPersistenceService.JobIndexSnapshot(1L, sources.length, List.of(sources), 0, 0, sources.length, 0, 0, 0, 0, RagIndexStatus.INDEXING, null, null);
    }

    private RagIndexPersistenceService.SourceSnapshot source(Long resumeId) {
        return new RagIndexPersistenceService.SourceSnapshot(1L, resumeId, resumeId + 100, "Candidate " + resumeId, "resume.pdf", resumeId == 10 ? "Java" : "Python", "source-" + resumeId, "config");
    }

    private RagIndexStatusResponse indexingStatus() {
        return new RagIndexStatusResponse(1L, "INDEXING", 1, 1, 0, 0, 1, 0, 0, 0, "gemini-embedding-2", 768, "config", RagFingerprintService.SOURCE_FORMAT_VERSION, true, "Indexing");
    }

    private RagIndexStatusResponse readyStatus() {
        return new RagIndexStatusResponse(1L, "READY", 1, 1, 1, 0, 0, 1, 0, 0, "gemini-embedding-2", 768, "config", RagFingerprintService.SOURCE_FORMAT_VERSION, false, "Ready");
    }

    private RagIndexStatusResponse partialStatus() {
        return new RagIndexStatusResponse(1L, "PARTIAL", 2, 2, 1, 0, 1, 1, 0, 1, "gemini-embedding-2", 768, "config", RagFingerprintService.SOURCE_FORMAT_VERSION, false, "Partial");
    }

    private float[] vector() {
        return new float[768];
    }
}
