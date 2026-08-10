package com.dev.resume_screener.ai;

public class GeminiBadRequestException extends GeminiApiException {
    public GeminiBadRequestException() {
        super("The AI screening request could not be processed.");
    }
}