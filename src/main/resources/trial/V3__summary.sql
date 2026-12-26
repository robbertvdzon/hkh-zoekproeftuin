CREATE SCHEMA summary;
CREATE TABLE summary.run (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 document_id bigint NOT NULL REFERENCES source.document(id),
 method text NOT NULL, model text NOT NULL, prompt_version text NOT NULL, status text NOT NULL,
 input_tokens bigint, output_tokens bigint, created_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE(id,document_id)
);
CREATE UNIQUE INDEX one_summary ON summary.run(document_id) WHERE status='gekozen';
CREATE TABLE summary.summary (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 document_id bigint NOT NULL REFERENCES source.document(id),
 run_id bigint NOT NULL UNIQUE,
 summary text NOT NULL CHECK(btrim(summary)<>''),
 compressed_text text NOT NULL CHECK(btrim(compressed_text)<>''),
 FOREIGN KEY(run_id,document_id) REFERENCES summary.run(id,document_id)
);
