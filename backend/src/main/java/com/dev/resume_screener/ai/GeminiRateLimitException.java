package com.dev.resume_screener.ai;

public class GeminiRateLimitException extends GeminiApiException {
    public GeminiRateLimitException() {
        super("The AI screening limit has been reached. Completed results were saved.");
    }
}