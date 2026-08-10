package com.dev.resume_screener.rag;

import java.util.List;

public record ChatSessionDetailResponse(ChatSessionResponse session, List<ChatMessageResponse> messages) { }
