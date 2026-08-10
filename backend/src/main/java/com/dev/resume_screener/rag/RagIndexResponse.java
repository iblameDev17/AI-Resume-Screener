package com.dev.resume_screener.rag;

public record RagIndexResponse(
        Long jobId,
        String status,
        int resumeCount,
        int indexedChunks,
        int skippedChunks,
        int failedChunks,
        int indexedResumeCount,
        int partialResumeCount,
        int unindexedResumeCount,
        String message) { }
