package com.dev.resume_screener.ai;

public class GeminiInvalidModelException extends GeminiApiException {
    public GeminiInvalidModelException() {
        super("The configured AI model is unavailable.");
    }
}