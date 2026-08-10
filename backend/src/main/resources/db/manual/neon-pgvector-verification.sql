-- Manual Neon pgvector verification for Module 6 RAG hardening.
-- Run against the target Neon database after the backend has started once.
-- This script uses synthetic rows only and rolls back at the end.
-- It must not be used to edit or delete real candidate, resume, job, or chat data.

begin;

set local statement_timeout = '30s';
set local lock_timeout = '5s';

select extname, extversion
from pg_extension
where extname = 'vector';

select format_type(attribute.atttypid, attribute.atttypmod) as embedding_type
from pg_attribute attribute
join pg_class relation on relation.oid = attribute.attrelid
join pg_namespace namespace on namespace.oid = relation.relnamespace
where relation.relname = 'resume_chunks'
  and namespace.nspname = current_schema()
  and attribute.attname = 'embedding'
  and not attribute.attisdropped;

select indexname, indexdef
from pg_indexes
where schemaname = current_schema()
  and tablename = 'resume_chunks'
  and indexdef ilike '%vector_cosine_ops%'
order by indexname;

with synthetic_user as (
    insert into users (name, email, password, provider, role, created_at)
    values ('Module 6 Synthetic Recruiter', 'module6-synthetic-' || md5(clock_timestamp()::text || random()::text) || '@example.invalid', null, 'LOCAL', 'RECRUITER', now())
    returning id
), synthetic_job as (
    insert into jobs (title, description, required_skills, created_by, created_at)
    select 'Module 6 Synthetic Job', 'Synthetic job for pgvector verification only.', 'Java, Spring, RAG', id, now()
    from synthetic_user
    returning id
), synthetic_resumes as (
    insert into resumes (file_name, content_type, file_size, extracted_text, uploaded_at)
    values
        ('module6-synthetic-a.pdf', 'application/pdf', 100, 'Synthetic resume A. Java Spring RAG.', now()),
        ('module6-synthetic-b.pdf', 'application/pdf', 100, 'Synthetic resume B. Python data pipelines.', now()),
        ('module6-synthetic-stale.pdf', 'application/pdf', 100, 'Synthetic stale resume.', now())
    returning id, file_name
), synthetic_candidates as (
    insert into candidates (job_id, resume_id, candidate_name, email, created_at)
    select job.id,
           resume.id,
           case when resume.file_name like '%-a.%' then 'Synthetic Avery'
                when resume.file_name like '%-b.%' then 'Synthetic Blake'
                else 'Synthetic Stale' end,
           null,
           now()
    from synthetic_job job
    cross join synthetic_resumes resume
    returning id, job_id, resume_id, candidate_name
), synthetic_chunks as (
    insert into resume_chunks
        (job_id, resume_id, candidate_id, chunk_index, source_type, content, content_hash,
         source_hash, configuration_hash, source_format_version, embedding_model, embedding_dimensions,
         embedding, candidate_name, resume_file_name, active, created_at, updated_at)
    select candidate.job_id,
           candidate.resume_id,
           candidate.id,
           0,
           'RESUME',
           candidate.candidate_name || ' synthetic chunk for pgvector verification.',
           md5(candidate.candidate_name || ':content'),
           md5(candidate.candidate_name || ':source'),
           case when candidate.candidate_name = 'Synthetic Stale' then 'module6-old-config' else 'module6-synthetic-config' end,
           'rag-source-v1',
           'module6-synthetic-model',
           768,
           case when candidate.candidate_name = 'Synthetic Blake'
                then ('[' || repeat('0.002,', 767) || '0.002]')::vector
                else ('[' || repeat('0.001,', 767) || '0.001]')::vector end,
           candidate.candidate_name,
           lower(replace(candidate.candidate_name, 'Synthetic ', 'module6-synthetic-')) || '.pdf',
           candidate.candidate_name <> 'Synthetic Stale',
           now(),
           now()
    from synthetic_candidates candidate
    returning id, job_id, candidate_name, configuration_hash, active, embedding
)
select job_id, candidate_name, configuration_hash, active
from synthetic_chunks
order by candidate_name;

-- Verifies cosine ordering and filters by job, model, dimensions, configuration hash, and active rows.
with query_vector as (
    select embedding
    from resume_chunks
    where candidate_name = 'Synthetic Avery'
      and configuration_hash = 'module6-synthetic-config'
      and active = true
    limit 1
)
select candidate_name,
       configuration_hash,
       active,
       embedding <=> (select embedding from query_vector) as cosine_distance
from resume_chunks
where job_id = (select job_id from resume_chunks where candidate_name = 'Synthetic Avery' limit 1)
  and embedding_model = 'module6-synthetic-model'
  and embedding_dimensions = 768
  and configuration_hash = 'module6-synthetic-config'
  and active = true
order by embedding <=> (select embedding from query_vector), candidate_name
limit 5;

-- Verifies stale or inactive synthetic rows are excluded from the compatible retrieval filter above.
select candidate_name, configuration_hash, active
from resume_chunks
where candidate_name like 'Synthetic %'
order by candidate_name;

rollback;