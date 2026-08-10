package com.dev.resume_screener.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Testcontainers(disabledWithoutDocker = true)
class RagChunkJdbcRepositoryIntegrationTest {
    private static final DockerImageName PGVECTOR_IMAGE = DockerImageName.parse("pgvector/pgvector:pg16")
            .asCompatibleSubstituteFor("postgres");

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(PGVECTOR_IMAGE);

    @Test
    void initializesSchemaAndSearchesOnlyCompatibleActiveRows() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource());
        createParents(jdbcTemplate);
        RagChunkJdbcRepository repository = new RagChunkJdbcRepository(jdbcTemplate);

        repository.initializePostgresSchema(768);
        repository.initializePostgresSchema(768);

        assertThat(jdbcTemplate.queryForObject("select extversion is not null from pg_extension where extname = 'vector'", Boolean.class)).isTrue();
        assertThat(jdbcTemplate.queryForObject("select format_type(a.atttypid, a.atttypmod) from pg_attribute a join pg_class c on c.oid = a.attrelid where c.relname = 'resume_chunks' and a.attname = 'embedding'", String.class))
                .isEqualTo("vector(768)");
        assertThat(jdbcTemplate.queryForObject("select count(*) from pg_indexes where tablename = 'resume_chunks' and indexdef like '%vector_cosine_ops%'", Integer.class))
                .isGreaterThan(0);

        repository.insertChunk(record(1L, 10L, 100L, 0, "config-a", "gemini-embedding-2"), vector(0.9f));
        repository.insertChunk(record(1L, 11L, 101L, 0, "config-a", "gemini-embedding-2"), vector(0.2f));
        repository.insertChunk(record(2L, 20L, 200L, 0, "config-a", "gemini-embedding-2"), vector(0.99f));
        repository.insertChunk(record(1L, 12L, 102L, 0, "config-b", "gemini-embedding-2"), vector(0.99f));
        repository.insertChunk(record(1L, 13L, 103L, 0, "config-a", "other-model"), vector(0.99f));
        repository.insertChunk(record(1L, 14L, 104L, 0, "config-a", "gemini-embedding-2"), vector(0.95f));
        jdbcTemplate.update("update resume_chunks set active = false where resume_id = 14");

        List<RetrievedChunk> results = repository.search(1L, "gemini-embedding-2", 768, "config-a", vector(1.0f), 10);

        assertThat(results).extracting(RetrievedChunk::resumeId).containsExactly(10L, 11L);
        assertThat(repository.countByJob(1L, "gemini-embedding-2", 768, "config-a")).isEqualTo(2);
        assertThat(repository.countStaleByJob(1L, "config-a")).isEqualTo(1);
        assertThat(repository.countActiveChunksForResume(10L, "source-10", "config-a")).isEqualTo(1);

        repository.deleteByResumeId(10L);
        assertThat(repository.search(1L, "gemini-embedding-2", 768, "config-a", vector(1.0f), 10))
                .extracting(RetrievedChunk::resumeId)
                .containsExactly(11L);
        repository.deleteByJobId(1L);
        assertThat(repository.countByJob(1L, "gemini-embedding-2", 768, "config-a")).isZero();
    }

    private DataSource dataSource() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUsername(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        return dataSource;
    }

    private void createParents(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.execute("create table if not exists jobs (id bigint primary key)");
        jdbcTemplate.execute("create table if not exists resumes (id bigint primary key)");
        jdbcTemplate.execute("create table if not exists candidates (id bigint primary key)");
        for (long id : List.of(1L, 2L)) jdbcTemplate.update("insert into jobs(id) values (?) on conflict do nothing", id);
        for (long id : List.of(10L, 11L, 12L, 13L, 14L, 20L)) jdbcTemplate.update("insert into resumes(id) values (?) on conflict do nothing", id);
        for (long id : List.of(100L, 101L, 102L, 103L, 104L, 200L)) jdbcTemplate.update("insert into candidates(id) values (?) on conflict do nothing", id);
    }

    private RagChunkJdbcRepository.ChunkRecord record(Long jobId, Long resumeId, Long candidateId, int chunkIndex, String configurationHash, String model) {
        return new RagChunkJdbcRepository.ChunkRecord(
                jobId,
                resumeId,
                candidateId,
                chunkIndex,
                RagSourceType.RESUME,
                "content " + resumeId,
                "hash-" + resumeId,
                "source-" + resumeId,
                configurationHash,
                RagFingerprintService.SOURCE_FORMAT_VERSION,
                model,
                768,
                "Candidate " + resumeId,
                "resume-" + resumeId + ".pdf");
    }

    private float[] vector(float first) {
        float[] vector = new float[768];
        vector[0] = first;
        return vector;
    }
}
