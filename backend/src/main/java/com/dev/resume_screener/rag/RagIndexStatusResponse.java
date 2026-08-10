package com.dev.resume_screener.rag;

public record RagIndexStatusResponse(
        Long jobId,
        String status,
        int totalResumeCount,
        int eligibleResumeCount,
        int indexedResumeCount,
        int partialResumeCount,
        int unindexedResumeCount,
        long chunkCount,
        long staleChunkCount,
        int failedChunkCount,
        String embeddingModel,
        int embeddingDimensions,
        String configurationHash,
        String sourceFormatVersion,
        boolean indexing,
        String message) { }
