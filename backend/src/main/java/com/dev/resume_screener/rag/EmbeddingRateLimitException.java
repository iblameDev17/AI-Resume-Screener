package com.dev.resume_screener.rag;

public class EmbeddingRateLimitException extends RagException {
    public EmbeddingRateLimitException() { super("AI service limits were reached. Existing prepared data was preserved."); }
}
