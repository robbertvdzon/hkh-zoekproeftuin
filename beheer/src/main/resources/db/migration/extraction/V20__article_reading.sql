-- Het model leest één openbare artikelversie. Het origineel blijft bij source.
CREATE TABLE extraction.article_reading (
    version_id bigint PRIMARY KEY REFERENCES source.zcbs_version(id),
    input_hash text NOT NULL,
    model text NOT NULL,
    prompt_hash text NOT NULL,
    summary text NOT NULL CHECK (length(summary) BETWEEN 1 AND 700),
    proposals jsonb NOT NULL CHECK (jsonb_typeof(proposals) = 'array'),
    input_tokens bigint,
    output_tokens bigint,
    reused_from bigint REFERENCES extraction.article_reading(version_id),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX article_input ON extraction.article_reading(input_hash, model, prompt_hash);
