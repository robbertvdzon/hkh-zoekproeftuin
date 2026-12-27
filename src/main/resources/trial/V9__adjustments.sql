CREATE TABLE extraction.adjustment (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id bigint NOT NULL REFERENCES source.document(id),
    run_id bigint NOT NULL REFERENCES extraction.run(id),
    entity_id bigint REFERENCES extraction.entity(id),
    claim_id bigint REFERENCES extraction.claim(id),
    previous_value text,
    new_value text NOT NULL,
    reason text NOT NULL CHECK (btrim(reason) <> ''),
    changed_at timestamptz NOT NULL DEFAULT now(),
    CHECK (num_nonnulls(entity_id, claim_id) = 1),
    FOREIGN KEY (claim_id, document_id, run_id) REFERENCES extraction.claim(id,document_id,run_id),
    FOREIGN KEY (entity_id, document_id, run_id) REFERENCES extraction.entity(id,document_id,run_id)
);
CREATE INDEX ON extraction.adjustment(document_id);
