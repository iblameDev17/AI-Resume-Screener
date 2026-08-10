package com.dev.resume_screener.rag;

import java.time.LocalDateTime;

public record ChatSessionResponse(Long id, Long jobId, String title, LocalDateTime createdAt, LocalDateTime updatedAt) { }
