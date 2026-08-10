package com.dev.resume_screener.ai;

public class GeminiConfigurationException extends GeminiApiException {
    public GeminiConfigurationException() {
        super("AI screening is not configured.");
    }
}