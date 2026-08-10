package com.dev.resume_screener.rag;

import java.time.LocalDateTime;
import java.util.List;

public record RagSourceResponse(
        Long chunkId,
        Long candidateId,
        Long resumeId,
        String candidateName,
        String resumeFileName,
        String sourceType,
        String excerpt) { }
