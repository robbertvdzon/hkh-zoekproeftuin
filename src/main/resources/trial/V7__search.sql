CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS vector;
CREATE SCHEMA vector;
CREATE TABLE vector.chunk (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id bigint NOT NULL REFERENCES source.document(id),
    position integer NOT NULL CHECK(position >= 0),
    content text NOT NULL CHECK(length(content)>0),
    UNIQUE(document_id,position)
);
CREATE TABLE vector.embedding (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    chunk_id bigint NOT NULL REFERENCES vector.chunk(id) ON DELETE CASCADE,
    model text NOT NULL,
    embedding public.vector(1024) NOT NULL,
    UNIQUE(chunk_id,model)
);
