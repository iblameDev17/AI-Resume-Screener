package com.dev.resume_screener.rag;

public class EmbeddingBadRequestException extends RagException {
    public EmbeddingBadRequestException() { super("The embedding request was rejected."); }
}
