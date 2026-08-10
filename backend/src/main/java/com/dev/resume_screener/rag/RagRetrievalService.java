package com.dev.resume_screener.rag;

import com.dev.resume_screener.ai.GeminiProperties;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RagRetrievalService {
    private final GeminiEmbeddingClient embeddingClient;
    private final RagChunkJdbcRepository chunkRepository;
    private final GeminiProperties geminiProperties;
    private final RagProperties ragProperties;
    private final RagIndexPersistenceService indexPersistenceService;

    public List<RetrievedChunk> retrieve(Long jobId, String question) {
        float[] queryVector = embeddingClient.embedQuery(question);
        List<RetrievedChunk> raw = chunkRepository.search(
                jobId,
                geminiProperties.embeddingModel(),
                geminiProperties.embeddingDimensions(),
                indexPersistenceService.configurationHash(),
                queryVector,
                ragProperties.retrievalLimit() * 4);
        List<RetrievedChunk> result = new ArrayList<>();
        Map<Long, Integer> perCandidate = new HashMap<>();
        Set<String> seenContent = new HashSet<>();
        for (RetrievedChunk chunk : raw) {
            if (chunk.similarity() < ragProperties.similarityThreshold()) continue;
            Long candidateId = chunk.candidateId();
            int count = perCandidate.getOrDefault(candidateId, 0);
            if (count >= 2) continue;
            if (!seenContent.add(chunk.contentHash())) continue;
            result.add(chunk);
            perCandidate.put(candidateId, count + 1);
            if (result.size() >= ragProperties.retrievalLimit()) break;
        }
        return result;
    }
}
