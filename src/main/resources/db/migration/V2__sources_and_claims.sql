-- Iedere import bewaart de onbewerkte regel zonder regeleinde en de oorspronkelijke kop.
CREATE TABLE source_record (
    id text PRIMARY KEY,
    collection text NOT NULL,
    number text NOT NULL,
    line_number integer NOT NULL CHECK (line_number >= 2),
    header text NOT NULL,
    raw_line text NOT NULL,
    title text NOT NULL,
    described boolean NOT NULL,
    document_text text NOT NULL,
    UNIQUE (collection, number)
);

-- Eén analyse per bron en methodeversie. Het oorspronkelijke antwoord blijft los van de beoordeling.
CREATE TABLE extraction_run (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id text NOT NULL REFERENCES source_record,
    method text NOT NULL,
    version text NOT NULL,
    response jsonb NOT NULL,
    imported_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (source_id, method, version)
);

CREATE TABLE claim (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    run_id bigint NOT NULL REFERENCES extraction_run,
    ordinal integer NOT NULL,
    subject text NOT NULL,
    predicate text NOT NULL,
    object_value text NOT NULL,
    year integer,
    certainty text NOT NULL,
    evidence text NOT NULL,
    field_index integer CHECK (field_index BETWEEN 0 AND 34),
    start_offset integer CHECK (start_offset >= 0),
    status text NOT NULL CHECK (status IN ('FIELD','QUOTED','REVIEW')),
    reason text NOT NULL,
    CHECK ((field_index IS NULL) = (start_offset IS NULL)),
    CHECK (status = 'REVIEW' OR (field_index IS NOT NULL AND evidence <> '' AND subject <> '' AND predicate <> '' AND object_value <> '')),
    UNIQUE (run_id, ordinal)
);
CREATE INDEX claim_status ON claim(status, id);
