package com.dev.resume_screener.rag;

import com.dev.resume_screener.ai.GeminiProperties;
import java.sql.DatabaseMetaData;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PgvectorSchemaInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(PgvectorSchemaInitializer.class);
    private final JdbcTemplate jdbcTemplate;
    private final RagChunkJdbcRepository chunkRepository;
    private final GeminiProperties geminiProperties;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        String product = jdbcTemplate.execute((ConnectionCallback<String>) connection -> {
            DatabaseMetaData metadata = connection.getMetaData();
            return metadata.getDatabaseProductName();
        });
        if (!"PostgreSQL".equalsIgnoreCase(product)) {
            log.info("Skipping pgvector schema initialization for {}.", product);
            return;
        }
        chunkRepository.initializePostgresSchema(geminiProperties.embeddingDimensions());
        log.info("pgvector schema initialized for embedding dimension {}.", geminiProperties.embeddingDimensions());
    }
}

