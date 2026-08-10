package com.dev.resume_screener.rag;

import java.time.LocalDateTime;

public record RetrievedChunk(
        Long id,
        Long jobId,
        Long resumeId,
        Long candidateId,
        int chunkIndex,
        RagSourceType sourceType,
        String content,
        String contentHash,
        String embeddingModel,
        int embeddingDimensions,
        double distance,
        double similarity,
        String candidateName,
        String resumeFileName) {
    public String excerpt(int maxChars) {
        String compact = content == null ? "" : content.replaceAll("\\s+", " ").trim();
        return compact.length() <= maxChars ? compact : compact.substring(0, Math.max(0, maxChars - 3)) + "...";
    }
}
