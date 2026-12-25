alter table ontology_run add column batch_review boolean not null default false
    check (not batch_review or (collection_rules and flat_list));

-- Dezelfde term bij twee verschillende bronnen binnen één aanvraag is geen duplicaat.
alter table ontology_hit drop constraint ontology_hit_call_id_type_id_term_key,
    add unique(call_id,source_id,type_id,term);
