CREATE SCHEMA graph;

-- Het eerste lokale entity_id levert een stabiel nummer voor de eigen knoop.
-- Bij een koppeling verandert alleen de toewijzing, nooit de oorspronkelijke vermelding.
CREATE TABLE graph.node (
    id bigint PRIMARY KEY,
    type_id text NOT NULL REFERENCES ontology.type(id),
    label text NOT NULL
);

CREATE TABLE graph.match (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entity_id bigint NOT NULL REFERENCES extraction.entity(id),
    node_id bigint NOT NULL REFERENCES graph.node(id),
    document_id bigint NOT NULL REFERENCES source.document(id),
    claim_id bigint NOT NULL REFERENCES extraction.claim(id),
    decision text NOT NULL CHECK (decision IN ('bevestigd','afgewezen','kandidaat')),
    reason text NOT NULL CHECK (btrim(reason) <> ''),
    confidence text NOT NULL,
    decided_by text NOT NULL,
    decided_at timestamptz NOT NULL DEFAULT current_timestamp,
    superseded_at timestamptz,
    active boolean NOT NULL DEFAULT true,
    CHECK (NOT active OR superseded_at IS NULL)
);

CREATE UNIQUE INDEX one_assignment ON graph.match(entity_id)
    WHERE decision = 'bevestigd' AND superseded_at IS NULL;
CREATE UNIQUE INDEX one_verdict ON graph.match(entity_id,node_id)
    WHERE superseded_at IS NULL;
CREATE INDEX current_assignment ON graph.match(node_id) WHERE active AND decision = 'bevestigd';

CREATE TABLE graph.connection (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    claim_id bigint NOT NULL REFERENCES extraction.claim(id),
    type_id text NOT NULL REFERENCES ontology.type(id),
    document_id bigint NOT NULL REFERENCES source.document(id),
    description text NOT NULL,
    from_node bigint NOT NULL REFERENCES graph.node(id),
    to_node bigint NOT NULL REFERENCES graph.node(id),
    directed boolean NOT NULL,
    CHECK (from_node <> to_node),
    UNIQUE (claim_id,from_node,to_node),
    FOREIGN KEY (claim_id,type_id) REFERENCES extraction.claim(id,type_id)
);
CREATE INDEX connections_from ON graph.connection(from_node);
CREATE INDEX connections_to ON graph.connection(to_node);
CREATE INDEX connections_type ON graph.connection(type_id);
