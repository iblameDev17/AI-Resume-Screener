package com.dev.resume_screener.rag;

public class EmbeddingInvalidModelException extends RagException {
    public EmbeddingInvalidModelException() { super("The configured embedding model is unavailable."); }
}
