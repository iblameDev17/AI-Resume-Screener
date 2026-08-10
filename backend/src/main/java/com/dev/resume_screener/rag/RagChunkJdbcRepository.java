package com.dev.resume_screener.rag;

import com.pgvector.PGvector;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RagChunkJdbcRepository {
    private final JdbcTemplate jdbcTemplate;

    public boolean tableExists() {
        try {
            Boolean exists = jdbcTemplate.queryForObject(
                    "select exists (select 1 from information_schema.tables where table_name = 'resume_chunks')",
                    Boolean.class);
            return Boolean.TRUE.equals(exists);
        } catch (DataAccessException exception) {
            return false;
        }
    }

    public long countByJob(Long jobId, String model, int dimensions, String configurationHash) {
        if (!tableExists()) return 0;
        Long count = jdbcTemplate.queryForObject(
                """
                        select count(*) from resume_chunks
                        where job_id = ? and embedding_model = ? and embedding_dimensions = ?
                          and configuration_hash = ? and active = true
                        """,
                Long.class,
                jobId,
                model,
                dimensions,
                configurationHash);
        return count == null ? 0 : count;
    }

    public long countStaleByJob(Long jobId, String configurationHash) {
        if (!tableExists()) return 0;
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from resume_chunks where job_id = ? and active = true and configuration_hash <> ?",
                Long.class,
                jobId,
                configurationHash);
        return count == null ? 0 : count;
    }

    public int countActiveChunksForResume(Long resumeId, String sourceHash, String configurationHash) {
        if (!tableExists()) return 0;
        Integer count = jdbcTemplate.queryForObject(
                """
                        select count(*) from resume_chunks
                        where resume_id = ? and source_hash = ? and configuration_hash = ? and active = true
                        """,
                Integer.class,
                resumeId,
                sourceHash,
                configurationHash);
        return count == null ? 0 : count;
    }

    public void deactivateByResumeId(Long resumeId) {
        if (!tableExists()) return;
        jdbcTemplate.update("update resume_chunks set active = false, updated_at = ? where resume_id = ?", Timestamp.valueOf(LocalDateTime.now()), resumeId);
    }

    public void deleteByResumeId(Long resumeId) {
        if (!tableExists()) return;
        jdbcTemplate.update("delete from resume_chunks where resume_id = ?", resumeId);
    }

    public void deleteByJobId(Long jobId) {
        if (!tableExists()) return;
        jdbcTemplate.update("delete from resume_chunks where job_id = ?", jobId);
    }

    public void replaceResumeChunks(Long resumeId, List<PreparedChunk> chunks) {
        deactivateByResumeId(resumeId);
        for (PreparedChunk chunk : chunks) {
            insertChunk(chunk.record(), chunk.embedding());
        }
    }

    public void insertChunk(ChunkRecord chunk, float[] embedding) {
        jdbcTemplate.update(connection -> {
            PGvector.registerTypes(connection);
            PreparedStatement statement = connection.prepareStatement("""
                    insert into resume_chunks
                    (job_id, resume_id, candidate_id, chunk_index, source_type, content, content_hash,
                     source_hash, configuration_hash, source_format_version, embedding_model, embedding_dimensions,
                     embedding, candidate_name, resume_file_name, active, created_at, updated_at)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, true, ?, ?)
                    on conflict (resume_id, chunk_index, source_hash, configuration_hash, embedding_model, embedding_dimensions)
                    do update set content = excluded.content,
                                  content_hash = excluded.content_hash,
                                  embedding = excluded.embedding,
                                  candidate_id = excluded.candidate_id,
                                  candidate_name = excluded.candidate_name,
                                  resume_file_name = excluded.resume_file_name,
                                  source_format_version = excluded.source_format_version,
                                  active = true,
                                  updated_at = excluded.updated_at
                    """);
            statement.setLong(1, chunk.jobId());
            statement.setLong(2, chunk.resumeId());
            statement.setLong(3, chunk.candidateId());
            statement.setInt(4, chunk.chunkIndex());
            statement.setString(5, chunk.sourceType().name());
            statement.setString(6, chunk.content());
            statement.setString(7, chunk.contentHash());
            statement.setString(8, chunk.sourceHash());
            statement.setString(9, chunk.configurationHash());
            statement.setString(10, chunk.sourceFormatVersion());
            statement.setString(11, chunk.embeddingModel());
            statement.setInt(12, chunk.embeddingDimensions());
            statement.setObject(13, new PGvector(embedding));
            statement.setString(14, chunk.candidateName());
            statement.setString(15, chunk.resumeFileName());
            Timestamp now = Timestamp.valueOf(LocalDateTime.now());
            statement.setTimestamp(16, now);
            statement.setTimestamp(17, now);
            return statement;
        });
    }

    public List<RetrievedChunk> search(Long jobId, String model, int dimensions, String configurationHash, float[] queryVector, int limit) {
        if (!tableExists()) return List.of();
        return jdbcTemplate.query(connection -> {
            PGvector.registerTypes(connection);
            PreparedStatement statement = connection.prepareStatement("""
                    select id, job_id, resume_id, candidate_id, chunk_index, source_type, content, content_hash,
                           embedding_model, embedding_dimensions, (embedding <=> ?) as distance,
                           candidate_name, resume_file_name
                    from resume_chunks
                    where job_id = ? and embedding_model = ? and embedding_dimensions = ?
                      and configuration_hash = ? and active = true
                    order by embedding <=> ?
                    limit ?
                    """);
            PGvector vector = new PGvector(queryVector);
            statement.setObject(1, vector);
            statement.setLong(2, jobId);
            statement.setString(3, model);
            statement.setInt(4, dimensions);
            statement.setString(5, configurationHash);
            statement.setObject(6, vector);
            statement.setInt(7, limit);
            return statement;
        }, (rs, rowNum) -> {
            double distance = rs.getDouble("distance");
            return new RetrievedChunk(
                    rs.getLong("id"),
                    rs.getLong("job_id"),
                    rs.getLong("resume_id"),
                    rs.getLong("candidate_id"),
                    rs.getInt("chunk_index"),
                    RagSourceType.valueOf(rs.getString("source_type")),
                    rs.getString("content"),
                    rs.getString("content_hash"),
                    rs.getString("embedding_model"),
                    rs.getInt("embedding_dimensions"),
                    distance,
                    Math.max(0, 1.0 - distance),
                    rs.getString("candidate_name"),
                    rs.getString("resume_file_name"));
        });
    }


    public void verifyCompatibleEmbeddingColumn() {
        if (!tableExists()) return;
        try {
            String type = jdbcTemplate.queryForObject(
                    """
                            select format_type(attribute.atttypid, attribute.atttypmod)
                            from pg_attribute attribute
                            join pg_class relation on relation.oid = attribute.attrelid
                            join pg_namespace namespace on namespace.oid = relation.relnamespace
                            where relation.relname = 'resume_chunks'
                              and attribute.attname = 'embedding'
                              and not attribute.attisdropped
                            """,
                    String.class);
            if (!"vector(768)".equalsIgnoreCase(type)) {
                throw new EmbeddingConfigurationException("Existing resume_chunks.embedding column is " + type + "; expected vector(768). Changing dimensions requires a database migration and full re-index.");
            }
        } catch (DataAccessException exception) {
            throw new EmbeddingConfigurationException("Could not verify resume_chunks.embedding vector dimension.");
        }
    }
    public void initializePostgresSchema(int dimensions) {
        EmbeddingDimensionValidator.validate(dimensions);
        jdbcTemplate.execute("CREATE EXTENSION IF NOT EXISTS vector");
        jdbcTemplate.execute("""
                create table if not exists resume_chunks (
                    id bigserial primary key,
                    job_id bigint not null references jobs(id) on delete cascade,
                    resume_id bigint not null references resumes(id) on delete cascade,
                    candidate_id bigint not null references candidates(id) on delete cascade,
                    chunk_index integer not null,
                    source_type varchar(40) not null,
                    content text not null,
                    content_hash varchar(64) not null,
                    source_hash varchar(64) not null default '',
                    configuration_hash varchar(64) not null default '',
                    source_format_version varchar(40) not null default 'rag-source-v1',
                    embedding_model varchar(120) not null,
                    embedding_dimensions integer not null,
                    embedding vector(768) not null,
                    candidate_name varchar(255),
                    resume_file_name varchar(255),
                    active boolean not null default true,
                    created_at timestamp not null,
                    updated_at timestamp not null,
                    constraint uk_resume_chunk_embedding_v2 unique (resume_id, chunk_index, source_hash, configuration_hash, embedding_model, embedding_dimensions)
                )
                """);
        verifyCompatibleEmbeddingColumn();
        jdbcTemplate.execute("alter table resume_chunks add column if not exists source_hash varchar(64) not null default ''");
        jdbcTemplate.execute("alter table resume_chunks add column if not exists configuration_hash varchar(64) not null default ''");
        jdbcTemplate.execute("alter table resume_chunks add column if not exists source_format_version varchar(40) not null default 'rag-source-v1'");
        jdbcTemplate.execute("alter table resume_chunks add column if not exists active boolean not null default true");
        jdbcTemplate.execute("create unique index if not exists uk_resume_chunk_embedding_v2_idx on resume_chunks(resume_id, chunk_index, source_hash, configuration_hash, embedding_model, embedding_dimensions)");
        jdbcTemplate.execute("create index if not exists idx_resume_chunks_job_model on resume_chunks(job_id, embedding_model, embedding_dimensions, configuration_hash, active)");
        jdbcTemplate.execute("create index if not exists idx_resume_chunks_embedding_hnsw on resume_chunks using hnsw (embedding vector_cosine_ops)");
    }

    public record ChunkRecord(
            Long jobId,
            Long resumeId,
            Long candidateId,
            int chunkIndex,
            RagSourceType sourceType,
            String content,
            String contentHash,
            String sourceHash,
            String configurationHash,
            String sourceFormatVersion,
            String embeddingModel,
            int embeddingDimensions,
            String candidateName,
            String resumeFileName) { }

    public record PreparedChunk(ChunkRecord record, float[] embedding) { }
}
