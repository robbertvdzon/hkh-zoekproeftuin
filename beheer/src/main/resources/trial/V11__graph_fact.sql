-- Beweringen zonder eenduidige lijn. Eén rij per betrokken knoop.
create table graph.fact (
    id bigint generated always as identity primary key,
    node_id bigint not null references graph.node(id),
    claim_id bigint not null references extraction.claim(id),
    document_id bigint not null references source.document(id),
    type_id text not null references ontology.type(id),
    description text not null,
    unique (node_id, claim_id),
    foreign key (claim_id,type_id) references extraction.claim(id,type_id)
);
