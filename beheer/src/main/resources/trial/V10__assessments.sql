CREATE TABLE extraction.assessment (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 document_id bigint NOT NULL REFERENCES source.document(id),
 run_id bigint NOT NULL REFERENCES extraction.run(id),
 claim_id bigint REFERENCES extraction.claim(id),
 subject text NOT NULL CHECK(subject in ('summary','compressed','claim','document')),
 reviewer text NOT NULL,
 verdict text NOT NULL,
 note text NOT NULL,
 input_snapshot text,
 created_at timestamptz NOT NULL DEFAULT now(),
 CHECK ((subject='claim')=(claim_id is not null)),
 FOREIGN KEY(run_id,document_id) REFERENCES extraction.run(id,document_id),
 FOREIGN KEY(claim_id,document_id,run_id) REFERENCES extraction.claim(id,document_id,run_id)
);
CREATE INDEX ON extraction.assessment(document_id);
