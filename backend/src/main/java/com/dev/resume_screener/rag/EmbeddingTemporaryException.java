package com.dev.resume_screener.rag;

public class EmbeddingTemporaryException extends RagException {
    public EmbeddingTemporaryException() { super("Candidate knowledge could not be prepared right now."); }
}
