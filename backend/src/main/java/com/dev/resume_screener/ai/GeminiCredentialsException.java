package com.dev.resume_screener.ai;

public class GeminiCredentialsException extends GeminiApiException {
    public GeminiCredentialsException() {
        super("AI screening credentials are invalid or do not have access.");
    }
}