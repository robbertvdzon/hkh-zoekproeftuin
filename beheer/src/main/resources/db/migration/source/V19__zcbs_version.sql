-- De oude source_record blijft de onveranderde basis voor eerdere proeven.
CREATE TABLE source.zcbs_version (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    collection text NOT NULL,
    number text NOT NULL CHECK (number ~ '^[0-9]+$'),
    imported_at timestamptz NOT NULL DEFAULT now(),
    origin text NOT NULL,
    line_number integer NOT NULL CHECK (line_number > 0),
    header text NOT NULL,
    raw_line text NOT NULL,
    metadata_sha256 text NOT NULL,
    ocr_text text,
    ocr_encoding text,
    ocr_sha256 text,
    CHECK (num_nonnulls(ocr_text, ocr_encoding, ocr_sha256) IN (0, 3)),
    CHECK (split_part(raw_line, chr(9), 3) = number)
);
CREATE INDEX zcbs_latest ON source.zcbs_version(collection, number, id DESC);
