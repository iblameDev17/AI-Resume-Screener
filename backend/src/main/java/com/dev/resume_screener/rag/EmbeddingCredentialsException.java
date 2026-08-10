package com.dev.resume_screener.rag;

public class EmbeddingCredentialsException extends RagException {
    public EmbeddingCredentialsException() { super("The embedding credentials were rejected."); }
}
