CREATE SCHEMA extraction;
CREATE TABLE extraction.run (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 document_id bigint NOT NULL REFERENCES source.document(id),
 method text NOT NULL, model text NOT NULL, prompt_version text NOT NULL, catalog_version text NOT NULL,
 status text NOT NULL CHECK(status IN ('gekozen','vervangen','ongeldig','gepauzeerd')),
 input_tokens bigint, output_tokens bigint, created_at timestamptz NOT NULL DEFAULT now(),
 input_snapshot jsonb NOT NULL, raw_result text, duration_ms bigint, error text,
 origin text NOT NULL DEFAULT 'trial',original_run_id text, UNIQUE(origin,original_run_id), UNIQUE(id,document_id)
);
CREATE UNIQUE INDEX one_extraction ON extraction.run(document_id) WHERE status='gekozen';
CREATE TABLE extraction.entity (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 document_id bigint NOT NULL REFERENCES source.document(id), run_id bigint NOT NULL,
 type_id text REFERENCES ontology.type(id) CHECK(type_id LIKE 'E%'), name text NOT NULL,
 mention_count int, confidence text NOT NULL, original_type text, proof_status text NOT NULL,
 passages jsonb NOT NULL, source_key text NOT NULL, reason text,
 FOREIGN KEY(run_id,document_id) REFERENCES extraction.run(id,document_id),
 UNIQUE(id,document_id,run_id), UNIQUE(run_id,source_key)
);
CREATE TABLE extraction.claim (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 document_id bigint NOT NULL REFERENCES source.document(id), run_id bigint NOT NULL,
 type_id text REFERENCES ontology.type(id) CHECK(type_id ~ '^[GR]'), description text NOT NULL,
 time_text text, modality text NOT NULL, confidence text NOT NULL, passages jsonb NOT NULL,
 kind text NOT NULL, original_type text, value_text text, date date, proof_status text NOT NULL,
 reason text, source_key text NOT NULL, status text NOT NULL,
 FOREIGN KEY(run_id,document_id) REFERENCES extraction.run(id,document_id),
 UNIQUE(id,document_id,run_id), UNIQUE(run_id,source_key), UNIQUE(id,type_id)
);
CREATE TABLE extraction.participant (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 document_id bigint NOT NULL REFERENCES source.document(id),run_id bigint NOT NULL,
 claim_id bigint NOT NULL, role text NOT NULL, entity_id bigint NOT NULL,
 FOREIGN KEY(run_id,document_id) REFERENCES extraction.run(id,document_id),
 FOREIGN KEY(claim_id,document_id,run_id) REFERENCES extraction.claim(id,document_id,run_id),
 FOREIGN KEY(entity_id,document_id,run_id) REFERENCES extraction.entity(id,document_id,run_id),
 UNIQUE(claim_id,role,entity_id)
);
CREATE TABLE extraction.anecdote (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 document_id bigint NOT NULL REFERENCES source.document(id),run_id bigint NOT NULL,
 claim_id bigint, title text NOT NULL, detail text NOT NULL, confidence text NOT NULL,
 passages jsonb NOT NULL, proof_status text NOT NULL,
 FOREIGN KEY(run_id,document_id) REFERENCES extraction.run(id,document_id),
 FOREIGN KEY(claim_id,document_id,run_id) REFERENCES extraction.claim(id,document_id,run_id)
);
CREATE INDEX ON extraction.participant(entity_id);
CREATE INDEX ON extraction.claim(document_id);
CREATE INDEX ON extraction.entity(document_id);
