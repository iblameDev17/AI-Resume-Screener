package com.dev.resume_screener.rag;

public class EmbeddingConfigurationException extends RagException {
    public EmbeddingConfigurationException() {
        this("Candidate knowledge cannot be prepared because the embedding API key is not configured.");
    }

    public EmbeddingConfigurationException(String message) {
        super(message);
    }
}
