package com.dev.resume_screener.rag;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.dev.resume_screener.ai.GeminiProperties;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

class PgvectorSchemaInitializerTest {
    @Test
    void skipsNonPostgresDatabases() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        RagChunkJdbcRepository repository = mock(RagChunkJdbcRepository.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        org.mockito.Mockito.when(jdbcTemplate.execute(org.mockito.ArgumentMatchers.<ConnectionCallback<String>>any()))
                .thenAnswer(invocation -> invocation.<ConnectionCallback<String>>getArgument(0).doInConnection(connection));
        org.mockito.Mockito.when(connection.getMetaData()).thenReturn(metadata);
        org.mockito.Mockito.when(metadata.getDatabaseProductName()).thenReturn("H2");

        PgvectorSchemaInitializer initializer = new PgvectorSchemaInitializer(jdbcTemplate, repository, new GeminiProperties("key", "gen", "embed", 768, "http://localhost", 0, 0, 5));

        initializer.run(mock(ApplicationArguments.class));

        verify(repository, never()).initializePostgresSchema(org.mockito.ArgumentMatchers.anyInt());
    }
}
