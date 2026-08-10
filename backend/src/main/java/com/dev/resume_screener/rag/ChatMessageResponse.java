package com.dev.resume_screener.rag;

import java.time.LocalDateTime;
import java.util.List;

public record ChatMessageResponse(
        Long id,
        String role,
        String content,
        List<RagSourceResponse> sources,
        LocalDateTime createdAt) { }
