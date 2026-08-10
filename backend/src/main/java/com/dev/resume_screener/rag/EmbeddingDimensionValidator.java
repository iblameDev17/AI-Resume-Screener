package com.dev.resume_screener.rag;

import com.dev.resume_screener.ai.GeminiProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class EmbeddingDimensionValidator implements ApplicationRunner {
    public static final int SUPPORTED_DIMENSIONS = 768;
    private final GeminiProperties properties;

    public EmbeddingDimensionValidator(GeminiProperties properties) {
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        validate(properties.embeddingDimensions());
    }

    public static void validate(int dimensions) {
        if (dimensions != SUPPORTED_DIMENSIONS) {
            throw new EmbeddingConfigurationException(
                    "GEMINI_EMBEDDING_DIMENSIONS must be 768 for the current pgvector schema. Changing dimensions requires a database migration and full re-index.");
        }
    }
}
