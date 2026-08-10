package com.dev.resume_screener.ai;

public class GeminiTemporaryException extends GeminiApiException {
    public GeminiTemporaryException() {
        super("AI screening is temporarily unavailable.");
    }
}