package com.dev.resume_screener.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dev.resume_screener.ai.GeminiProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RagRetrievalServiceTest {
    @Mock
    private GeminiEmbeddingClient embeddingClient;
    @Mock
    private RagChunkJdbcRepository chunkRepository;
    @Mock
    private RagIndexPersistenceService indexPersistenceService;

    @Test
    void restrictsSearchByJobModelDimensionConfigurationAndAppliesThresholdAndDiversity() {
        RagRetrievalService service = new RagRetrievalService(
                embeddingClient,
                chunkRepository,
                new GeminiProperties("key", "gen", "gemini-embedding-2", 768, "http://localhost", 0, 0, 5),
                new RagProperties(1200, 200, 3, 0.5, 14000, 10),
                indexPersistenceService);
        float[] queryVector = vector768();
        when(indexPersistenceService.configurationHash()).thenReturn("config-hash");
        when(embeddingClient.embedQuery("Spring Boot?")).thenReturn(queryVector);
        when(chunkRepository.search(eq(42L), eq("gemini-embedding-2"), eq(768), eq("config-hash"), eq(queryVector), eq(12))).thenReturn(List.of(
                chunk(1L, 10L, "hash-1", 0.1),
                chunk(2L, 10L, "hash-2", 0.2),
                chunk(3L, 10L, "hash-3", 0.3),
                chunk(4L, 11L, "hash-4", 0.4),
                chunk(5L, 12L, "hash-5", 0.8)));

        List<RetrievedChunk> result = service.retrieve(42L, "Spring Boot?");

        assertThat(result).extracting(RetrievedChunk::id).containsExactly(1L, 2L, 4L);
        verify(chunkRepository).search(eq(42L), eq("gemini-embedding-2"), eq(768), eq("config-hash"), any(float[].class), eq(12));
    }

    private RetrievedChunk chunk(Long id, Long candidateId, String hash, double distance) {
        return new RetrievedChunk(id, 42L, candidateId + 100, candidateId, 0, RagSourceType.RESUME, "content " + id, hash, "gemini-embedding-2", 768, distance, 1 - distance, "Candidate", "resume.pdf");
    }

    private float[] vector768() {
        float[] vector = new float[768];
        vector[0] = 0.1f;
        vector[1] = 0.2f;
        vector[2] = 0.3f;
        return vector;
    }
}
