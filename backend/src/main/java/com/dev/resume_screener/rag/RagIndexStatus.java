package com.dev.resume_screener.rag;

public enum RagIndexStatus {
    EMPTY,
    NOT_PREPARED,
    INDEXING,
    READY,
    PARTIAL,
    STALE,
    FAILED
}
