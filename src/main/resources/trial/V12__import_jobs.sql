-- Historische koppelingen alleen bij een unieke lezing met identieke uitvoer.
ALTER TABLE summary.run ADD COLUMN extraction_run_id bigint UNIQUE,
    ADD FOREIGN KEY (extraction_run_id,document_id) REFERENCES extraction.run(id,document_id);

UPDATE summary.run s SET extraction_run_id = x.id
FROM extraction.run x, summary.summary t
WHERE s.document_id=x.document_id AND t.run_id=s.id
  AND s.status='gekozen' AND x.status='gekozen'
  AND (s.method,s.model,s.prompt_version)=(x.method,x.model,x.prompt_version)
  AND x.raw_result IS JSON ARRAY
  AND CASE WHEN x.raw_result IS JSON ARRAY THEN
      x.raw_result::jsonb->0->>'summary'=t.summary AND
      x.raw_result::jsonb->0->>'compressed'=t.compressed_text END;

CREATE SCHEMA ingestion;
CREATE TABLE ingestion.job (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id bigint NOT NULL UNIQUE REFERENCES source.document(id),
    collection text NOT NULL,
    status text NOT NULL CHECK (status IN ('PENDING','RUNNING','DONE','RETRY','REVIEW','SUPERSEDED')),
    attempts integer NOT NULL DEFAULT 0,
    started_at timestamptz,
    finished_at timestamptz,
    issue text
);
CREATE INDEX job_queue ON ingestion.job(collection,status,id);
CREATE INDEX extraction_history ON extraction.run(document_id,id DESC);
