package com.dev.resume_screener.rag;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rag")
public record RagProperties(
        int chunkSize,
        int chunkOverlap,
        int retrievalLimit,
        double similarityThreshold,
        int maxContextChars,
        int maxHistoryMessages) {
    public RagProperties {
        if (chunkSize <= 0) {
            throw new IllegalArgumentException("RAG chunk size must be positive.");
        }
        if (chunkOverlap < 0) {
            throw new IllegalArgumentException("RAG chunk overlap must be zero or positive.");
        }
        if (chunkOverlap >= chunkSize) {
            throw new IllegalArgumentException("RAG chunk overlap must be smaller than chunk size.");
        }
        if (retrievalLimit <= 0) {
            throw new IllegalArgumentException("RAG retrieval limit must be positive.");
        }
        if (similarityThreshold < 0 || similarityThreshold > 1) {
            throw new IllegalArgumentException("RAG similarity threshold must be between 0 and 1.");
        }
        if (maxContextChars <= 0) {
            throw new IllegalArgumentException("RAG max context chars must be positive.");
        }
        if (maxHistoryMessages <= 0) {
            throw new IllegalArgumentException("RAG max history messages must be positive.");
        }
    }
}
