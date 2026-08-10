package com.dev.resume_screener.rag;

public record ChatQuestionResponse(Long sessionId, ChatMessageResponse userMessage, ChatMessageResponse assistantMessage) { }
