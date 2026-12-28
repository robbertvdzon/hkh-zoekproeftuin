-- De gekozen strategie blijft gelijk bij pauzeren en hervatten.
alter table ontology_run add column collection_rules boolean not null default false
    check (not collection_rules or separate_fields);
