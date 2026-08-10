package com.dev.resume_screener.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "gemini")
public record GeminiProperties(
        String apiKey,
        String model,
        String embeddingModel,
        int embeddingDimensions,
        String baseUrl,
        long requestDelayMs,
        long embeddingRequestDelayMs,
        int maxRetries,
        long timeoutSeconds) {
    @ConstructorBinding
    public GeminiProperties {
    }

    public GeminiProperties(String apiKey, String model, String baseUrl, long requestDelayMs, int maxRetries, long timeoutSeconds) {
        this(apiKey, model, "gemini-embedding-2", 768, baseUrl, requestDelayMs, 500, maxRetries, timeoutSeconds);
    }

    public GeminiProperties(String apiKey, String model, String embeddingModel, int embeddingDimensions, String baseUrl, long requestDelayMs, int maxRetries, long timeoutSeconds) {
        this(apiKey, model, embeddingModel, embeddingDimensions, baseUrl, requestDelayMs, 500, maxRetries, timeoutSeconds);
    }
}
